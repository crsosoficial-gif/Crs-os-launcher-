package com.iliasmusic.crsos

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.mutableStateOf

data class Note(val key: String, val pkg: String, val title: String, val text: String,
                val open: PendingIntent?, val clearable: Boolean)

class Notifications : NotificationListenerService() {
    companion object {
        val list = mutableStateOf<List<Note>>(emptyList())
        var service: Notifications? = null
    }

    private fun refresh() {
        list.value = runCatching { activeNotifications }.getOrNull().orEmpty()
            .filter { it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
            .sortedByDescending { it.postTime }
            .map {
                val x = it.notification.extras
                Note(it.key, it.packageName, x.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
                    x.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
                    it.notification.contentIntent, it.isClearable)
            }
    }

    override fun onListenerConnected() { service = this; refresh() }
    override fun onListenerDisconnected() { service = null; list.value = emptyList() }
    override fun onNotificationPosted(sbn: StatusBarNotification) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = refresh()
}
