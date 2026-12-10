package com.krnl.launcher.data.repository

import android.app.AlarmManager
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.Settings
import com.krnl.launcher.KrnlApplication
import com.krnl.launcher.domain.Reminder
import com.krnl.launcher.domain.WidgetKind
import com.krnl.launcher.media.MediaPlaybackInfo
import com.krnl.launcher.media.NavInfo
import com.krnl.launcher.media.NavState
import com.krnl.launcher.util.StateHolder

data class UsageLine(val label: String, val duration: String)

data class WidgetData(
    val usageAllowed: Boolean = true,
    val screenTimeMs: Long = -1L,
    val topApps: List<UsageLine> = emptyList(),
    val music: MediaPlaybackInfo = MediaPlaybackInfo(),
    val torchOn: Boolean = false,
    val torchAvailable: Boolean = false,
    val torchLevel: Int = 1,
    val torchMax: Int = 1,
    val nextAlarmMs: Long = 0L,
    val reminders: List<Reminder> = emptyList(),
    val nav: NavInfo = NavInfo(),
    val payApp: String = "",
    val payLabel: String = ""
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
    private val torchMax: Int by lazy {
        val id = torchId ?: return@lazy 1
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@lazy 1
        runCatching { camera?.getCameraCharacteristics(id)?.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) }.getOrNull()?.coerceAtLeast(1) ?: 1
    }
    private val torchDefault: Int by lazy {
        val id = torchId ?: return@lazy 1
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@lazy 1
        runCatching { camera?.getCameraCharacteristics(id)?.get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL) }.getOrNull()?.coerceIn(1, torchMax) ?: 1
    }
    private val widgetPrefs by lazy { app.getSharedPreferences("krnl_widgets", android.content.Context.MODE_PRIVATE) }
    private var torchCallback: CameraManager.TorchCallback? = null
    private var musicUnsub: (() -> Unit)? = null
    private var remindersUnsub: (() -> Unit)? = null
    private var navUnsub: (() -> Unit)? = null

    fun refresh(kinds: Set<WidgetKind>) {
        if (WidgetKind.TORCH in kinds) watchTorch()
        if (WidgetKind.REMINDERS in kinds && remindersUnsub == null) {
            remindersUnsub = app.reminderRepository.reminders.observe { list -> data.update { it.copy(reminders = list) } }
        }
        if (WidgetKind.NAV in kinds && navUnsub == null) {
            navUnsub = NavState.info.observe { nav -> data.update { it.copy(nav = nav) } }
        }
        if (WidgetKind.PAY in kinds) refreshPay()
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
        val max = torchMax
        val saved = widgetPrefs.getInt(K_TORCH_LEVEL, torchDefault).coerceIn(1, max)
        data.update { it.copy(torchMax = max, torchLevel = saved) }
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == id) data.update { it.copy(torchOn = enabled, torchAvailable = true) }
            }

            override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
                if (cameraId == id && newStrengthLevel in 1..max) data.update { it.copy(torchLevel = newStrengthLevel) }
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
        val turnOn = !data.value.torchOn
        if (turnOn && torchMax > 1 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val level = data.value.torchLevel.coerceIn(1, torchMax)
            if (runCatching { camera?.turnOnTorchWithStrengthLevel(id, level) }.isSuccess) return
        }
        runCatching { camera?.setTorchMode(id, turnOn) }
    }

    fun setTorchLevel(level: Int) {
        val id = torchId ?: return
        val max = torchMax
        val l = level.coerceIn(1, max)
        widgetPrefs.edit().putInt(K_TORCH_LEVEL, l).apply()
        data.update { it.copy(torchLevel = l) }
        if (max > 1 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { camera?.turnOnTorchWithStrengthLevel(id, l) }
        } else if (!data.value.torchOn) {
            runCatching { camera?.setTorchMode(id, true) }
        }
    }

    fun refreshPay() {
        app.ioExecutor.execute {
            val chosen = app.payRepository.resolve(app.startRepository.state.value.upiApp)
            data.update { it.copy(payApp = chosen?.packageName.orEmpty(), payLabel = chosen?.label.orEmpty()) }
        }
    }

    fun pay(action: com.krnl.launcher.data.repository.PayAction): Boolean {
        val pkg = data.value.payApp.ifBlank { app.payRepository.resolve(app.startRepository.state.value.upiApp)?.packageName.orEmpty() }
        if (pkg.isBlank()) return false
        return app.payRepository.run(pkg, action)
    }

    fun openNav() {
        NavState.open(app)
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
        remindersUnsub?.invoke()
        remindersUnsub = null
        navUnsub?.invoke()
        navUnsub = null
    }

    private companion object {
        const val K_TORCH_LEVEL = "torch_level"
    }
}
