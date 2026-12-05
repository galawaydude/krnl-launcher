package com.krnl.launcher.media

import android.service.notification.NotificationListenerService

/**
 * Minimal NotificationListenerService required by Android's MediaSessionManager
 * to observe active music/media sessions (Spotify, YouTube Music, Apple Music, etc.)
 * without reading or storing personal notification content.
 */
class KrnlMediaListenerService : NotificationListenerService()
