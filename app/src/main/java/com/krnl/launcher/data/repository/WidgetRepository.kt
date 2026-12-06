package com.krnl.launcher.data.repository

import android.app.AlarmManager
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.Settings
import com.krnl.launcher.KrnlApplication
import com.krnl.launcher.domain.WidgetKind
import com.krnl.launcher.media.MediaPlaybackInfo
import com.krnl.launcher.util.StateHolder

data class UsageLine(val label: String, val duration: String)

data class WidgetData(
    val usageAllowed: Boolean = true,
    val screenTimeMs: Long = -1L,
    val topApps: List<UsageLine> = emptyList(),
    val music: MediaPlaybackInfo = MediaPlaybackInfo(),
    val torchOn: Boolean = false,
    val torchAvailable: Boolean = false,
    val nextAlarmMs: Long = 0L
)

class WidgetRepository(private val app: KrnlApplication) {

    val data = StateHolder(WidgetData())

    private val camera by lazy { app.getSystemService(CameraManager::class.java) }
    private val torchId: String? by lazy {
        runCatching {
            camera?.cameraIdList?.firstOrNull { id ->
                camera?.getCameraCharacteristics(id)?.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
    private var torchCallback: CameraManager.TorchCallback? = null
    private var musicUnsub: (() -> Unit)? = null

    fun refresh(kinds: Set<WidgetKind>) {
        if (WidgetKind.TORCH in kinds) watchTorch()
        if (WidgetKind.MUSIC in kinds) watchMusic()
        if (WidgetKind.ALARM in kinds) {
            val next = runCatching { app.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime }.getOrNull() ?: 0L
            data.update { it.copy(nextAlarmMs = next) }
        }
        if (WidgetKind.WELLBEING in kinds) {
            app.ioExecutor.execute {
                val snap = runCatching { app.usageStatsRepository.snapshotToday() }.getOrNull() ?: return@execute
                data.update {
                    it.copy(
                        usageAllowed = snap.hasPermission,
                        screenTimeMs = if (snap.hasPermission) snap.totalScreenTimeMs else -1L,
                        topApps = snap.topApps.take(3).map { a -> UsageLine(a.label, a.formattedDuration) }
                    )
                }
            }
        }
    }

    private fun watchTorch() {
        val id = torchId
        if (id == null) {
            data.update { it.copy(torchAvailable = false) }
            return
        }
        if (torchCallback != null) return
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == id) data.update { it.copy(torchOn = enabled, torchAvailable = true) }
            }

            override fun onTorchModeUnavailable(cameraId: String) {
                if (cameraId == id) data.update { it.copy(torchOn = false, torchAvailable = false) }
            }
        }
        runCatching { camera?.registerTorchCallback(cb, Handler(Looper.getMainLooper())) }
        torchCallback = cb
        data.update { it.copy(torchAvailable = true) }
    }

    private fun watchMusic() {
        app.mediaRepository.refreshSessions()
        if (musicUnsub != null) return
        musicUnsub = app.mediaRepository.playback.observe { p -> data.update { it.copy(music = p) } }
    }

    fun toggleTorch() {
        val id = torchId ?: return
        runCatching { camera?.setTorchMode(id, !data.value.torchOn) }
    }

    fun tapMusic() {
        val media = app.mediaRepository
        val m = data.value.music
        when {
            !m.hasPermission -> media.openNotificationAccessSettings()
            m.hasActiveSession -> media.togglePlayPause()
            else -> media.resume()
        }
    }

    fun prevMusic() {
        val media = app.mediaRepository
        val m = data.value.music
        if (!m.hasPermission) media.openNotificationAccessSettings() else media.skipPrevious()
    }

    fun nextMusic() {
        val media = app.mediaRepository
        val m = data.value.music
        if (!m.hasPermission) media.openNotificationAccessSettings() else media.skipNext()
    }

    fun openMusicApp(): Boolean {
        val media = app.mediaRepository
        val m = data.value.music
        return when {
            !m.hasPermission -> {
                media.openNotificationAccessSettings()
                false
            }
            m.packageName.isNotBlank() || m.hasActiveSession -> {
                if (!media.openPlayer(m.packageName)) {
                    media.resume()
                    false
                } else {
                    true
                }
            }
            else -> {
                media.resume()
                false
            }
        }
    }

    fun openWellbeing() {
        if (!data.value.usageAllowed) {
            app.usageStatsRepository.openUsageAccessSettings()
            return
        }
        val wellbeing = Intent().setClassName(
            "com.google.android.apps.wellbeing",
            "com.google.android.apps.wellbeing.settings.TopLevelSettingsActivity"
        )
        if (!start(wellbeing)) start(Intent(Settings.ACTION_SETTINGS))
    }

    fun openAlarms() {
        start(Intent(AlarmClock.ACTION_SHOW_ALARMS))
    }

    private fun start(intent: Intent): Boolean = runCatching {
        app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)

    fun release() {
        torchCallback?.let { cb -> runCatching { camera?.unregisterTorchCallback(cb) } }
        torchCallback = null
        musicUnsub?.invoke()
        musicUnsub = null
    }
}
