package com.krnl.launcher

import android.app.Application
import com.krnl.launcher.data.repository.AppRepository
import com.krnl.launcher.data.repository.NotesRepository
import com.krnl.launcher.data.repository.PayRepository
import com.krnl.launcher.data.repository.ReminderRepository
import com.krnl.launcher.data.repository.StartRepository
import com.krnl.launcher.data.repository.TileIconCache
import com.krnl.launcher.data.repository.UsageStatsRepository
import com.krnl.launcher.data.repository.WidgetRepository
import com.krnl.launcher.media.MediaRepository
import com.krnl.launcher.ui.StartController
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class KrnlApplication : Application() {

    val ioExecutor: ExecutorService = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "krnl-io").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }
    }

    lateinit var appRepository: AppRepository
        private set

    lateinit var startRepository: StartRepository
        private set

    lateinit var tileIconCache: TileIconCache
        private set

    lateinit var controller: StartController
        private set

    private val mediaLazy = lazy { MediaRepository(this, appRepository::cachedLabelForPackage, appRepository::cachePackageLabel) }
    val mediaRepository by mediaLazy

    private val usageLazy = lazy { UsageStatsRepository(this, appRepository::cachedLabelForPackage, appRepository::cachePackageLabel) }
    val usageStatsRepository by usageLazy

    val notesRepository by lazy { NotesRepository(this) }

    val reminderRepository by lazy { ReminderRepository(this) }

    val payRepository by lazy { PayRepository(this) }

    private val widgetLazy = lazy { WidgetRepository(this) }
    val widgetRepository by widgetLazy

    fun releaseWidgets() {
        if (widgetLazy.isInitialized()) widgetLazy.value.release()
    }

    override fun onCreate() {
        super.onCreate()
        startRepository = StartRepository(this)
        tileIconCache = TileIconCache(this, ioExecutor)
        appRepository = AppRepository(this, ioExecutor)
        controller = StartController(this)
        appRepository.start(startRepository.state.value.tiles.mapTo(HashSet()) { it.key })
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_MODERATE) {
            tileIconCache.trim()
        }
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            if (usageLazy.isInitialized()) usageLazy.value.trimCaches()
            if (mediaLazy.isInitialized()) mediaLazy.value.trimCaches()
        }
    }

    override fun onTerminate() {
        appRepository.cleanup()
        releaseWidgets()
        super.onTerminate()
    }
}
