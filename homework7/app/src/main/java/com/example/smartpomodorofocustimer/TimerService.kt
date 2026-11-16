package com.example.smartpomodorofocustimer

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaPlayer
import android.os.IBinder
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat

class TimerService : Service() {

    companion object {
        const val ACTION_TIMER_UPDATE = "com.example.pomodoro.TIMER_UPDATE"
        const val EXTRA_REMAINING_SECONDS = "remaining_seconds"
        const val EXTRA_IS_RUNNING = "is_running"
        private const val TIMER_DURATION_SECONDS = 1500 // 25 minutes
    }

    private var timerThread: Thread? = null
    @Volatile
    private var isRunning = false
    @Volatile
    private var remainingSeconds = TIMER_DURATION_SECONDS

    private var mediaPlayer: MediaPlayer? = null

    // Dynamic system broadcast receiver for SCREEN_ON and HEADSET_PLUG
    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> {
                    if (isRunning) {
                        val remainingMins = (remainingSeconds + 59) / 60
                        Toast.makeText(
                            applicationContext,
                            "Focus Reminder: $remainingMins mins remaining!",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                Intent.ACTION_HEADSET_PLUG -> {
                    val state = intent.getIntExtra("state", -1)
                    if (state == 1) {
                        // Headset plugged in
                        try {
                            mediaPlayer?.start()
                        } catch (e: Exception) {
                            Log.e("TimerService", "Error starting MediaPlayer", e)
                        }
                        Toast.makeText(
                            applicationContext,
                            "Headset Plugged: Playing Focus Audio",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else if (state == 0) {
                        // Headset unplugged
                        try {
                            if (mediaPlayer?.isPlaying == true) {
                                mediaPlayer?.pause()
                            }
                        } catch (e: Exception) {
                            Log.e("TimerService", "Error pausing MediaPlayer", e)
                        }
                        Toast.makeText(
                            applicationContext,
                            "Headset Unplugged: Pausing Focus Audio",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Register dynamic system receiver for SCREEN_ON and HEADSET_PLUG
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_HEADSET_PLUG)
        }
        ContextCompat.registerReceiver(this, systemReceiver, filter, ContextCompat.RECEIVER_EXPORTED)

        // Initialize MediaPlayer if sound resource is available
        try {
            // Placeholder for media player initialization if needed
        } catch (e: Exception) {
            mediaPlayer = null
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        stopTimer()

        remainingSeconds = TIMER_DURATION_SECONDS
        isRunning = true

        // Start background countdown thread
        timerThread = Thread {
            try {
                while (isRunning && remainingSeconds >= 0) {
                    sendUpdateBroadcast(remainingSeconds, true)

                    if (remainingSeconds == 0) {
                        isRunning = false

                        // Start FinishActivity from background with Intent.FLAG_ACTIVITY_NEW_TASK
                        val finishIntent = Intent(this, FinishActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                        startActivity(finishIntent)

                        // Stop Service
                        stopSelf()
                        break
                    }

                    Thread.sleep(1000)
                    remainingSeconds--
                }
            } catch (_: InterruptedException) {
                Log.d("TimerService", "Timer thread interrupted")
            }
        }.also { it.start() }

        return START_NOT_STICKY
    }

    private fun sendUpdateBroadcast(seconds: Int, running: Boolean) {
        val updateIntent = Intent(ACTION_TIMER_UPDATE).apply {
            putExtra(EXTRA_REMAINING_SECONDS, seconds)
            putExtra(EXTRA_IS_RUNNING, running)
            setPackage(packageName)
        }
        sendBroadcast(updateIntent)
    }

    private fun stopTimer() {
        isRunning = false
        timerThread?.interrupt()
        timerThread = null
    }

    override fun onDestroy() {
        stopTimer()
        sendUpdateBroadcast(0, false)

        try {
            unregisterReceiver(systemReceiver)
        } catch (e: Exception) {
            Log.e("TimerService", "Error unregistering system receiver", e)
        }

        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (e: Exception) {
            Log.e("TimerService", "Error releasing MediaPlayer", e)
        }

        mediaPlayer = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}