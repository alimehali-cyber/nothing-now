package app.yal.fit.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.room.Room
import app.yal.fit.MainActivity
import app.yal.fit.data.AppData
import app.yal.fit.data.Lang
import app.yal.fit.data.YalDatabase
import app.yal.fit.data.YalRepository
import app.yal.fit.domain.Schedule
import app.yal.fit.i18n.EnStrings
import app.yal.fit.i18n.FaStrings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

private const val CHANNEL_ID = "training_reminders"
private const val REQUEST_BASE = 4100
private const val EXTRA_TITLE = "title"
private const val EXTRA_BODY = "body"
private const val EXTRA_ID = "notification_id"

/**
 * Training-time reminders (Phase 6). Alarms are inexact
 * (`setAndAllowWhileIdle`): no exact-alarm permission is requested, so the
 * system may delay a reminder slightly under battery saver — the copy says
 * so honestly. Scheduling is rebuilt from the current snapshot whenever
 * the app opens, the schedule/profile changes, or the phone reboots; every
 * failure is swallowed, because a missed reminder must never break training.
 */
object ReminderScheduler {

    fun ensureChannel(context: Context, name: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    fun scheduleAll(context: Context, data: AppData) {
        runCatching {
            val alarm = context.getSystemService(AlarmManager::class.java) ?: return
            cancelAll(context, alarm)
            if (!data.remindersEnabled) return
            data.profile ?: return
            val program = data.program ?: return
            val strings = if (data.lang == Lang.FA) FaStrings() else EnStrings()
            ensureChannel(context, strings.remindersChannelName)
            val now = LocalDateTime.now()
            val zone = ZoneId.systemDefault()
            // The next eight days cover every weekday once, today's upcoming
            // session included. Request codes are per occurrence, so today's
            // alarm can never be overwritten by next week's same-weekday one.
            for (offset in 0..7) {
                val date = now.toLocalDate().plusDays(offset.toLong())
                val day = Schedule.sessionFor(program, date) ?: continue
                // Already trained or deliberately skipped that day: no nudge.
                val dateIso = Schedule.iso(date)
                if (data.workouts.any { it.dateIso == dateIso } ||
                    data.skippedSessions.any { it.dateIso == dateIso }
                ) continue
                val minutes = Schedule.timeMinutesForDay(program, day.index)
                val trigger = LocalDateTime.of(date, LocalTime.of(minutes / 60, minutes % 60))
                if (!trigger.isAfter(now)) continue
                val code = REQUEST_BASE + offset
                val intent = Intent(context, ReminderReceiver::class.java).apply {
                    putExtra(EXTRA_TITLE, strings.reminderTitle(strings.focusName(day.focus)))
                    putExtra(EXTRA_BODY, strings.reminderBody)
                    putExtra(EXTRA_ID, code)
                }
                val pending = PendingIntent.getBroadcast(
                    context, code, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                alarm.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    trigger.atZone(zone).toInstant().toEpochMilli(),
                    pending,
                )
            }
        }
    }

    private fun cancelAll(context: Context, alarm: AlarmManager) {
        for (offset in 0..7) {
            val intent = Intent(context, ReminderReceiver::class.java)
            val pending = PendingIntent.getBroadcast(
                context, REQUEST_BASE + offset, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarm.cancel(pending)
            pending.cancel()
        }
    }
}

/** Shows the reminder; the text was localized when the alarm was scheduled. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val body = intent.getStringExtra(EXTRA_BODY) ?: return
        runCatching {
            ReminderScheduler.ensureChannel(context, "Training reminders")
            val open = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val pending = PendingIntent.getActivity(
                context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context)
                .notify(intent.getIntExtra(EXTRA_ID, REQUEST_BASE), notification)
        }
    }
}

/** Alarms do not survive a reboot (or an app update); rebuild from the snapshot. */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        runCatching {
            val app = context.applicationContext
            val db = Room.databaseBuilder(app, YalDatabase::class.java, YalDatabase.DATABASE_NAME).build()
            try {
                val data = runBlocking { YalRepository(db).observeSnapshot().first() }
                ReminderScheduler.scheduleAll(app, data)
            } finally {
                db.close()
            }
        }
    }
}
