/*
 * Battery Alarm - Battery level monitoring and notification app for Android
 * Copyright (C) 2025  Theodor (einekratzekatze)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */


package com.einekratzekatze.batteryalarm.service

import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator

class AlarmSoundService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var currentTriggerId: String? = null

    private val stopAlarmReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_STOP_ALARM) {
                val triggerId = intent.getStringExtra(EXTRA_TRIGGER_ID)
                if (triggerId == currentTriggerId) {
                    stopAlarmSound()

                    // Cancel the notification
                    val notificationManager = context?.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    notificationManager?.cancel(triggerId.hashCode())

                    stopSelf()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        // Register stop alarm receiver
        val filter = IntentFilter(ACTION_STOP_ALARM)
        registerReceiver(stopAlarmReceiver, filter, RECEIVER_NOT_EXPORTED)

        vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        currentTriggerId = intent?.getStringExtra(EXTRA_TRIGGER_ID)

        startAlarmSound()
        startVibration()

        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        stopAlarmSound()
        unregisterReceiver(stopAlarmReceiver)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAlarmSound() {
        try {
            // Stop any existing playback
            mediaPlayer?.release()

            // Get default alarm sound
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)

            mediaPlayer = MediaPlayer().apply {
                setDataSource(applicationContext, alarmUri)

                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )

                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopAlarmSound() {
        mediaPlayer?.let {
            if (it.isPlaying) {
                it.stop()
            }
            it.release()
        }
        mediaPlayer = null

        stopVibration()
    }

    private fun startVibration() {
        vibrator?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Vibrate pattern: wait 500ms, vibrate 1000ms, repeat
                val pattern = longArrayOf(500, 1000)
                val effect = VibrationEffect.createWaveform(pattern, 0)
                it.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val pattern = longArrayOf(500, 1000)
                it.vibrate(pattern, 0)
            }
        }
    }

    private fun stopVibration() {
        vibrator?.cancel()
    }

    companion object {
        const val ACTION_STOP_ALARM = "com.einekratzekatze.batteryalarm.STOP_ALARM"
        const val EXTRA_TRIGGER_ID = "trigger_id"
    }
}
