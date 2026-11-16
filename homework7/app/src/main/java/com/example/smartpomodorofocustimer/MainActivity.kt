package com.example.smartpomodorofocustimer

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.smartpomodorofocustimer.databinding.ActivityMainBinding
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private var lastRemainingSeconds = 1500
    private var isTimerRunning = false

    private val timerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == TimerService.ACTION_TIMER_UPDATE) {
                val remainingSeconds = intent.getIntExtra(TimerService.EXTRA_REMAINING_SECONDS, 1500)
                val isRunning = intent.getBooleanExtra(TimerService.EXTRA_IS_RUNNING, false)

                if (isRunning) {
                    lastRemainingSeconds = remainingSeconds
                    isTimerRunning = true
                }

                updateUI(remainingSeconds, isRunning)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Request POST_NOTIFICATIONS permission for Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }

        // Register dynamic custom broadcast receiver with RECEIVER_NOT_EXPORTED for Android 13/14+
        val filter = IntentFilter(TimerService.ACTION_TIMER_UPDATE)
        ContextCompat.registerReceiver(
            this,
            timerReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        binding.btnStart.setOnClickListener {
            val serviceIntent = Intent(this, TimerService::class.java)
            startService(serviceIntent)
            isTimerRunning = true
            binding.tvStatus.text = "Focusing..."
            binding.tvStatus.setTextColor(ContextCompat.getColor(this, R.color.red_primary))
        }

        binding.btnStop.setOnClickListener {
            if (isTimerRunning && lastRemainingSeconds < 1500) {
                val elapsedSeconds = 1500 - lastRemainingSeconds
                val mins = elapsedSeconds / 60
                val secs = elapsedSeconds % 60
                val formattedElapsed = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)

                android.widget.Toast.makeText(
                    this,
                    "Focus Session Stopped! Focused for $formattedElapsed ($mins mins $secs secs)",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }

            val serviceIntent = Intent(this, TimerService::class.java)
            stopService(serviceIntent)
            isTimerRunning = false
            lastRemainingSeconds = 1500
            resetUI()
        }
    }

    private fun updateUI(remainingSeconds: Int, isRunning: Boolean) {
        val minutes = remainingSeconds / 60
        val seconds = remainingSeconds % 60
        val formattedTime = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)

        binding.tvCountdown.text = formattedTime

        if (isRunning) {
            binding.tvStatus.text = "Focusing..."
            binding.tvStatus.setTextColor(ContextCompat.getColor(this, R.color.red_primary))
        } else {
            resetUI()
        }
    }

    private fun resetUI() {
        binding.tvStatus.text = "Ready to Focus"
        binding.tvStatus.setTextColor(ContextCompat.getColor(this, R.color.green_status))
        binding.tvCountdown.text = "00:00"
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(timerReceiver)
        } catch (_: Exception) {
            // Receiver might already be unregistered
        }
    }
}