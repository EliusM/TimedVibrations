package eu.num.gen.timedvibrations.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import eu.num.gen.timedvibrations.util.AlarmScheduler

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = context.getSharedPreferences("vibe_prefs", Context.MODE_PRIVATE)
            val enabled = prefs.getBoolean("enabled", false)
            if (enabled) {
                val interval = prefs.getInt("interval", 60)
                // schedule next alarm using saved interval
                AlarmScheduler.startWithInterval(context, interval)
            }
        }
    }
}
