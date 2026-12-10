package com.krnl.launcher.data.repository

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.text.format.DateFormat
import com.krnl.launcher.KrnlApplication
import com.krnl.launcher.MainActivity
import com.krnl.launcher.R
import com.krnl.launcher.domain.Reminder
import com.krnl.launcher.domain.ReminderLogic
import com.krnl.launcher.util.StateHolder
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderRepository(private val context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("krnl_reminders", Context.MODE_PRIVATE)
    val reminders = StateHolder(ReminderLogic.decode(prefs.getString(K_LIST, null)))

    private val alarms by lazy { context.getSystemService(AlarmManager::class.java) }
    private val notifications by lazy { context.getSystemService(NotificationManager::class.java) }

    @Synchronized
    fun add(text: String, atMs: Long): Reminder {
        val r = Reminder("r_${System.currentTimeMillis().toString(36)}", text.trim(), atMs)
        write(ReminderLogic.add(reminders.value, r))
        schedule(r)
        return r
    }

    @Synchronized
    fun remove(id: String) {
        cancel(id)
        write(ReminderLogic.remove(reminders.value, id))
    }

    @Synchronized
    fun snooze(id: String, byMs: Long) {
        val r = reminders.value.firstOrNull { it.id == id } ?: return
        val base = maxOf(System.currentTimeMillis(), r.atMs)
        val next = r.copy(atMs = base + byMs)
        cancel(id)
        write(ReminderLogic.add(reminders.value, next))
        schedule(next)
    }

    fun rescheduleAll() {
        val now = System.currentTimeMillis()
        for (r in reminders.value) if (r.atMs > now) schedule(r)
    }

    fun fire(id: String) {
        val r = reminders.value.firstOrNull { it.id == id } ?: return
        val nm = notifications ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Reminders you set on Start"
                    enableVibration(true)
                }
            )
        }
        val open = PendingIntent.getActivity(
            context, id.hashCode(),
            Intent(context, MainActivity::class.java).setAction(ACTION_OPEN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val h24 = DateFormat.is24HourFormat(context)
        val label = ReminderLogic.whenLabel(r.atMs, LocalDateTime.now(), ZoneId.systemDefault(), h24)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(context, CHANNEL) else Notification.Builder(context)
        val n = builder
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(r.text)
            .setContentText("reminder · $label")
            .setColor(0xFF3E65FF.toInt())
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(null, "Done", actionIntent(ACTION_DONE, id)).build())
            .addAction(Notification.Action.Builder(null, "In 10 minutes", actionIntent(ACTION_SNOOZE, id)).build())
            .build()
        runCatching { nm.notify(id.hashCode(), n) }
    }

    private fun actionIntent(action: String, id: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, (action + id).hashCode(),
            Intent(context, ReminderReceiver::class.java).setAction(action).putExtra(EXTRA_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun schedule(r: Reminder) {
        val am = alarms ?: return
        val pi = actionIntent(ACTION_FIRE, r.id)
        runCatching {
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.atMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.atMs, pi)
            }
        }
    }

    private fun cancel(id: String) {
        runCatching { alarms?.cancel(actionIntent(ACTION_FIRE, id)) }
        runCatching { notifications?.cancel(id.hashCode()) }
    }

    private fun write(list: List<Reminder>) {
        reminders.value = list
        prefs.edit().putString(K_LIST, ReminderLogic.encode(list)).apply()
    }

    companion object {
        const val ACTION_OPEN = "com.krnl.launcher.OPEN_REMINDERS"
        const val ACTION_FIRE = "com.krnl.launcher.REMINDER_FIRE"
        const val ACTION_DONE = "com.krnl.launcher.REMINDER_DONE"
        const val ACTION_SNOOZE = "com.krnl.launcher.REMINDER_SNOOZE"
        const val EXTRA_ID = "id"
        private const val CHANNEL = "reminders"
        private const val K_LIST = "reminders_v1"
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = (context.applicationContext as KrnlApplication).reminderRepository
        val id = intent.getStringExtra(ReminderRepository.EXTRA_ID)
        when (intent.action) {
            ReminderRepository.ACTION_FIRE -> id?.let { repo.fire(it) }
            ReminderRepository.ACTION_DONE -> id?.let { repo.remove(it) }
            ReminderRepository.ACTION_SNOOZE -> id?.let { repo.snooze(it, 10 * 60_000L) }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> repo.rescheduleAll()
        }
    }
}
