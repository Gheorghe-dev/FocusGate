package com.focusgate.domain.detector

/**
 * A minimal, testable view of an accessibility node.
 *
 * The production implementation wraps [android.view.accessibility.AccessibilityNodeInfo];
 * tests use [com.focusgate.domain.detector.testing.FakeAccessibilityNode]. Detectors
 * therefore never touch the Android framework directly and can be unit tested without a
 * device.
 */
interface AccessibilityNode {

    /** The `viewIdResourceName` of the node, e.g. `com.instagram.android:id/tab_bar`. */
    val viewIdResourceName: String?

    /** The content description, or null. */
    val contentDescription: String?

    /** The visible text, or null. */
    val text: String?

    /** The class name of the view, e.g. `android.widget.ImageView`. */
    val className: String?

    val isVisibleToUser: Boolean

    val isClickable: Boolean

    val isSelected: Boolean

    /** Screen bounds of the node. */
    val bounds: NodeBounds

    val childCount: Int

    fun getChild(index: Int): AccessibilityNode?

    /** Attempts to click the node. Returns false when the node cannot be clicked. */
    fun performClick(): Boolean = false

    val children: List<AccessibilityNode>
        get() = (0 until childCount).mapNotNull { getChild(it) }
}

/** Walks the node tree depth first and returns every node it finds. */
fun AccessibilityNode.walk(maxDepth: Int = 40): List<AccessibilityNode> {
    val result = mutableListOf<AccessibilityNode>()
    fun visit(node: AccessibilityNode, depth: Int) {
        result += node
        if (depth >= maxDepth) return
        node.children.forEach { child -> visit(child, depth + 1) }
    }
    visit(this, 0)
    return result
}

/** Finds every descendant (including this node) that matches [predicate]. */
fun AccessibilityNode.findAll(
    maxDepth: Int = 40,
    predicate: (AccessibilityNode) -> Boolean,
): List<AccessibilityNode> = walk(maxDepth).filter(predicate)

/** Finds the first descendant (including this node) that matches [predicate]. */
fun AccessibilityNode.findFirst(
    maxDepth: Int = 40,
    predicate: (AccessibilityNode) -> Boolean,
): AccessibilityNode? = walk(maxDepth).firstOrNull(predicate)

/** True when the node's resource id ends with [suffix] (case insensitive). */
fun AccessibilityNode.hasResourceSuffix(suffix: String): Boolean =
    viewIdResourceName?.lowercase()?.endsWith(suffix.lowercase()) == true

/** True when the resource id contains [fragment]. */
fun AccessibilityNode.hasResourceFragment(fragment: String): Boolean =
    viewIdResourceName?.lowercase()?.contains(fragment.lowercase()) == true

/** True when the content description contains [fragment] (case insensitive). */
fun AccessibilityNode.hasDescriptionFragment(fragment: String): Boolean =
    contentDescription?.lowercase()?.contains(fragment.lowercase()) == true

/** True when the visible text contains [fragment] (case insensitive). */
fun AccessibilityNode.hasTextFragment(fragment: String): Boolean =
    text?.lowercase()?.contains(fragment.lowercase()) == true
