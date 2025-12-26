package eu.num.gen.timedvibrations.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import eu.num.gen.timedvibrations.service.ForegroundVibrationService
import eu.num.gen.timedvibrations.util.AlarmScheduler
import java.util.Calendar

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("vibe_prefs", Context.MODE_PRIVATE)

        // quick user-visible confirmation so you can debug on device
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, "Alarm received", Toast.LENGTH_SHORT).show()
        }
        Log.i("AlarmReceiver", "onReceive: ${Calendar.getInstance().time}")

        // If test_now -> always vibrate now (ignores enabled flag)
        if (intent?.getBooleanExtra("test_now", false) == true) {
            startForegroundVibration(context)
            return
        }

        // Respect enabled flag
        if (!prefs.getBoolean("enabled", false)) return

        // Sleep window check
        val startH = prefs.getInt("sleep_start_hour", -1)
        if (startH >= 0) {
            val now = Calendar.getInstance()
            val start = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, prefs.getInt("sleep_start_hour", 0))
                set(Calendar.MINUTE, prefs.getInt("sleep_start_min", 0))
                set(Calendar.SECOND, 0)
            }
            val end = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, prefs.getInt("sleep_end_hour", 0))
                set(Calendar.MINUTE, prefs.getInt("sleep_end_min", 0))
                set(Calendar.SECOND, 0)
            }
            val inSleep = if (start.timeInMillis <= end.timeInMillis) {
                now.timeInMillis in start.timeInMillis..end.timeInMillis
            } else {
                // spans midnight
                now.timeInMillis >= start.timeInMillis || now.timeInMillis <= end.timeInMillis
            }
            if (inSleep) {
                // reschedule and exit
                val interval = prefs.getInt("interval", 60)
                AlarmScheduler.startWithInterval(context, interval)
                return
            }
        }

        // Normal path: start foreground vibration service
        startForegroundVibration(context)

        // schedule next alarm
        val interval = prefs.getInt("interval", 60)
        AlarmScheduler.startWithInterval(context, interval)
    }

    private fun startForegroundVibration(context: Context) {
        val svcIntent = Intent(context, ForegroundVibrationService::class.java)
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(svcIntent)
            } else {
                context.startService(svcIntent)
            }
        } catch (e: Exception) {
            // fallback: try regular start
            context.startService(svcIntent)
        }
    }
}
