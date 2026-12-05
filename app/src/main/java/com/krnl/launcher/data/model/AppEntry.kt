package com.krnl.launcher.data.model

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.runtime.Immutable

@Immutable
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val userHandle: UserHandle,
    val isWorkProfile: Boolean = false
) {
    val key: String = if (isWorkProfile) "$packageName/$activityName@${userHandle.hashCode()}" else "$packageName/$activityName"
    val componentName: ComponentName
        get() = ComponentName(packageName, activityName)

    fun displayLabel(aliases: Map<String, String>): String {
        return aliases[key]?.takeIf { it.isNotBlank() } ?: label
    }
}
