package com.focusgate.service.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Re-creates the periodic background work after a reboot or an application update. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        WorkScheduler.scheduleUsageSync(context)
    }
}
