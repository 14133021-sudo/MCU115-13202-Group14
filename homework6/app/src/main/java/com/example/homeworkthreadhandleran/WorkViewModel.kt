package com.example.homeworkthreadhandleran

import android.app.Application
import android.media.MediaPlayer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import java.util.concurrent.atomic.AtomicBoolean

class WorkViewModel(application: Application) : AndroidViewModel(application) {

    enum class WorkState {
        PREPARING,
        RUNNING,
        FINISHED,
        CANCELED
    }

    private val _workState = MutableLiveData<WorkState>(WorkState.PREPARING)
    val workState: LiveData<WorkState> get() = _workState

    private val _progress = MutableLiveData<Int>(0)
    val progress: LiveData<Int> get() = _progress

    private var workerThread: Thread? = null
    private val isCancelled = AtomicBoolean(false)
    private var mediaPlayer: MediaPlayer? = null

    fun startWork() {
        if (workerThread?.isAlive == true) return

        isCancelled.set(false)
        _workState.value = WorkState.PREPARING
        _progress.value = 0

        // 播放背景音樂
        playMusic()

        workerThread = Thread {
            try {
                // 準備中模擬延遲
                Thread.sleep(800)
                if (isCancelled.get()) return@Thread

                _workState.postValue(WorkState.RUNNING)

                for (i in 1..100) {
                    if (isCancelled.get()) {
                        _workState.postValue(WorkState.CANCELED)
                        stopMusic()
                        return@Thread
                    }
                    Thread.sleep(50) // 每 50ms 更新一次進度，總計約 5 秒
                    _progress.postValue(i)
                }

                if (!isCancelled.get()) {
                    _workState.postValue(WorkState.FINISHED)
                    stopMusic()
                }
            } catch (_: InterruptedException) {
                _workState.postValue(WorkState.CANCELED)
                stopMusic()
            }
        }
        workerThread?.start()
    }

    fun cancelWork() {
        isCancelled.set(true)
        workerThread?.interrupt()
        _workState.value = WorkState.CANCELED
        stopMusic()
    }

    private fun playMusic() {
        try {
            stopMusic()
            val context = getApplication<Application>()
            // 使用 R.raw.background_music 播放 res/raw/background_music.mp3
            mediaPlayer = MediaPlayer.create(context, R.raw.background_music)?.apply {
                isLooping = true
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopMusic() {
        val player = mediaPlayer
        mediaPlayer = null
        player?.let {
            try {
                if (it.isPlaying) {
                    it.stop()
                }
                it.release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelWork()
        stopMusic()
    }
}
