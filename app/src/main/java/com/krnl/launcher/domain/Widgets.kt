package com.krnl.launcher.domain

enum class WidgetKind(val key: String, val title: String, val blurb: String, val size: TileSize) {
    WELLBEING("w:wellbeing", "screen time", "how long you've been on your phone today", TileSize.MEDIUM),
    NOTES("w:notes", "notes", "your latest note, swipe the tile to start a new one", TileSize.MEDIUM),
    MUSIC("w:music", "now playing", "what's playing, tap to pause or resume", TileSize.MEDIUM),
    ALARM("w:alarm", "alarm", "your next alarm", TileSize.SMALL),
    TORCH("w:torch", "torch", "tap to switch the flashlight on or off", TileSize.SMALL);

    companion object {
        private const val PREFIX = "w:"
        fun isWidget(key: String): Boolean = key.startsWith(PREFIX)
        fun of(key: String): WidgetKind? = if (isWidget(key)) entries.firstOrNull { it.key == key } else null
    }
}

enum class LiveFace { CLOCK, CALENDAR }

object LiveTiles {
    private val CLOCKS = setOf(
        "com.google.android.deskclock",
        "com.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock",
        "com.coloros.alarmclock",
        "com.android.alarmclock",
        "com.miui.clock",
        "com.motorola.timeweatherwidget"
    )
    private val CALENDARS = setOf(
        "com.google.android.calendar",
        "com.android.calendar",
        "org.lineageos.etar",
        "com.samsung.android.calendar",
        "ws.xsoh.etar",
        "org.fossify.calendar"
    )

    fun faceFor(packageName: String): LiveFace? = when {
        packageName in CLOCKS || packageName.endsWith(".deskclock") -> LiveFace.CLOCK
        packageName in CALENDARS -> LiveFace.CALENDAR
        else -> null
    }
}
