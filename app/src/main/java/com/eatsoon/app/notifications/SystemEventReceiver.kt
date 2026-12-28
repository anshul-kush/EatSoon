package com.eatsoon.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.eatsoon.app.data.preferences.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val settings = SettingsDataStore(context.applicationContext).getCurrent()
                    ScheduleManager.rescheduleAll(context.applicationContext, settings)
                } catch (_: Throwable) {
                    // Ignore transient WorkManager init errors during early boot
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
