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
    private var recipientSelected = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pending = getSharedPreferences("pending", 0)
        val target = pending.getString("package", "com.whatsapp") ?: "com.whatsapp"
        if (event?.packageName?.toString() != target) return
        val text = pending.getString("text", "") ?: ""
        val photo = pending.getString("photoUri", "") ?: ""
        if (text.isBlank() && photo.isBlank()) return
        val id = pending.getInt("id", 0)
        if (working && activeId == id) {
            handler.removeCallbacks(retryTask)
            handler.post(retryTask)
            return
        }
        activeId = id
        attempts = 0
        recipientSelected = false
        working = true
        handler.removeCallbacks(retryTask)
        handler.post(retryTask)
    }

    private val retryTask = object : Runnable {
        override fun run() {
            val pending = getSharedPreferences("pending", 0)
            val text = pending.getString("text", "") ?: ""
            val photo = pending.getString("photoUri", "") ?: ""
            val phone = pending.getString("phone", "") ?: ""
            val id = pending.getInt("id", 0)
            val target = pending.getString("package", "com.whatsapp") ?: "com.whatsapp"
            if ((text.isBlank() && photo.isBlank()) || id != activeId) {
                working = false
                return
            }
            val root = rootInActiveWindow
            if (root?.packageName?.toString() != target) {
                retryLater()
                return
            }

            if (photo.isNotBlank()) {
                processPhoto(root, phone, id)
                return
            }

            val field = findEditable(root)
            if (field == null) { retryLater(); return }
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            }
            if (!field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                retryLater()
                return
            }
            handler.postDelayed({
                val freshRoot = rootInActiveWindow
                if (freshRoot?.packageName?.toString() != target) {
                    retryLater()
                    return@postDelayed
                }
                val send = findSend(freshRoot)
                if (send != null && send.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    sent(id, "Mesaj gönderme işlemi başlatıldı",
                        "Program WhatsApp'taki Gönder düğmesine bastı. Teslim edildiği anlamına gelmez.")
                } else retryLater()
            }, 500)
        }
    }

    private fun processPhoto(root: AccessibilityNodeInfo, phone: String, id: Int) {
        if (!recipientSelected) {
            val digits = phone.filter { it.isDigit() }
            val key = if (digits.length >= 7) digits.takeLast(7) else digits
            val match = if (key.isNotBlank()) findPhoneMatch(root, key) else null
            if (match != null) {
                val clickable = clickableParent(match) ?: match
                if (clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    recipientSelected = true
                    handler.postDelayed(retryTask, 900)
                    return
                }
            }
            // Bazı WhatsApp sürümlerinde alıcı arama alanı bulunur.
            val search = findSearchField(root)
            if (search != null && phone.isNotBlank()) {
                val args = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, phone)
                }
                if (search.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                    retryLater()
                    return
                }
            }
            retryLater()
            return
        }

        val send = findSend(root)
        if (send != null && send.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            sent(id, "Fotoğraf gönderme işlemi başlatıldı",
                "Program WhatsApp'taki Gönder düğmesine bastı. Teslim edildiği anlamına gelmez.")
            return
        }

        val next = findContinue(root)
        if (next != null && next.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            handler.postDelayed(retryTask, 900)
            return
        }
        retryLater()
    }

    private fun sent(id: Int, title: String, body: String) {
        showStatus(title, body, id)
        getSharedPreferences("pending", 0).edit()
            .remove("text").remove("photoUri").remove("phone").remove("id").apply()
        working = false
        handler.removeCallbacks(retryTask)
    }

    private fun retryLater() {
        attempts++
        if (attempts >= 30) {
            showStatus("Otomatik gönderim tamamlanamadı",
                "WhatsApp ekranında alıcı veya Gönder düğmesi bulunamadı. Telefonun kilidini açıp WhatsApp ve erişilebilirlik iznini kontrol et.", activeId)
            working = false
            return
        }
        handler.removeCallbacks(retryTask)
        handler.postDelayed(retryTask, 700)
    }

    private fun showStatus(title: String, body: String, id: Int) {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && manager.getNotificationChannel("delivery_status") == null) {
            manager.createNotificationChannel(android.app.NotificationChannel(
                "delivery_status", "Mesaj durumu", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val builder = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, "delivery_status") else Notification.Builder(this)
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title).setContentText(body).setAutoCancel(true)
        manager.notify(if (id == 0) 9000 else id, builder.build())
    }

    private fun findEditable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable && node.isVisibleToUser && node.isEnabled) return node
        for (i in 0 until node.childCount) findEditable(node.getChild(i))?.let { return it }
        return null
    }

    private fun findSearchField(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val hint = node.hintText?.toString()?.lowercase() ?: ""
        val label = (node.text?.toString() ?: node.contentDescription?.toString() ?: "").lowercase()
        val viewId = node.viewIdResourceName?.lowercase() ?: ""
        val isSearch = hint.contains("search") || hint.contains("ara") ||
            label.contains("search") || label.contains("ara") || viewId.contains("search")
        if (node.isEditable && node.isVisibleToUser && node.isEnabled && isSearch) return node
        for (i in 0 until node.childCount) findSearchField(node.getChild(i))?.let { return it }
        return null
    }

    private fun findPhoneMatch(node: AccessibilityNodeInfo, digits: String): AccessibilityNodeInfo? {
        val visible = ((node.text?.toString() ?: "") + " " +
            (node.contentDescription?.toString() ?: "")).filter { it.isDigit() }
        if (visible.contains(digits) && node.isVisibleToUser) return node
        for (i in 0 until node.childCount) findPhoneMatch(node.getChild(i), digits)?.let { return it }
        return null
    }

    private fun clickableParent(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        repeat(6) {
            if (current?.isClickable == true && current.isEnabled) return current
            current = current?.parent
        }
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

    private fun findContinue(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val label = (node.contentDescription?.toString() ?: node.text?.toString() ?: "").lowercase()
        if (node.isClickable && node.isEnabled &&
            (label == "next" || label == "ileri" || label == "tamam" || label == "done" ||
             label == "forward" || label == "ilet" || label == "paylaş")) return node
        for (i in 0 until node.childCount) findContinue(node.getChild(i))?.let { return it }
        return null
    }

    override fun onInterrupt() {
        handler.removeCallbacks(retryTask)
        working = false
    }
}
