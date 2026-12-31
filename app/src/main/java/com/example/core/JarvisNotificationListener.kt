package com.example.core

import android.app.Notification
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.Normalizer

private const val TAG = "JarvisNotifListener"
private const val MAX_STORED_MESSAGES = 20

/**
 * Snapshot of an incoming replyable message captured via Android's official
 * NotificationListenerService (supports WhatsApp, SMS/Messages, Telegram, etc.
 * without requiring sensitive READ_SMS / SEND_SMS permissions).
 */
data class IncomingMessage(
    val key: String,
    val appLabel: String,
    val packageName: String,
    val sender: String,
    val text: String,
    val timestampMs: Long,
    val replyAction: Notification.Action?,
    val remoteInput: RemoteInput?,
) {
    val canReply: Boolean get() = replyAction != null && remoteInput != null
}

object IncomingMessageHub {
    private val _messages = MutableStateFlow<List<IncomingMessage>>(emptyList())
    val messages: StateFlow<List<IncomingMessage>> = _messages.asStateFlow()

    fun isPermissionGranted(context: Context): Boolean {
        val cn = ComponentName(context, JarvisNotificationListener::class.java)
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        return flat.split(":").any { entry ->
            ComponentName.unflattenFromString(entry) == cn
        }
    }

    fun openAccessSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    internal fun onMessagePosted(msg: IncomingMessage) {
        val current = _messages.value.filterNot { it.key == msg.key }
        _messages.value = (listOf(msg) + current).take(MAX_STORED_MESSAGES)
    }

    internal fun onMessageRemoved(key: String) {
        _messages.value = _messages.value.filterNot { it.key == key }
    }

    fun clearAll() {
        _messages.value = emptyList()
    }

    fun findTarget(senderQuery: String?): IncomingMessage? {
        val list = _messages.value
        if (list.isEmpty()) return null
        if (senderQuery.isNullOrBlank()) {
            return list.firstOrNull { it.canReply } ?: list.first()
        }
        val q = norm(senderQuery)
        return list.firstOrNull { it.canReply && norm(it.sender).contains(q) }
            ?: list.firstOrNull { norm(it.sender).contains(q) }
    }

    fun replyTo(context: Context, target: IncomingMessage, replyText: String): Result<String> {
        val action = target.replyAction
        val remoteInput = target.remoteInput
        if (action == null || remoteInput == null) {
            return Result.failure(IllegalStateException("Este mensaje no permite respuesta directa."))
        }
        return runCatching {
            val intent = Intent()
            val bundle = Bundle().apply {
                putCharSequence(remoteInput.resultKey, replyText.trim())
            }
            RemoteInput.addResultsToIntent(arrayOf(remoteInput), intent, bundle)
            action.actionIntent.send(context, 0, intent)
            onMessageRemoved(target.key)
            "Listo, le respondí a ${target.sender}: $replyText."
        }
    }

    fun buildUnreadSummary(limit: Int = 4): String {
        val list = _messages.value
        if (list.isEmpty()) return "No tienes mensajes nuevos registrados."
        val recent = list.take(limit)
        val body = recent.joinToString(". ") { msg ->
            "${msg.sender} en ${msg.appLabel} dice: ${msg.text.take(120)}"
        }
        return if (list.size > limit) {
            "Tienes ${list.size} mensajes recientes. $body."
        } else {
            "Tienes ${list.size} mensaje(s). $body."
        }
    }

    private fun norm(s: String): String {
        val nfd = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        return nfd
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}

class JarvisNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val notification = sbn.notification ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            )?.toString()?.trim().orEmpty()

        val (replyAction, remoteInput) = findReplyAction(notification)
        val isMessaging = replyAction != null ||
            notification.category == Notification.CATEGORY_MESSAGE ||
            pkg.contains("whatsapp", ignoreCase = true) ||
            pkg.contains("telegram", ignoreCase = true) ||
            pkg.contains("messaging", ignoreCase = true) ||
            pkg.contains("mms", ignoreCase = true) ||
            pkg.contains("orca", ignoreCase = true)

        if (!isMessaging || (title.isBlank() && text.isBlank())) return

        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(shortAppName(pkg))

        IncomingMessageHub.onMessagePosted(
            IncomingMessage(
                key = sbn.key ?: "$pkg:${sbn.id}",
                appLabel = appLabel,
                packageName = pkg,
                sender = title.ifBlank { appLabel },
                text = text.ifBlank { "Mensaje multimedia" },
                timestampMs = sbn.postTime,
                replyAction = replyAction,
                remoteInput = remoteInput,
            ),
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn?.key?.let { IncomingMessageHub.onMessageRemoved(it) }
    }

    private fun findReplyAction(notification: Notification): Pair<Notification.Action?, RemoteInput?> {
        val actions = notification.actions ?: return null to null
        for (action in actions) {
            val inputs = action.remoteInputs ?: continue
            val textInput = inputs.firstOrNull { it.allowFreeFormInput } ?: inputs.firstOrNull()
            if (textInput != null) {
                return action to textInput
            }
        }
        return null to null
    }

    private fun shortAppName(pkg: String): String = when {
        pkg.contains("whatsapp", ignoreCase = true) -> "WhatsApp"
        pkg.contains("telegram", ignoreCase = true) -> "Telegram"
        pkg.contains("messaging", ignoreCase = true) || pkg.contains("mms", ignoreCase = true) -> "Mensajes"
        else -> pkg.substringAfterLast('.')
            .replaceFirstChar { it.uppercase() }
    }

    override fun onListenerConnected() {
        Log.i(TAG, "JARVIS notification listener connected.")
        runCatching {
            activeNotifications?.forEach { onNotificationPosted(it) }
        }
    }
}
