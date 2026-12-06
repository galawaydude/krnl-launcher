package com.krnl.launcher

import android.app.Application
import com.krnl.launcher.data.repository.AiRepository
import com.krnl.launcher.data.repository.AppRepository
import com.krnl.launcher.data.repository.IconPackRepository
import com.krnl.launcher.data.repository.SettingsRepository
import com.krnl.launcher.data.repository.StartRepository
import com.krnl.launcher.data.repository.TelemetryRepository
import com.krnl.launcher.data.repository.TileIconCache
import com.krnl.launcher.data.repository.UpiRepository
import com.krnl.launcher.data.repository.UsageStatsRepository
import com.krnl.launcher.media.MediaRepository

class KrnlApplication : Application() {

    lateinit var appRepository: AppRepository
        private set

    lateinit var startRepository: StartRepository
        private set

    lateinit var tileIconCache: TileIconCache
        private set

    val settingsRepository by lazy { SettingsRepository(this) }
    val telemetryRepository by lazy { TelemetryRepository(this) }
    val mediaRepository by lazy { MediaRepository(this, appRepository::cachedLabelForPackage, appRepository::cachePackageLabel) }
    val usageStatsRepository by lazy { UsageStatsRepository(this, appRepository::cachedLabelForPackage, appRepository::cachePackageLabel) }
    val upiRepository by lazy { UpiRepository(this, appRepository::cachedLabelForPackage, appRepository::cachePackageLabel) }
    val aiRepository by lazy { AiRepository(this) }
    val iconPackRepository by lazy { IconPackRepository(this) }

    override fun onCreate() {
        super.onCreate()
        startRepository = StartRepository(this)
        tileIconCache = TileIconCache(this)
        appRepository = AppRepository(this)
        appRepository.start(startRepository.state.value.tiles.mapTo(HashSet()) { it.key })
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) tileIconCache.trim()
    }

    override fun onTerminate() {
        appRepository.cleanup()
        super.onTerminate()
    }
}
