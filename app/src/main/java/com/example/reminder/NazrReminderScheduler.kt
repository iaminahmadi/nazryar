package com.example.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.Nazr
import com.example.data.NazrStatus
import com.example.data.ReminderFrequency
import com.example.util.formatPersianNumber
import org.json.JSONObject
import java.util.Calendar

object NazrReminderScheduler {

    const val CHANNEL_ID = "nazryar_reminders"
    const val EXTRA_NAZR_ID = "extra_nazr_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_INTENTION = "extra_intention"
    const val EXTRA_REMAINING = "extra_remaining"
    const val EXTRA_UNIT = "extra_unit"
    const val EXTRA_FREQ = "extra_freq"
    const val EXTRA_HOUR = "extra_hour"
    const val EXTRA_MINUTE = "extra_minute"

    private const val PREFS_NAME = "nazryar_reminder_registry"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                enableVibration(true)
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun syncReminders(context: Context, nazrs: List<Nazr>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val activeIds = mutableSetOf<String>()
        nazrs.forEach { nazr ->
            if (nazr.id.isNotBlank() &&
                nazr.reminderEnabled &&
                nazr.frequencyEnum != ReminderFrequency.NONE &&
                nazr.statusEnum != NazrStatus.FULFILLED
            ) {
                activeIds.add(nazr.id)
                scheduleNazr(context, nazr)
            } else if (nazr.id.isNotBlank()) {
                cancelReminder(context, nazr.id)
            }
        }
        // Cancel stale alarms removed from Firestore
        val existingKeys = prefs.all.keys.toList()
        existingKeys.forEach { key ->
            if (key !in activeIds) {
                cancelReminder(context, key)
            }
        }
    }

    fun scheduleNazr(context: Context, nazr: Nazr) {
        if (nazr.id.isBlank() || !nazr.reminderEnabled || nazr.statusEnum == NazrStatus.FULFILLED) {
            cancelReminder(context, nazr.id)
            return
        }
        val freq = nazr.frequencyEnum
        if (freq == ReminderFrequency.NONE) {
            cancelReminder(context, nazr.id)
            return
        }
        scheduleRaw(
            context = context,
            nazrId = nazr.id,
            title = nazr.title,
            intention = nazr.intention,
            remaining = nazr.remainingCount,
            unit = nazr.unitLabel,
            frequency = freq,
            hour = nazr.reminderHour.toInt(),
            minute = nazr.reminderMinute.toInt(),
        )
    }

    fun scheduleRaw(
        context: Context,
        nazrId: String,
        title: String,
        intention: String,
        remaining: Long,
        unit: String,
        frequency: ReminderFrequency,
        hour: Int,
        minute: Int,
    ) {
        if (nazrId.isBlank() || frequency == ReminderFrequency.NONE) return
        ensureNotificationChannel(context)

        val triggerAt = computeNextTriggerMillis(frequency, hour, minute)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, NazrReminderReceiver::class.java).apply {
            putExtra(EXTRA_NAZR_ID, nazrId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_INTENTION, intention)
            putExtra(EXTRA_REMAINING, remaining)
            putExtra(EXTRA_UNIT, unit)
            putExtra(EXTRA_FREQ, frequency.name)
            putExtra(EXTRA_HOUR, hour)
            putExtra(EXTRA_MINUTE, minute)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeFor(nazrId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        // Play-Policy compliant inexact Doze-aware alarm (no restricted exact alarm permission needed)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)

        // Save minimal schedule metadata strictly for BOOT_COMPLETED rescheduling
        val meta = JSONObject().apply {
            put("title", title)
            put("intention", intention)
            put("remaining", remaining)
            put("unit", unit)
            put("freq", frequency.name)
            put("hour", hour)
            put("minute", minute)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(nazrId, meta.toString())
            .apply()
    }

    fun cancelReminder(context: Context, nazrId: String) {
        if (nazrId.isBlank()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val intent = Intent(context, NazrReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeFor(nazrId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarmManager?.cancel(pendingIntent)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(nazrId)
            .apply()
    }

    fun cancelAllReminders(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.all.keys.toList().forEach { cancelReminder(context, it) }
    }

    fun rescheduleAllFromRegistry(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.all.forEach { (nazrId, value) ->
            val raw = value as? String ?: return@forEach
            runCatching {
                val obj = JSONObject(raw)
                scheduleRaw(
                    context = context,
                    nazrId = nazrId,
                    title = obj.optString("title"),
                    intention = obj.optString("intention"),
                    remaining = obj.optLong("remaining", 1L),
                    unit = obj.optString("unit", "بار"),
                    frequency = ReminderFrequency.fromRaw(obj.optString("freq")),
                    hour = obj.optInt("hour", 9),
                    minute = obj.optInt("minute", 0),
                )
            }
        }
    }

    fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
    ) {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun showTestNotification(context: Context) {
        showNotification(
            context = context,
            notificationId = 99001,
            title = "یادآور نذریار فعال است",
            body = "اعلان‌های یادآوری نذرها با موفقیت روی دستگاه شما تنظیم شده‌اند تا هیچ نذری از یادتان نرود.",
        )
    }

    fun buildReminderBody(intention: String, remaining: Long, unit: String): String {
        val parts = mutableListOf<String>()
        if (intention.isNotBlank()) parts.add("نیت: $intention")
        if (remaining > 0L) parts.add("باقی‌مانده: ${formatPersianNumber(remaining)} $unit")
        if (parts.isEmpty()) parts.add("فرصتی آرام برای یادآوری و ادای این نذر")
        return parts.joinToString(" • ")
    }

    private fun computeNextTriggerMillis(
        frequency: ReminderFrequency,
        hour: Int,
        minute: Int,
    ): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis + 60_000L) {
            when (frequency) {
                ReminderFrequency.DAILY -> target.add(Calendar.DAY_OF_YEAR, 1)
                ReminderFrequency.WEEKLY -> target.add(Calendar.DAY_OF_YEAR, 7)
                ReminderFrequency.MONTHLY -> target.add(Calendar.MONTH, 1)
                ReminderFrequency.NONE -> target.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return target.timeInMillis
    }

    fun requestCodeFor(nazrId: String): Int = nazrId.hashCode() and 0x7FFFFFFF
}
