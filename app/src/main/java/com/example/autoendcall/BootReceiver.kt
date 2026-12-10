package com.example.autoendcall

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts the watcher after the phone reboots, if the user had it switched on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && Prefs.enabled(context)) {
            CallTimerService.start(context)
        }
    }
}
