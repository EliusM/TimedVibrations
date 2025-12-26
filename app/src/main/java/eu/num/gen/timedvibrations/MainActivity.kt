package eu.num.gen.timedvibrations

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import eu.num.gen.timedvibrations.receiver.AlarmReceiver
import eu.num.gen.timedvibrations.service.ForegroundVibrationService
import eu.num.gen.timedvibrations.util.AlarmScheduler

class MainActivity : AppCompatActivity() {

    private lateinit var btnToggle: Button
    private lateinit var btnTest: Button
    private lateinit var spinnerInterval: Spinner
    private lateinit var btnSleepStart: Button
    private lateinit var btnSleepEnd: Button
    private lateinit var tvStatus: TextView
    private lateinit var seekLong: SeekBar
    private lateinit var seekShort: SeekBar

    private val prefs by lazy {
        getSharedPreferences("vibe_prefs", Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        btnToggle = findViewById(R.id.btnToggle)
        btnTest = findViewById(R.id.btnTest)
        spinnerInterval = findViewById(R.id.spinnerInterval)
        btnSleepStart = findViewById(R.id.btnSleepStart)
        btnSleepEnd = findViewById(R.id.btnSleepEnd)
        tvStatus = findViewById(R.id.tvStatus)
        seekLong = findViewById(R.id.seekLongDuration)
        seekShort = findViewById(R.id.seekShortDuration)

        val intervals = listOf("60", "30", "15", "10", "5", "1")
        spinnerInterval.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            intervals
        ).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

        spinnerInterval.setSelection(
            intervals.indexOf(prefs.getInt("interval", 60).toString()).coerceAtLeast(0)
        )
        seekLong.progress = prefs.getInt("long_ms", 350)
        seekShort.progress = prefs.getInt("short_ms", 120)

        updateStatus()

        btnTest.setOnClickListener {
            val intent = Intent(this, ForegroundVibrationService::class.java)
            intent.putExtra("test_now", true)

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }


        btnToggle.setOnClickListener {
            if (prefs.getBoolean("enabled", false)) {
                stopAlarms()
            } else {
                startAlarms()
            }
        }

        btnSleepStart.setOnClickListener { showTimePicker("sleep_start") }
        btnSleepEnd.setOnClickListener { showTimePicker("sleep_end") }

        spinnerInterval.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: android.view.View?,
                    position: Int,
                    id: Long
                ) {
                    val min = intervals[position].toInt()
                    prefs.edit().putInt("interval", min).apply()
                    if (prefs.getBoolean("enabled", false)) {
                        AlarmScheduler.startWithInterval(this@MainActivity, min)
                    }
                    updateStatus()
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }

        seekLong.setOnSeekBarChangeListener(simpleSaver("long_ms", 50))
        seekShort.setOnSeekBarChangeListener(simpleSaver("short_ms", 20))

        // Exact alarm permission check (Android 12+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(AlarmManager::class.java)
            if (am != null && !am.canScheduleExactAlarms()) {
                AlertDialog.Builder(this)
                    .setTitle("Allow exact alarms")
                    .setMessage("This app needs exact alarms to vibrate reliably.")
                    .setPositiveButton("Open settings") { _, _ ->
                        startActivity(
                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        )
                    }
                    .setNegativeButton("Later", null)
                    .show()
            }
        }
    }

    private fun startAlarms() {
        prefs.edit().putBoolean("enabled", true).apply()
        AlarmScheduler.startWithInterval(this, prefs.getInt("interval", 60))
        requestIgnoreBatteryOptimizations()
        updateStatus()
    }

    private fun stopAlarms() {
        prefs.edit().putBoolean("enabled", false).apply()
        AlarmScheduler.stop(this)
        updateStatus()
    }

    private fun requestIgnoreBatteryOptimizations() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
            )
        }
    }

    private fun showTimePicker(key: String) {
        val tp = TimePicker(this).apply { setIs24HourView(true) }
        AlertDialog.Builder(this)
            .setTitle("Pick time")
            .setView(tp)
            .setPositiveButton("OK") { _, _ ->
                prefs.edit()
                    .putInt("${key}_hour", tp.hour)
                    .putInt("${key}_min", tp.minute)
                    .apply()
                updateStatus()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateStatus() {
        val enabled = prefs.getBoolean("enabled", false)
        btnToggle.text =
            if (enabled) getString(R.string.stop_alarms)
            else getString(R.string.start_alarms)

        val interval = prefs.getInt("interval", 60)
        tvStatus.text =
            "Status: ${if (enabled) "Running" else "Stopped"} | Interval: ${interval}m"
    }

    private fun simpleSaver(key: String, min: Int) =
        object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, v: Int, f: Boolean) {
                prefs.edit().putInt(key, v.coerceAtLeast(min)).apply()
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        }
}
