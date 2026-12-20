package com.iamhk10.kec.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.iamhk10.kec.MainActivity
import com.iamhk10.kec.R
import com.iamhk10.kec.core.Core
import com.iamhk10.kec.core.Db
import com.iamhk10.kec.data.Store
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Local reminders (no server). Uses inexact alarms, so no special "exact alarm" permission is needed;
 * a reminder can arrive a few minutes late when the phone is dozing.
 */
object Reminders {
    const val CHANNEL = "kec_reminders"
    const val ACTION_DAILY = "com.iamhk10.kec.REMIND_DAILY"
    const val ACTION_CLASS = "com.iamhk10.kec.REMIND_CLASS"
    private const val REQ_DAILY = 7001
    private const val REQ_CLASS = 7002

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Attendance reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Daily attendance and class-start reminders"
                },
            )
        }
    }

    private fun pending(ctx: Context, action: String, req: Int, title: String? = null, text: String? = null): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(action).apply {
            if (title != null) putExtra("title", title)
            if (text != null) putExtra("text", text)
        }
        return PendingIntent.getBroadcast(ctx, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun millis(t: LocalDateTime): Long = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Re-reads the saved data and (re)arms the next daily and next class alarm. */
    fun reschedule(ctx: Context) {
        val app = ctx.applicationContext
        val am = app.getSystemService(AlarmManager::class.java) ?: return
        val db = Store(app).load()
        val s = db.settings
        val now = LocalDateTime.now()

        am.cancel(pending(app, ACTION_DAILY, REQ_DAILY))
        am.cancel(pending(app, ACTION_CLASS, REQ_CLASS))

        if (s.remindDaily) {
            var t = LocalDate.now().atStartOfDay().plusMinutes(s.remindDailyAt.toLong())
            if (!t.isAfter(now)) t = t.plusDays(1)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(t), pending(app, ACTION_DAILY, REQ_DAILY))
        }
        if (s.remindClass) {
            nextClass(db, now)?.let { (at, title, text) ->
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(at), pending(app, ACTION_CLASS, REQ_CLASS, title, text))
            }
        }
    }

    private fun nextClass(db: Db, now: LocalDateTime): Triple<LocalDateTime, String, String>? {
        val before = db.settings.remindClassBefore.toLong()
        val h24 = db.settings.h24
        for (i in 0..8) {
            val date = now.toLocalDate().plusDays(i.toLong())
            val rec = db.records[date]
            if (rec != null && rec.holiday.isNotEmpty()) continue
            if (!Core.isWorking(db, date)) continue
            for (e in db.timetable[Core.dow(date)].orEmpty().sortedBy { it.start }) {
                if (rec?.slots?.get(e.id)?.st != null) continue
                val at = date.atStartOfDay().plusMinutes(e.start - before)
                if (!at.isAfter(now)) continue
                val name = db.subject(e.sid)?.name ?: "Class"
                val text = "${Core.fmtTime(e.start, h24)}" + (if (e.room.isNotEmpty()) " · Room ${e.room}" else "") + " · $before min mein"
                return Triple(at, name, text)
            }
        }
        return null
    }

    fun notify(ctx: Context, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ensureChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        ctx.getSystemService(NotificationManager::class.java)?.notify(id, n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Reminders.ACTION_DAILY -> {
                val db = Store(context).load()
                val today = LocalDate.now()
                val plan = Core.dayPlan(db, today)
                val pending = if (plan.holiday.isEmpty()) plan.items.count { it.st == null } else 0
                if (pending > 0) {
                    Reminders.notify(context, 1, "Aaj ki attendance mark karo", "$pending ${if (pending == 1) "class" else "classes"} abhi unmarked ${if (pending == 1) "hai" else "hain"}.")
                }
            }
            Reminders.ACTION_CLASS -> {
                val title = intent.getStringExtra("title") ?: "Class shuru hone wali hai"
                val text = intent.getStringExtra("text") ?: ""
                Reminders.notify(context, 2, title, text)
            }
        }
        Reminders.reschedule(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.reschedule(context)
    }
}
