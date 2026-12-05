package com.krnl.launcher

import android.app.Application
import com.krnl.launcher.data.repository.AppRepository
import com.krnl.launcher.data.repository.SettingsRepository
import com.krnl.launcher.data.repository.TelemetryRepository
import com.krnl.launcher.data.repository.UsageStatsRepository
import com.krnl.launcher.media.MediaRepository

class KrnlApplication : Application() {

    lateinit var appRepository: AppRepository
        private set

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var telemetryRepository: TelemetryRepository
        private set

    lateinit var mediaRepository: MediaRepository
        private set

    lateinit var usageStatsRepository: UsageStatsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        appRepository = AppRepository(this)
        settingsRepository = SettingsRepository(this)
        telemetryRepository = TelemetryRepository(this)
        mediaRepository = MediaRepository(this)
        usageStatsRepository = UsageStatsRepository(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            usageStatsRepository.trimCaches()
            mediaRepository.trimCaches()
        }
    }

    override fun onTerminate() {
        appRepository.cleanup()
        mediaRepository.cleanup()
        super.onTerminate()
    }
}
