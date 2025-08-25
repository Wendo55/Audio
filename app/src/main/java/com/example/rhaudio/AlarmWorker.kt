package com.example.rhaudio

import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.delay

class AudioWorker(
    context: android.content.Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private var mediaPlayer: MediaPlayer? = null

    override suspend fun doWork(): Result {
        val audioUri = inputData.getString("audioUri") ?: return Result.failure()
        val alarmId = inputData.getInt("alarmId", -1)

        try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(applicationContext, Uri.parse(audioUri))
                prepare()
                start()
            }

            while (!isStopped && mediaPlayer?.isPlaying == true) {
                delay(500)
            }

        } catch (e: Exception) {
            e.printStackTrace()
            stopMedia()
            return Result.failure()
        }

        stopMedia()

        if (alarmId != -1) {
            val intent = Intent(applicationContext, AlarmReschedulerReceiver::class.java)
            intent.putExtra("alarmId", alarmId)
            applicationContext.sendBroadcast(intent)
        }

        return Result.success()
    }

    private fun stopMedia() {
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
    }
}
