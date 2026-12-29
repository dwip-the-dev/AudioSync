package com.dwip.audio.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.dwip.audio.audio.AudioPlayer
import com.dwip.audio.model.DiscoveredPc
import com.dwip.audio.model.Quality
import com.dwip.audio.network.AudioClient
import com.dwip.audio.model.Quality
import com.dwip.audio.network.AudioClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val client = AudioClient()
    private val player = AudioPlayer()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopStreaming()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val ip = intent.getStringExtra(EXTRA_IP) ?: return START_NOT_STICKY
                val port = intent.getIntExtra(EXTRA_PORT, 45455)
                val qName = intent.getStringExtra(EXTRA_QUALITY) ?: "High"
                val quality = Quality.fromWire(qName)
                val pc = DiscoveredPc("PC", ip, port)
                startForeground(NOTIF_ID, buildNotification("Connecting..."))
                startStreaming(pc, quality)
            }
        }
        return START_STICKY
    }

    private fun startStreaming(pc: DiscoveredPc, quality: Quality) {
        job?.cancel()
        PlaybackStateHolder.update { it.copy(status = "Connecting...", isStreaming = true) }
        job = scope.launch {
            client.stream(
                ip = pc.ip,
                port = pc.port,
                quality = quality,
                player = player,
                onStatus = { msg ->
                    PlaybackStateHolder.update { it.copy(status = msg) }
                    updateNotification(msg)
                },
                onFormat = { fmt ->
                    PlaybackStateHolder.update { it.copy(format = fmt) }
                }
            )
            PlaybackStateHolder.update { it.copy(isStreaming = false, status = "Stopped") }
            player.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun stopStreaming() {
        job?.cancel()
        client.stop()
        player.stop()
        PlaybackStateHolder.reset()
    }

    private fun buildNotification(text: String): Notification {
        val stopIntent = Intent(this, PlaybackService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(this, 0, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val openIntent = packageManager.getLaunchIntentForPackage(packageName)
        val openPending = PendingIntent.getActivity(this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "AudioSync Playback", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("AudioSync")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_delete, "Stop", stopPending)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(text))
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "audiosync_playback"
        const val NOTIF_ID = 1001
        const val ACTION_START = "com.dwip.audio.START"
        const val ACTION_STOP = "com.dwip.audio.STOP"
        const val EXTRA_IP = "extra_ip"
        const val EXTRA_PORT = "extra_port"
        const val EXTRA_QUALITY = "extra_quality"

        fun start(context: Context, pc: DiscoveredPc, quality: Quality) {
            val intent = Intent(context, PlaybackService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_IP, pc.ip)
                putExtra(EXTRA_PORT, pc.port)
                putExtra(EXTRA_QUALITY, quality.wire)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, PlaybackService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}
EOF