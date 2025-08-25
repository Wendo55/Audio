package com.example.rhaudio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*

class AlarmService : Service() {

    companion object {
        val AlarmPlayers = mutableMapOf<Int, MediaPlayer>()

        fun stopAlarm(alarmId: Int) {
            AlarmPlayers[alarmId]?.stop()
            AlarmPlayers[alarmId]?.release()
            AlarmPlayers.remove(alarmId)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val audioUriString = intent?.getStringExtra("audioPath") ?: return START_NOT_STICKY
        val alarmId = intent.getIntExtra("alarmId", -1)
        if (alarmId == -1) return START_NOT_STICKY

        createNotification()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val uri: Uri = Uri.parse(audioUriString)
                val fd = contentResolver.openFileDescriptor(uri, "r")?.fileDescriptor
                if (fd != null) {
                    val player = MediaPlayer().apply {
                        setDataSource(fd)
                        setOnPreparedListener { start() }
                        setOnCompletionListener { stopSelf() }
                        prepareAsync()
                    }
                    AlarmPlayers[alarmId] = player
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        return START_NOT_STICKY
    }

    private fun createNotification() {
        val channelId = "audio_channel"
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Audio Notifications", NotificationManager.IMPORTANCE_LOW)
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("🔊 Reproduciendo audio")
            .setContentText("Tu alarma está sonando")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()

        startForeground(1, notification)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
