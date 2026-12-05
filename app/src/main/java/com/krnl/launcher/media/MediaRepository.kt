package com.krnl.launcher.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class MediaPlaybackInfo(
    val hasPermission: Boolean = false,
    val hasActiveSession: Boolean = false,
    val isPlaying: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val packageName: String = ""
)

class MediaRepository(private val context: Context) {

    private val mediaSessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
    private val listenerComponent = ComponentName(context, KrnlMediaListenerService::class.java)

    private val _playback = MutableStateFlow(MediaPlaybackInfo())
    val playback: StateFlow<MediaPlaybackInfo> = _playback.asStateFlow()

    private var activeController: MediaController? = null
    private var sessionsListenerRegistered = false

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = emitCurrentState()
        override fun onMetadataChanged(metadata: MediaMetadata?) = emitCurrentState()
        override fun onSessionDestroyed() = refreshSessions()
    }

    private val sessionsChangedListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestController(controllers.orEmpty())
    }

    fun isNotificationAccessGranted(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ).orEmpty()
        return enabled.contains(context.packageName)
    }

    fun openNotificationAccessSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun refreshSessions() {
        val manager = mediaSessionManager
        val granted = isNotificationAccessGranted()
        if (!granted || manager == null) {
            unbindController()
            _playback.value = MediaPlaybackInfo(hasPermission = false)
            return
        }

        if (!sessionsListenerRegistered) {
            runCatching {
                manager.addOnActiveSessionsChangedListener(
                    sessionsChangedListener,
                    listenerComponent
                )
                sessionsListenerRegistered = true
            }
        }

        val controllers = runCatching {
            manager.getActiveSessions(listenerComponent)
        }.getOrDefault(emptyList())

        bindBestController(controllers)
    }

    private fun bindBestController(controllers: List<MediaController>) {
        val best = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull {
            !it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()
        } ?: controllers.firstOrNull()

        if (activeController?.sessionToken != best?.sessionToken) {
            unbindController()
            activeController = best
            runCatching { activeController?.registerCallback(controllerCallback) }
        }
        emitCurrentState()
    }

    private fun emitCurrentState() {
        val controller = activeController
        if (controller == null) {
            _playback.value = MediaPlaybackInfo(hasPermission = true, hasActiveSession = false)
            return
        }

        val meta = controller.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val state = controller.playbackState?.state
        val isPlaying = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING

        _playback.value = MediaPlaybackInfo(
            hasPermission = true,
            hasActiveSession = title.isNotBlank() || isPlaying,
            isPlaying = isPlaying,
            title = title,
            artist = artist,
            packageName = controller.packageName
        )
    }

    fun togglePlayPause() {
        val controller = activeController ?: return
        val controls = controller.transportControls
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
        runCatching {
            if (isPlaying) controls.pause() else controls.play()
        }
    }

    fun skipNext() {
        runCatching { activeController?.transportControls?.skipToNext() }
    }

    fun skipPrevious() {
        runCatching { activeController?.transportControls?.skipToPrevious() }
    }

    fun resume() {
        val controller = activeController
        if (controller != null) {
            runCatching { controller.transportControls.play() }
            return
        }
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val t = SystemClock.uptimeMillis()
        runCatching {
            audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY, 0))
        }
    }

    fun openPlayer(fallbackPackage: String) {
        val pkg = activeController?.packageName ?: fallbackPackage.ifBlank { null } ?: return
        runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent != null) context.startActivity(intent)
        }
    }

    private fun unbindController() {
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        activeController = null
    }

    fun cleanup() {
        unbindController()
        if (sessionsListenerRegistered) {
            runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener) }
            sessionsListenerRegistered = false
        }
    }
}
