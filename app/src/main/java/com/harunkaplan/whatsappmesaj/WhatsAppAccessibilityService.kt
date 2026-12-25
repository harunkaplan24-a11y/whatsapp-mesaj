package com.harunkaplan.whatsappmesaj

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class WhatsAppAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var activeId = -1
    private var attempts = 0
    private var working = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pending = getSharedPreferences("pending", 0)
        val target = pending.getString("package", "com.whatsapp") ?: "com.whatsapp"
        if (event?.packageName?.toString() != target) return
        val text = pending.getString("text", "") ?: ""
        if (text.isBlank()) return
        val id = pending.getInt("id", 0)
        if (working && activeId == id) return
        activeId = id
        attempts = 0
        working = true
        handler.removeCallbacks(retryTask)
        handler.post(retryTask)
    }

    private val retryTask = object : Runnable {
        override fun run() {
            val pending = getSharedPreferences("pending", 0)
            val text = pending.getString("text", "") ?: ""
            val id = pending.getInt("id", 0)
            val target = pending.getString("package", "com.whatsapp") ?: "com.whatsapp"
            if (text.isBlank() || id != activeId) { working = false; return }
            if (rootInActiveWindow?.packageName?.toString() != target) {
                retryLater(); return
            }

            val root = rootInActiveWindow
            val field = root?.let { findEditable(it) }
            if (field == null) { retryLater(); return }
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            if (!field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                retryLater(); return
            }

            handler.postDelayed({
                val freshRoot = rootInActiveWindow
                if (freshRoot?.packageName?.toString() != target) { retryLater(); return@postDelayed }
                val send = freshRoot.let { findSend(it) }
                if (send != null && send.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    showStatus("Mesaj gönderme işlemi başlatıldı",
                        "Program WhatsApp'taki Gönder düğmesine bastı. Teslim edildiği anlamına gelmez.", id)
                    pending.edit().remove("text").remove("id").apply()
                    working = false
                } else retryLater()
            }, 350)
        }
    }

    private fun retryLater() {
        attempts++
        if (attempts >= 20) {
            showStatus("Mesaj gönderilemedi",
                "WhatsApp sohbetinde mesaj alanı veya Gönder düğmesi bulunamadı. Ekranı ve erişilebilirlik iznini kontrol et.", activeId)
            working = false
            return
        }
        handler.postDelayed(retryTask, 500)
    }

    private fun showStatus(title: String, body: String, id: Int) {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && manager.getNotificationChannel("delivery_status") == null) {
            manager.createNotificationChannel(android.app.NotificationChannel("delivery_status", "Mesaj durumu", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "delivery_status") else Notification.Builder(this)
        builder.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body).setAutoCancel(true)
        manager.notify(if (id == 0) 9000 else id, builder.build())
    }

    private fun findEditable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable && node.isVisibleToUser && node.isEnabled) return node
        for (i in 0 until node.childCount) findEditable(node.getChild(i))?.let { return it }
        return null
    }

    private fun findSend(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val label = (node.contentDescription?.toString() ?: node.text?.toString() ?: "").lowercase()
        val id = node.viewIdResourceName?.lowercase() ?: ""
        if (node.isClickable && node.isEnabled &&
            (label == "send" || label == "gönder" || label.contains("send message") ||
             label.contains("mesaj gönder") || id.contains("send"))) return node
        for (i in 0 until node.childCount) findSend(node.getChild(i))?.let { return it }
        return null
    }

    override fun onInterrupt() {
        handler.removeCallbacks(retryTask)
        working = false
    }
}