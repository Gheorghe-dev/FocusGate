package com.focusgate.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.focusgate.core.model.AppConfiguration
import com.focusgate.core.model.BlockAction
import com.focusgate.core.model.BlockDecision
import com.focusgate.core.model.BlockKind
import com.focusgate.core.model.BlockReason
import com.focusgate.core.model.ContentSection
import com.focusgate.core.model.FocusSession
import com.focusgate.core.model.OverlayKind
import com.focusgate.core.model.SupportedApp
import com.focusgate.core.permission.PermissionChecker
import com.focusgate.core.state.FocusGateServiceState
import com.focusgate.core.time.TimeProvider
import com.focusgate.data.local.db.entity.UserPreferencesEntity
import com.focusgate.data.repository.FocusRepository
import com.focusgate.data.repository.ProtectionRepository
import com.focusgate.data.repository.ReminderRepository
import com.focusgate.data.repository.UsageRepository
import com.focusgate.data.repository.WebsiteRepository
import com.focusgate.domain.blocking.BlockingEngine
import com.focusgate.domain.detector.BrowserUrlDetector
import com.focusgate.domain.detector.Detection
import com.focusgate.domain.detector.DetectionFlag
import com.focusgate.domain.detector.DetectorRegistry
import com.focusgate.domain.detector.ScreenSnapshot
import com.focusgate.domain.scroll.ScrollAnalyzer
import com.focusgate.domain.website.WebsiteBlockCategory
import com.focusgate.domain.website.WebsiteBlockDecision
import com.focusgate.domain.website.WebsiteBlockingEngine
import com.focusgate.domain.website.WebsiteUrlNormalizer
import com.focusgate.service.node.AndroidAccessibilityNode
import com.focusgate.service.overlay.OverlayAction
import com.focusgate.service.overlay.OverlayManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * The FocusGate accessibility service.
 *
 * It is the only component that observes other applications. Its responsibilities:
 *  1. find out which application is in the foreground,
 *  2. ask the matching detector what is on screen,
 *  3. ask the blocking engine what the user's configuration says about that,
 *  4. apply the result (overlay, scrim, redirect) and record what happened.
 *
 * The service never assumes that it is running: every permission and every configuration
 * is checked at the moment it is needed.
 */
@AndroidEntryPoint
class FocusAccessibilityService : AccessibilityService() {

    @Inject lateinit var detectorRegistry: DetectorRegistry
    @Inject lateinit var blockingEngine: BlockingEngine
    @Inject lateinit var protectionRepository: ProtectionRepository
    @Inject lateinit var usageRepository: UsageRepository
    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var reminderRepository: ReminderRepository
    @Inject lateinit var websiteRepository: WebsiteRepository
    @Inject lateinit var scrollAnalyzer: ScrollAnalyzer
    @Inject lateinit var websiteBlockingEngine: WebsiteBlockingEngine
    @Inject lateinit var overlayManager: OverlayManager
    @Inject lateinit var notifier: com.focusgate.service.notification.Notifier
    @Inject lateinit var serviceState: FocusGateServiceState
    @Inject lateinit var permissionChecker: PermissionChecker
    @Inject lateinit var timeProvider: TimeProvider

    private var scope: CoroutineScope? = null

    @Volatile private var preferences: UserPreferencesEntity = UserPreferencesEntity()
    @Volatile private var appConfigurations: Map<String, AppConfiguration> = emptyMap()
    @Volatile private var activeSession: FocusSession? = null
    @Volatile private var blockedDomains: Set<String> = emptySet()
    @Volatile private var safeDomains: Set<String> = emptySet()

    /** The package the current overlay belongs to, so that it can be dismissed. */
    private var overlayPackage: String? = null
    private var lastAnalysisAt = 0L
    private var lastDecisionKey: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        val newScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope = newScope

        overlayManager.attachWindowManager(getSystemService(android.view.WindowManager::class.java))
        notifier.createChannels()
        serviceState.setConnected(true)

        // Keep the policy in memory so that every accessibility event does not have to
        // hit the database. The flows push a new value as soon as the user changes
        // something, so the change is applied immediately.
        newScope.launch {
            protectionRepository.preferences.collectLatest { updated ->
                preferences = updated
                serviceState.setProtectionEnabled(updated.protectionEnabled)
            }
        }
        newScope.launch {
            protectionRepository.appConfigurations.collectLatest { list ->
                appConfigurations = list.associateBy { it.packageName }
            }
        }
        newScope.launch {
            focusRepository.activeSession.collectLatest { session ->
                activeSession = session
            }
        }
        newScope.launch {
            websiteRepository.blocked.collectLatest { list ->
                blockedDomains = list.map { it.domain }.toSet()
            }
        }
        newScope.launch {
            websiteRepository.safe.collectLatest { list ->
                safeDomains = list.map { it.domain }.toSet()
            }
        }
    }

    override fun onDestroy() {
        overlayManager.hideAll()
        scrollAnalyzer.reset()
        serviceState.setConnected(false)
        scope?.cancel()
        scope = null
        super.onDestroy()
    }

    override fun onInterrupt() {
        // The system interrupted the service - release the overlays but keep the service.
        overlayManager.hideAll()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        overlayManager.hideAll()
        serviceState.setConnected(false)
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val accessibilityEvent = event ?: return
        val foregroundPackage = accessibilityEvent.packageName?.toString().orEmpty()
        if (foregroundPackage.isEmpty()) return
        serviceState.setForegroundPackage(foregroundPackage)

        // Never react to FocusGate itself. A blocking card that is still on screen would
        // cover FocusGate's own interface - but only when FocusGate really is the
        // application the user is looking at. A background window of FocusGate also
        // produces events (for example when the statistics update), and removing the
        // card then would hide the block the user just triggered.
        if (foregroundPackage == packageName) {
            val activePackage = rootInActiveWindow?.packageName?.toString()
            if (activePackage == packageName) {
                overlayManager.hideCard()
                overlayManager.hideScrims()
                overlayPackage = null
                lastDecisionKey = null
            }
            return
        }

        when (accessibilityEvent.eventType) {
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> handleScroll(foregroundPackage)
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            -> handleWindow(foregroundPackage, accessibilityEvent)
            // The service only asks for the event types above. Everything else is
            // ignored on purpose - reacting to it would only waste battery.
            else -> Unit
        }
    }

    // --------------------------------------------------------------- window events

    private fun handleWindow(packageName: String, event: AccessibilityEvent) {
        val now = timeProvider.now()
        // Accessibility services receive a lot of content change events. Analysing every
        // single one would waste battery, so the analysis is throttled.
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && now - lastAnalysisAt < THROTTLE_MILLIS) {
            return
        }
        lastAnalysisAt = now

        if (overlayPackage != null && overlayPackage != packageName) {
            overlayManager.hideAll()
            overlayPackage = null
            lastDecisionKey = null
        }

        val detector = detectorRegistry.forPackage(packageName)
        if (detector == null) {
            handlePossibleBrowser(packageName, event)
            return
        }

        val config = appConfigurations[packageName] ?: return
        // The whole window is analysed, not only the node that produced the event: the
        // navigation bar and the address bar are siblings of the event source, so a
        // subtree would never contain them.
        val root = rootInActiveWindow ?: event.source ?: return
        val detection = detector.detect(
            ScreenSnapshot(
                packageName = packageName,
                root = AndroidAccessibilityNode(root),
                eventType = event.eventType,
                className = event.className?.toString(),
            ),
        )

        val decision = blockingEngine.evaluate(
            app = detector.app,
            detection = detection,
            config = config,
            preferences = preferences,
            activeSession = activeSession,
            now = now,
        )

        applyDecision(decision, detection, packageName, now)
    }

    private fun applyDecision(
        decision: BlockDecision,
        detection: Detection,
        packageName: String,
        now: Long,
    ) {
        if (decision.allowed) {
            if (decision.hideSections.isNotEmpty()) {
                val rects = decision.hideSections.mapNotNull { section ->
                    detection.matchedNodes[section]?.bounds?.takeIf { !it.isEmpty }
                }
                if (rects.isNotEmpty()) {
                    overlayManager.showScrims(rects, scrimLabel(decision.hideSections))
                } else {
                    overlayManager.hideScrims()
                }
            } else {
                overlayManager.hideScrims()
            }
            // The blocked section was left - the card is no longer relevant.
            if (overlayPackage == packageName) {
                overlayManager.hideCard()
                overlayPackage = null
                lastDecisionKey = null
            }
            return
        }

        val decisionKey = "${decision.reason}:${packageName}:${decision.sections.joinToString(",")}"
        if (decisionKey == lastDecisionKey && overlayManager.isCardVisible) {
            // The same block is still active - do not stack overlays.
            return
        }
        lastDecisionKey = decisionKey
        overlayPackage = packageName

        if (preferences.showOverlayOnBlock && decision.overlayKind != null) {
            overlayManager.showCard(
                kind = decision.overlayKind,
                title = decision.message ?: decision.reason?.label.orEmpty(),
                message = decision.detail,
                actions = buildActions(decision),
            )
        }

        performAction(decision.action, detection)
        recordBlock(decision, packageName)
        serviceState.recordIntervention()
    }

    private fun buildActions(decision: BlockDecision): List<OverlayAction> {
        val actions = mutableListOf<OverlayAction>()
        if (decision.reason == BlockReason.FOCUS_SESSION) {
            actions += OverlayAction(
                label = "Open FocusGate",
                primary = true,
            ) { overlayManager.hideCard(); launchFocusGate() }
        } else {
            actions += OverlayAction(
                label = "Leave app",
            ) {
                overlayManager.hideCard()
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
            actions += OverlayAction(
                label = "Open FocusGate",
                primary = true,
            ) { overlayManager.hideCard(); launchFocusGate() }
        }
        return actions
    }

    private fun performAction(action: BlockAction, detection: Detection) {
        if (!preferences.autoRedirect) return
        when (action) {
            BlockAction.REDIRECT_TO_MESSAGES -> detection.navNodes[ContentSection.MESSAGES]?.performClick()
            BlockAction.REDIRECT_TO_HOME -> detection.navNodes[ContentSection.HOME_FEED]?.performClick()
            BlockAction.REDIRECT_TO_PROFILE -> detection.navNodes[ContentSection.PROFILE]?.performClick()
            BlockAction.NAVIGATE_BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            BlockAction.LEAVE_APPLICATION -> performGlobalAction(GLOBAL_ACTION_HOME)
            BlockAction.NONE, BlockAction.DISMISS_ON_LEAVE -> Unit
        }
    }

    // --------------------------------------------------------------- scroll events

    private fun handleScroll(packageName: String) {
        if (!preferences.protectionEnabled) return
        val config = appConfigurations[packageName] ?: return
        if (!isMonitored(packageName)) return

        scope?.launch {
            val now = timeProvider.now()
            val snapshot = scrollAnalyzer.onScrollEvent(packageName, now)
            val antiScroll = antiScrollConfig()
            val dailyUsage = usageRepository.foregroundMillisToday(packageName)

            usageRepository.addScrollTime(packageName, snapshot.continuousScrollMillis)
            usageRepository.recordScrollEvent(
                packageName = packageName,
                timestamp = now,
                burstDurationMillis = snapshot.continuousScrollMillis,
                gestureCount = snapshot.gestureCount,
                triggeredIntervention = false,
            )

            val evaluation = scrollAnalyzer.evaluate(snapshot, antiScroll, dailyUsage)
            if (evaluation.inCooldown) return@launch

            if (evaluation.intervene) {
                showScrollIntervention(packageName, evaluation.scrollMillis, now)
                scrollAnalyzer.startCooldown(packageName, antiScroll.cooldownMinutes, now)
                usageRepository.recordBlock(packageName, BlockKind.SCROLL, "Scrolling limit reached")
                usageRepository.recordScrollEvent(
                    packageName = packageName,
                    timestamp = now,
                    burstDurationMillis = snapshot.continuousScrollMillis,
                    gestureCount = snapshot.gestureCount,
                    triggeredIntervention = true,
                )
                serviceState.recordIntervention()
            } else if (evaluation.warn && antiScroll.remindersEnabled) {
                showBreakReminder(packageName, evaluation.scrollMillis, now)
            }
        }
    }

    private fun showScrollIntervention(packageName: String, scrollMillis: Long, now: Long) {
        val minutes = (scrollMillis / 60_000L).coerceAtLeast(1L)
        val overlayKind = OverlayKind.SCROLL_INTERVENTION
        overlayPackage = packageName
        overlayManager.showCard(
            kind = overlayKind,
            title = "You have been scrolling for $minutes minutes",
            message = "This is longer than the limit you set. Take a break - your attention will be " +
                "there when you come back.",
            actions = listOf(
                OverlayAction(label = "Take a break") {
                    overlayManager.hideCard()
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    scope?.launch { usageRepository.recordBreakTaken() }
                },
                OverlayAction(label = "Continue for now", primary = true) {
                    overlayManager.hideCard()
                },
            ),
        )
    }

    private fun showBreakReminder(packageName: String, scrollMillis: Long, now: Long) {
        if (!preferences.breakRemindersEnabled) return
        val minutes = (scrollMillis / 60_000L).coerceAtLeast(1L)
        scope?.launch {
            val message = reminderRepository.enabledMessagesFor(packageName).randomOrNull()?.text
                ?: "You have been scrolling for $minutes minutes. A short break helps."
            notifier.showReminder("FocusGate", message)
        }
    }

    // ------------------------------------------------------------- browser support

    private fun handlePossibleBrowser(packageName: String, event: AccessibilityEvent) {
        if (!preferences.protectionEnabled) {
            if (overlayPackage == packageName) {
                overlayManager.hideCard()
                overlayPackage = null
                lastDecisionKey = null
            }
            return
        }
        if (!BrowserUrlDetector.isKnownBrowser(packageName)) return

        val root = rootInActiveWindow ?: event.source ?: return
        val url = BrowserUrlDetector.extractUrl(AndroidAccessibilityNode(root)) ?: return

        val decision = websiteBlockingEngine.evaluate(
            url = url,
            customBlockedDomains = blockedDomains,
            safeDomains = safeDomains,
            blockAdultWebsites = preferences.blockAdultWebsites,
        )
        when (decision) {
            WebsiteBlockDecision.Allowed -> {
                if (overlayPackage == packageName) {
                    overlayManager.hideCard()
                    overlayPackage = null
                    lastDecisionKey = null
                }
            }
            is WebsiteBlockDecision.Blocked -> {
                val host = WebsiteUrlNormalizer.extractHost(url).orEmpty()
                val decisionKey = "WEBSITE:${decision.category.name}:$packageName:$host"
                if (decisionKey == lastDecisionKey &&
                    (overlayManager.isCardVisible || !preferences.showOverlayOnBlock || !overlayManager.isAvailable)
                ) {
                    return
                }
                lastDecisionKey = decisionKey
                overlayPackage = packageName

                val (title, message, logReason) = when (decision.category) {
                    WebsiteBlockCategory.ADULT -> Triple(
                        "Adult website blocked",
                        "Pornographic and adult websites are blocked by FocusGate.",
                        "Adult website blocked",
                    )
                    WebsiteBlockCategory.CUSTOM -> Triple(
                        "This website is blocked",
                        "You added this website to your blocked list in FocusGate.",
                        "Blocked website",
                    )
                }

                if (preferences.showOverlayOnBlock) {
                    overlayManager.showCard(
                        kind = OverlayKind.BLOCKED_WEBSITE,
                        title = title,
                        message = message,
                        actions = listOf(
                            OverlayAction(label = "Leave page") {
                                overlayManager.hideCard()
                                performGlobalAction(GLOBAL_ACTION_BACK)
                            },
                            OverlayAction(label = "Open FocusGate", primary = true) {
                                overlayManager.hideCard()
                                launchFocusGate()
                            },
                        ),
                    )
                }
                // The visited address is deliberately not stored: FocusGate keeps no
                // browsing history, only the fact that something was blocked.
                scope?.launch {
                    usageRepository.recordBlock(packageName, BlockKind.WEBSITE, logReason)
                }
                serviceState.recordIntervention()
            }
        }
    }

    // -------------------------------------------------------------------- helpers

    private fun isMonitored(packageName: String): Boolean {
        val monitored = preferences.monitoredPackages
        if (monitored.isEmpty()) {
            // Nothing selected yet: monitor every application that has protection enabled.
            return appConfigurations[packageName]?.enabled == true
        }
        return monitored.contains(packageName)
    }

    private fun antiScrollConfig(): com.focusgate.core.model.AntiScrollConfig =
        com.focusgate.core.model.AntiScrollConfig(
            maxContinuousScrollMinutes = preferences.maxContinuousScrollMinutes,
            maxDailyUsageMinutes = preferences.maxDailyUsageMinutes,
            breakIntervalMinutes = preferences.breakIntervalMinutes,
            warningThresholdPercent = preferences.warningThresholdPercent,
            interventionIntensity = runCatching {
                com.focusgate.core.model.InterventionIntensity.valueOf(preferences.interventionIntensity)
            }.getOrDefault(com.focusgate.core.model.InterventionIntensity.BALANCED),
            monitoredPackages = preferences.monitoredPackages,
            cooldownMinutes = preferences.cooldownMinutes,
            prolongedScrollWarningMinutes = preferences.prolongedScrollWarningMinutes,
            remindersEnabled = preferences.remindersEnabled,
        )

    private fun scrimLabel(sections: Set<ContentSection>): String =
        sections.firstOrNull()?.label?.let { "$it hidden by FocusGate" } ?: "Hidden by FocusGate"

    private fun recordBlock(decision: BlockDecision, packageName: String) {
        val kind = when (decision.reason) {
            BlockReason.REELS_BLOCKED -> BlockKind.REELS
            BlockReason.SHORTS_BLOCKED, BlockReason.SHORTS_SHELF_BLOCKED -> BlockKind.SHORTS
            BlockReason.FEED_BLOCKED -> BlockKind.FEED
            BlockReason.EXPLORE_BLOCKED -> BlockKind.EXPLORE
            BlockReason.STORIES_BLOCKED -> BlockKind.STORIES
            BlockReason.COMMENTS_BLOCKED -> BlockKind.COMMENTS
            BlockReason.BLOCKED_WEBSITE -> BlockKind.WEBSITE
            BlockReason.FOCUS_SESSION, BlockReason.APP_BLOCKED -> BlockKind.APP
            else -> BlockKind.SCROLL
        }
        scope?.launch {
            usageRepository.recordBlock(packageName, kind, decision.reason?.label.orEmpty())
        }
    }

    private fun launchFocusGate() {
        val intent = Intent(this, com.focusgate.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        runCatching { startActivity(intent) }
    }

    private companion object {
        /** Minimum distance between two analyses of the same screen. */
        const val THROTTLE_MILLIS = 250L
    }
}
