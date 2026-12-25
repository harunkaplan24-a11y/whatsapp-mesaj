package com.harunkaplan.whatsappmesaj

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class WhatsAppAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pending = getSharedPreferences("pending",0)
        val targetPackage = pending.getString("package","com.whatsapp") ?: "com.whatsapp"
        if (event?.packageName?.toString() != targetPackage) return
        val text = pending.getString("text","") ?: ""
        val photoText = pending.getString("photoUri","") ?: ""
        if (photoText.isNotBlank()) {
            try {
                val uri = Uri.parse(photoText)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "image/*"; putExtra(Intent.EXTRA_STREAM,uri)
                    if (text.isNotBlank()) putExtra(Intent.EXTRA_TEXT,text)
                    setPackage(targetPackage)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(share)
                pending.edit().remove("text").remove("photoUri").remove("id").apply()
            } catch (_: Exception) {}
            return
        }
        if (text.isBlank()) return
        val root = rootInActiveWindow ?: return
        val field = findEditable(root) ?: return
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text) }
        if (!field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args)) return
        val send = findSend(root) ?: return
        if (send.performAction(AccessibilityNodeInfo.ACTION_CLICK)) pending.edit().remove("text").remove("id").apply()
    }
    private fun findEditable(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (n.isEditable && n.isVisibleToUser) return n
        for (i in 0 until n.childCount) findEditable(n.getChild(i))?.let { return it }
        return null
    }
    private fun findSend(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val label = (n.contentDescription?.toString() ?: n.text?.toString() ?: "").lowercase()
        if (n.isClickable && (label.contains("send") || label.contains("gönder"))) return n
        for (i in 0 until n.childCount) findSend(n.getChild(i))?.let { return it }
        return null
    }
    override fun onInterrupt() {}
}