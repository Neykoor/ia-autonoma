package com.ia.control

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ScreenService : AccessibilityService() {

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    fun read(): String = nodes()
        .filterNot { it.isPassword }
        .mapNotNull { node ->
            label(node).takeIf { it.isNotBlank() }?.let { if (node.isClickable) "[botón] $it" else it }
        }
        .distinct()
        .take(60)
        .joinToString("\n")

    fun tap(text: String): Boolean {
        val all = nodes()
        val found = all.firstOrNull { label(it).equals(text, true) }
            ?: all.firstOrNull { label(it).contains(text, true) }
        val target = generateSequence(found) { it.parent }.firstOrNull { it.isClickable }
        return target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }

    fun write(text: String): Boolean {
        val field = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        if (field.isPassword) return false
        val arguments = Bundle()
        arguments.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        return field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
    }

    fun scroll(forward: Boolean): Boolean {
        val action =
            if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        return nodes().firstOrNull { it.isScrollable }?.performAction(action) == true
    }

    fun back() = performGlobalAction(GLOBAL_ACTION_BACK)

    fun home() = performGlobalAction(GLOBAL_ACTION_HOME)

    fun isOwnWindow() = rootInActiveWindow?.packageName == packageName

    private fun label(node: AccessibilityNodeInfo) =
        (node.text ?: node.contentDescription)?.toString().orEmpty()

    private fun nodes(): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        fun visit(node: AccessibilityNodeInfo?) {
            if (node == null || result.size >= 500) return
            if (node.isVisibleToUser) result.add(node)
            for (index in 0 until node.childCount) visit(node.getChild(index))
        }
        visit(rootInActiveWindow)
        return result
    }

    companion object {
        var instance: ScreenService? = null
            private set
    }
}
