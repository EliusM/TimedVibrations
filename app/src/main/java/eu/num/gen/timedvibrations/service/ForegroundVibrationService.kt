package eu.num.gen.timedvibrations.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import eu.num.gen.timedvibrations.R
import java.util.Calendar
import kotlin.concurrent.thread

class ForegroundVibrationService : Service() {

    private val CHANNEL_ID = "timed_vibrations_channel"
    private val NOTIF_ID = 9871

    override fun onCreate() {
        super.onCreate()
        createChannel()

        val notif: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Timed Vibrations")
            .setContentText("Running in background")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()

        startForeground(NOTIF_ID, notif)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {

        thread {
            if (intent?.getBooleanExtra("test_now", false) == true) {
                vibrateTest()
            } else {
                performClockBasedPattern()
            }

            stopForeground(true)
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun performClockBasedPattern() {
        val prefs = getSharedPreferences("vibe_prefs", MODE_PRIVATE)

        val longMs = prefs.getInt("long_ms", 350).toLong()
        val longPause = prefs.getInt("long_pause_ms", 200).toLong().coerceAtLeast(50)
        val shortMs = prefs.getInt("short_ms", 120).toLong()
        val shortPause = prefs.getInt("short_pause_ms", 80).toLong().coerceAtLeast(30)

        val cal = Calendar.getInstance()
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)

        val hour12 = hour24 % 12
        val hourCount = if (hour12 == 0) 12 else hour12

        val quarterCount = minute / 15   // 0..3

        val timings = ArrayList<Long>()
        timings.add(0L)

        // Hour pulses
        repeat(hourCount) {
            timings.add(longMs)
            timings.add(longPause)
        }

        // Quarter pulses
        repeat(quarterCount) {
            timings.add(shortMs)
            timings.add(shortPause)
        }

        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val timingArray = timings.toLongArray()
            vibrator.vibrate(
                VibrationEffect.createWaveform(timingArray, -1)
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(timings.map { it.toLong() }.toLongArray(), -1)
        }
    }

    private fun vibrateTest() {
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
                VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(300)
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Timed Vibrations",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            nm.createNotificationChannel(ch)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
