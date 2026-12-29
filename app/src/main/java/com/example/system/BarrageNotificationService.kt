package com.example.system

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object BarrageNotificationBus {
    private val _messages = MutableSharedFlow<BarrageMessage>(extraBufferCapacity = 24)
    val messages: SharedFlow<BarrageMessage> = _messages.asSharedFlow()

    fun emit(appLabel: String, text: String) {
        val clean = text.replace("\n", " ").trim()
        if (clean.isEmpty()) return
        _messages.tryEmit(
            BarrageMessage(
                id = System.nanoTime(),
                appLabel = appLabel.ifBlank { "Alert" },
                text = clean.take(120)
            )
        )
    }

    fun isListenerEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        val expected = ComponentName(context, ApexBarrageListenerService::class.java).flattenToString()
        val expectedShort = ComponentName(context, ApexBarrageListenerService::class.java).flattenToShortString()
        return flat.split(":").any { it.equals(expected, true) || it.equals(expectedShort, true) }
    }

    fun openListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

class ApexBarrageListenerService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notif = sbn ?: return
        if (notif.packageName == packageName) return
        if (notif.isOngoing) return

        val extras = notif.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val messageBody = body.ifBlank { bigText }
        if (messageBody.isBlank() && title.isBlank()) return

        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(notif.packageName, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(notif.packageName.substringAfterLast('.'))

        val combined = when {
            title.isNotBlank() && messageBody.isNotBlank() -> "$title: $messageBody"
            messageBody.isNotBlank() -> messageBody
            else -> title
        }
        BarrageNotificationBus.emit(appLabel = appLabel, text = combined)
    }
}
