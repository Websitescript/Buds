package com.falah.buds

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import kotlinx.coroutines.flow.MutableStateFlow

object FindPhone {
    val active = MutableStateFlow(false)
    private var mp: MediaPlayer? = null
    private const val CH = "find_phone"

    fun start(c: Context) {
        if (mp != null) return
        val am = c.getSystemService(AudioManager::class.java)
        am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
        mp = MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            setDataSource(c, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
            isLooping = true
            prepare(); start()
        }
        active.value = true
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Find my phone", NotificationManager.IMPORTANCE_HIGH))
        val stop = PendingIntent.getBroadcast(c, 99,
            Intent(c, ActionReceiver::class.java).setAction(ActionReceiver.STOP_RING),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(c, CH).setSmallIcon(R.drawable.ic_buds)
            .setContentTitle("Your earbuds are finding your phone").setOngoing(true)
            .addAction(Notification.Action.Builder(R.drawable.ic_buds, "Stop", stop).build()).build()
        runCatching { nm.notify(99, n) }
    }

    fun stop(c: Context) {
        runCatching { mp?.stop(); mp?.release() }
        mp = null
        active.value = false
        c.getSystemService(NotificationManager::class.java).cancel(99)
    }
}
