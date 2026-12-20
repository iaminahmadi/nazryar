package com.example.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.ReminderFrequency

class NazrReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val nazrId = intent.getStringExtra(NazrReminderScheduler.EXTRA_NAZR_ID) ?: return
        val title = intent.getStringExtra(NazrReminderScheduler.EXTRA_TITLE).orEmpty()
        val intention = intent.getStringExtra(NazrReminderScheduler.EXTRA_INTENTION).orEmpty()
        val remaining = intent.getLongExtra(NazrReminderScheduler.EXTRA_REMAINING, 0L)
        val unit = intent.getStringExtra(NazrReminderScheduler.EXTRA_UNIT).orEmpty().ifEmpty { "بار" }
        val freq = ReminderFrequency.fromRaw(intent.getStringExtra(NazrReminderScheduler.EXTRA_FREQ).orEmpty())
        val hour = intent.getIntExtra(NazrReminderScheduler.EXTRA_HOUR, 9)
        val minute = intent.getIntExtra(NazrReminderScheduler.EXTRA_MINUTE, 0)

        val notifTitle = if (title.isNotBlank()) "یادآوری نذر: $title" else "یادآوری نذر"
        val body = NazrReminderScheduler.buildReminderBody(intention, remaining, unit)

        NazrReminderScheduler.showNotification(
            context = context,
            notificationId = NazrReminderScheduler.requestCodeFor(nazrId),
            title = notifTitle,
            body = body,
        )

        if (freq != ReminderFrequency.NONE) {
            NazrReminderScheduler.scheduleRaw(
                context = context,
                nazrId = nazrId,
                title = title,
                intention = intention,
                remaining = remaining,
                unit = unit,
                frequency = freq,
                hour = hour,
                minute = minute,
            )
        }
    }
}
