package com.focusgate.service.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.toColorInt
import com.focusgate.core.model.OverlayKind
import com.focusgate.domain.detector.NodeBounds
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** An action button shown on an overlay. */
data class OverlayAction(
    val label: String,
    val primary: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Draws the FocusGate overlays on top of other applications.
 *
 * Design rules that the implementation follows:
 *  - The overlay never covers the system navigation bar: application overlays are always
 *    drawn below the system bars.
 *  - The overlay is *not* focusable, so the keyboard of the application underneath keeps
 *    working and the user is never trapped in a dialog.
 *  - Touches that do not hit a button are passed through to the application underneath,
 *    so blocking a feed does not make the rest of the app unusable.
 *  - When the overlay permission is missing, every call degrades to a no-op instead of
 *    crashing the service.
 */
@Singleton
class OverlayManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private var windowManager: WindowManager? = null

    @Volatile
    private var cardWindow: View? = null
    private val scrimWindows = mutableListOf<View>()

    /**
     * A window can only be added and removed on the thread that owns the window
     * manager - the main thread. The blocking decisions are made on a background
     * thread, so every call is moved to the main thread first.
     */
    private val mainHandler = Handler(Looper.getMainLooper())

    /** True when FocusGate is allowed to draw overlays. */
    val isAvailable: Boolean
        get() = Settings.canDrawOverlays(context)

    /**
     * Shows the blocking card.
     *
     * @param kind which kind of block is shown - drives the icon and the accent colour
     * @param title the headline
     * @param message the explanation
     * @param actions the buttons the user can use
     */
    fun showCard(
        kind: OverlayKind,
        title: String,
        message: String?,
        actions: List<OverlayAction>,
    ) = onMainThread {
        showCardNow(kind, title, message, actions)
    }

    /**
     * Covers the given screen rectangles with a themed scrim - this is how "hiding" a
     * Reels entry point or a Shorts shelf works without touching the other application.
     */
    fun showScrims(rects: List<NodeBounds>, label: String) = onMainThread {
        showScrimsNow(rects, label)
    }

    /** Removes the blocking card. */
    fun hideCard() = onMainThread { hideCardNow() }

    /** Removes every scrim. */
    fun hideScrims() = onMainThread { hideScrimsNow() }

    /** Removes everything. */
    fun hideAll() = onMainThread {
        hideCardNow()
        hideScrimsNow()
    }

    /** True when a card is currently on screen. */
    val isCardVisible: Boolean
        get() = cardWindow != null

    // ------------------------------------------------------------------- internals

    private inline fun onMainThread(crossinline action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post { action() }
        }
    }

    private fun showCardNow(
        kind: OverlayKind,
        title: String,
        message: String?,
        actions: List<OverlayAction>,
    ) {
        if (!isAvailable) {
            Log.w(TAG, "Overlay permission is missing - the block is applied without a card.")
            return
        }
        val manager = windowManager ?: return
        hideCardNow()

        val view = buildCard(kind, title, message, actions)
        val params = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // Not focusable: the user is never trapped and the keyboard keeps working.
            // Not touch modal: touches outside the card reach the application below.
            // Without FLAG_LAYOUT_NO_LIMITS the window is laid out inside the safe area,
            // so the card never reaches behind the system navigation bar.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            x = 0
            y = 0
        }

        try {
            manager.addView(view, params)
            cardWindow = view
            applyNavigationBarInset(view)
        } catch (error: Exception) {
            // Adding the overlay failed (for example because the permission was revoked
            // between the check and the call). The block itself still applies, so the
            // service stays alive and the reason is written to the log.
            cardWindow = null
            Log.w(TAG, "The overlay could not be shown.", error)
        }
    }

    private fun showScrimsNow(rects: List<NodeBounds>, label: String) {
        if (!isAvailable) {
            Log.w(TAG, "Overlay permission is missing - the section is hidden without a scrim.")
            return
        }
        val manager = windowManager ?: return
        hideScrimsNow()

        rects.forEach { bounds ->
            if (bounds.isEmpty) return@forEach
            val view = buildScrim(label)
            val params = WindowManager.LayoutParams(
                bounds.width,
                bounds.height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = bounds.left
                y = bounds.top
            }
            try {
                manager.addView(view, params)
                scrimWindows += view
            } catch (error: Exception) {
                // The overlay layer is best effort - the block itself still applies.
                Log.w(TAG, "A scrim could not be shown.", error)
            }
        }
    }

    private fun hideCardNow() {
        val view = cardWindow ?: return
        cardWindow = null
        try {
            windowManager?.removeView(view)
        } catch (error: Exception) {
            // The view was already detached.
        }
    }

    private fun hideScrimsNow() {
        scrimWindows.forEach { view ->
            try {
                windowManager?.removeView(view)
            } catch (error: Exception) {
                // Already detached.
            }
        }
        scrimWindows.clear()
    }

    private fun buildCard(
        kind: OverlayKind,
        title: String,
        message: String?,
        actions: List<OverlayAction>,
    ): View {
        val container = FrameLayout(context).apply {
            // The window is anchored to the bottom of the screen. The padding keeps the
            // card above the system navigation bar; it is corrected with the real inset
            // as soon as the system reports it.
            setPadding(0, 0, 0, dp(24f).roundToInt())
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(26f)
                setColor(SURFACE)
                setStroke(dp(1f).roundToInt(), OUTLINE)
            }
            elevation = dp(12f).toFloat()
            setPadding(dp(22f).roundToInt(), dp(20f).roundToInt(), dp(22f).roundToInt(), dp(16f).roundToInt())
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val accent = GradientDrawable().apply {
            cornerRadius = dp(4f)
            setColor(accentFor(kind))
        }
        val accentBar = View(context).apply {
            background = accent
            layoutParams = LinearLayout.LayoutParams(dp(4f).roundToInt(), dp(26f).roundToInt()).apply {
                marginEnd = dp(12f).roundToInt()
            }
        }
        header.addView(accentBar)

        val titleView = TextView(context).apply {
            text = title
            setTextColor(TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        header.addView(titleView)
        card.addView(header)

        if (!message.isNullOrBlank()) {
            val messageView = TextView(context).apply {
                text = message
                setTextColor(TEXT_SECONDARY)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setLineSpacing(dp(4f), 1f)
            }
            card.addView(messageView, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(10f).roundToInt()
            })
        }

        if (actions.isNotEmpty()) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
            }
            actions.forEach { action ->
                row.addView(buildButton(action))
            }
            card.addView(row, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = dp(14f).roundToInt()
            })
        }

        container.addView(card, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ))
        return container
    }

    private fun buildButton(action: OverlayAction): TextView = TextView(context).apply {
        text = action.label
        setTextColor(if (action.primary) ON_PRIMARY else TEXT_PRIMARY)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            cornerRadius = dp(20f)
            if (action.primary) {
                setColor(PRIMARY)
            } else {
                setColor(Color.TRANSPARENT)
                setStroke(dp(1f).roundToInt(), OUTLINE)
            }
        }
        setPadding(dp(18f).roundToInt(), dp(11f).roundToInt(), dp(18f).roundToInt(), dp(11f).roundToInt())
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            marginStart = dp(8f).roundToInt()
        }
        isClickable = true
        isFocusable = true
        setOnClickListener { action.onClick() }
    }

    private fun buildScrim(label: String): View = TextView(context).apply {
        text = label
        setTextColor(TEXT_SECONDARY)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            cornerRadius = dp(10f)
            setColor(SCRIM)
            setStroke(dp(1f).roundToInt(), OUTLINE)
        }
        setPadding(dp(6f).roundToInt(), dp(4f).roundToInt(), dp(6f).roundToInt(), dp(4f).roundToInt())
    }

    private fun accentFor(kind: OverlayKind): Int = when (kind) {
        OverlayKind.CHALLENGE -> WARNING
        OverlayKind.SCROLL_INTERVENTION, OverlayKind.BREAK_REMINDER -> WARNING
        OverlayKind.FOCUS_MODE, OverlayKind.APP_BLOCKED, OverlayKind.BLOCKED_WEBSITE -> DANGER
        else -> PRIMARY
    }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics)

    /**
     * Keeps the card above the system navigation bar.
     *
     * The inset is read from the window itself, which is the only supported source -
     * Android does not expose the height of the navigation bar as a public resource.
     * A fixed minimum is used until the system reports the real value.
     */
    private fun applyNavigationBarInset(view: View) {
        view.setOnApplyWindowInsetsListener { target, windowInsets ->
            val bottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                windowInsets.getInsets(WindowInsets.Type.systemBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                windowInsets.systemWindowInsetBottom
            }
            // A navigation bar is never taller than this. Clamping the value keeps an
            // unexpected inset from pushing the card out of the screen.
            val clearance = bottom.coerceIn(0, dp(96f).roundToInt())
            if (clearance > 0) {
                target.setPadding(0, 0, 0, clearance)
            }
            windowInsets
        }
        view.requestApplyInsets()
    }

    /** Binds the window manager lazily so that the service can be created at any time. */
    fun attachWindowManager(manager: WindowManager?) {
        windowManager = manager
    }

    private companion object {
        const val TAG = "FocusGateOverlay"
        val SURFACE = "#1B2220".toColorInt()
        val OUTLINE = "#3F4946".toColorInt()
        val TEXT_PRIMARY = "#DDE5E1".toColorInt()
        val TEXT_SECONDARY = "#BFC9C5".toColorInt()
        val PRIMARY = "#89D6C3".toColorInt()
        val ON_PRIMARY = "#00382E".toColorInt()
        val WARNING = "#EBC248".toColorInt()
        val DANGER = "#FFB4AB".toColorInt()
        val SCRIM = "#E61B2220".toColorInt()
    }
}
