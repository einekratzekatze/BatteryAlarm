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

import android.app.Notification
import android.app.PendingIntent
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
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.einekratzekatze.batteryalarm.FullScreenAlarmActivity
import com.einekratzekatze.batteryalarm.MainActivity
import com.einekratzekatze.batteryalarm.R
import com.einekratzekatze.batteryalarm.model.Direction
import com.einekratzekatze.batteryalarm.receiver.AlarmDismissReceiver

class AlarmSoundService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var currentTriggerId: String? = null
    private var currentNotificationId: Int = 0

    private val stopAlarmReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_STOP_ALARM) {
                val triggerId = intent.getStringExtra(EXTRA_TRIGGER_ID)
                if (triggerId == currentTriggerId) {
                    stopAlarmSound()
                    @Suppress("DEPRECATION")
                    stopForeground(true)
                    stopSelf()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        val filter = IntentFilter(ACTION_STOP_ALARM)
        ContextCompat.registerReceiver(this, stopAlarmReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            // Restarted by the system after being killed; nothing to ring for
            stopSelf()
            return START_NOT_STICKY
        }
        currentTriggerId = intent.getStringExtra(EXTRA_TRIGGER_ID)
        val label = intent.getStringExtra(EXTRA_TRIGGER_LABEL) ?: "Battery Alarm"
        val percentage = intent.getIntExtra(EXTRA_TRIGGER_PERCENTAGE, 0) ?: 0
        val directionName = intent.getStringExtra(EXTRA_TRIGGER_DIRECTION)
        val direction = Direction.entries.firstOrNull { it.name == directionName } ?: Direction.CHARGING

        currentNotificationId = currentTriggerId?.hashCode() ?: DEFAULT_NOTIFICATION_ID
        val notification = buildAlarmNotification(currentTriggerId ?: "", label, percentage, direction)
        try {
            startForeground(currentNotificationId, notification)
        } catch (e: Exception) {
            // Still ring even if the system refuses foreground status
            Log.e(TAG, "startForeground failed", e)
        }

        startAlarmSound()
        startVibration()

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        stopAlarmSound()
        unregisterReceiver(stopAlarmReceiver)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildAlarmNotification(
        triggerId: String,
        label: String,
        percentage: Int,
        direction: Direction
    ): Notification {
        val directionText = direction.displayText

        val contentIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val fullScreenIntent = Intent(this, FullScreenAlarmActivity::class.java).apply {
            putExtra(FullScreenAlarmActivity.EXTRA_LABEL, label)
            putExtra(FullScreenAlarmActivity.EXTRA_MESSAGE, "Battery $directionText $percentage%")
            putExtra(FullScreenAlarmActivity.EXTRA_TRIGGER_ID, triggerId)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this, triggerId.hashCode(), fullScreenIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val dismissIntent = Intent(this, AlarmDismissReceiver::class.java).apply {
            action = AlarmDismissReceiver.ACTION_DISMISS_ALARM
            putExtra(AlarmDismissReceiver.EXTRA_TRIGGER_ID, triggerId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            this, triggerId.hashCode() + 1, dismissIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, BatteryMonitorService.CHANNEL_FULL_ALARM)
            .setContentTitle(label)
            .setContentText("Battery $directionText $percentage%")
            .setSmallIcon(R.drawable.baseline_add_24)
            .setContentIntent(contentIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .addAction(R.drawable.baseline_add_24, "Dismiss", dismissPendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .build()
    }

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
            Log.e(TAG, "Failed to start alarm sound", e)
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
        private const val TAG = "AlarmSoundService"
        const val ACTION_STOP_ALARM = "com.einekratzekatze.batteryalarm.STOP_ALARM"
        const val EXTRA_TRIGGER_ID = "trigger_id"
        const val EXTRA_TRIGGER_LABEL = "trigger_label"
        const val EXTRA_TRIGGER_PERCENTAGE = "trigger_percentage"
        const val EXTRA_TRIGGER_DIRECTION = "trigger_direction"
        private const val DEFAULT_NOTIFICATION_ID = 2
    }
}
