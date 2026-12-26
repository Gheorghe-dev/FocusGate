package com.focusgate.domain.detector.testing

import com.focusgate.domain.detector.AccessibilityNode
import com.focusgate.domain.detector.NodeBounds

/**
 * A synthetic accessibility node.
 *
 * It makes the detectors unit testable without a device: a test describes the screen it
 * wants to simulate and then asserts on the produced [com.focusgate.domain.detector.Detection].
 */
class FakeAccessibilityNode(
    override val viewIdResourceName: String? = null,
    override val contentDescription: String? = null,
    override val text: String? = null,
    override val className: String? = null,
    override val isVisibleToUser: Boolean = true,
    override val isClickable: Boolean = false,
    override val isSelected: Boolean = false,
    override val bounds: NodeBounds = NodeBounds(0, 0, 100, 100),
    private val childNodes: List<FakeAccessibilityNode> = emptyList(),
) : AccessibilityNode {

    /** True after a click was performed on this node. */
    var clicked: Boolean = false
        private set

    override val children: List<AccessibilityNode> get() = childNodes

    override val childCount: Int get() = childNodes.size

    override fun getChild(index: Int): AccessibilityNode? = childNodes.getOrNull(index)

    override fun performClick(): Boolean {
        clicked = true
        return true
    }

    /** Convenience builder for a node with children. */
    class Builder(
        private val viewIdResourceName: String? = null,
        private val contentDescription: String? = null,
        private val text: String? = null,
        private val className: String? = null,
        private val isVisibleToUser: Boolean = true,
        private val isClickable: Boolean = false,
        private val isSelected: Boolean = false,
        private val bounds: NodeBounds = NodeBounds(0, 0, 100, 100),
    ) {
        private val children = mutableListOf<FakeAccessibilityNode>()

        fun child(
            viewIdResourceName: String? = null,
            contentDescription: String? = null,
            text: String? = null,
            className: String? = null,
            isVisibleToUser: Boolean = true,
            isClickable: Boolean = false,
            isSelected: Boolean = false,
            bounds: NodeBounds = NodeBounds(0, 0, 100, 100),
        ): Builder {
            children += FakeAccessibilityNode(
                viewIdResourceName = viewIdResourceName,
                contentDescription = contentDescription,
                text = text,
                className = className,
                isVisibleToUser = isVisibleToUser,
                isClickable = isClickable,
                isSelected = isSelected,
                bounds = bounds,
            )
            return this
        }

        fun build(): FakeAccessibilityNode = FakeAccessibilityNode(
            viewIdResourceName = viewIdResourceName,
            contentDescription = contentDescription,
            text = text,
            className = className,
            isVisibleToUser = isVisibleToUser,
            isClickable = isClickable,
            isSelected = isSelected,
            bounds = bounds,
            childNodes = children.toList(),
        )
    }
}
