package com.focusgate.service.node

import android.view.accessibility.AccessibilityNodeInfo
import com.focusgate.domain.detector.AccessibilityNode
import com.focusgate.domain.detector.NodeBounds

/**
 * The production implementation of [AccessibilityNode].
 *
 * It is a thin wrapper around [AccessibilityNodeInfo] so that the detector logic never
 * touches the Android framework and stays unit testable.
 */
class AndroidAccessibilityNode(private val info: AccessibilityNodeInfo) : AccessibilityNode {

    override val viewIdResourceName: String? = info.viewIdResourceName

    override val contentDescription: String? = info.contentDescription?.toString()

    override val text: String? = info.text?.toString()

    override val className: String? = info.className?.toString()

    override val isVisibleToUser: Boolean = info.isVisibleToUser

    override val isClickable: Boolean = info.isClickable

    override val isSelected: Boolean = info.isSelected

    override val bounds: NodeBounds = run {
        val rect = android.graphics.Rect()
        @Suppress("DEPRECATION")
        info.getBoundsInScreen(rect)
        NodeBounds(left = rect.left, top = rect.top, right = rect.right, bottom = rect.bottom)
    }

    override val childCount: Int = info.childCount

    override fun getChild(index: Int): AccessibilityNode? {
        if (index < 0 || index >= info.childCount) return null
        val child = info.getChild(index) ?: return null
        return AndroidAccessibilityNode(child)
    }

    override fun performClick(): Boolean = try {
        info.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    } catch (error: SecurityException) {
        false
    }
}
