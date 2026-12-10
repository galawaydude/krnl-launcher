package com.krnl.launcher.media

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class KrnlMediaListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val nav = active.lastOrNull { NavState.isNavigation(it) }
        if (nav != null) NavState.onPosted(this, nav) else NavState.clear()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn != null && sbn.packageName == NavState.MAPS) NavState.onPosted(this, sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null) NavState.onRemoved(sbn)
    }

    override fun onListenerDisconnected() {
        NavState.clear()
        super.onListenerDisconnected()
    }
}
