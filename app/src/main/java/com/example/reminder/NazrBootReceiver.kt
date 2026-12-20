package com.example.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class NazrBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            NazrReminderScheduler.rescheduleAllFromRegistry(context)
        }
    }
}
