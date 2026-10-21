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
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.einekratzekatze.batteryalarm.FullScreenAlarmActivity
import com.einekratzekatze.batteryalarm.MainActivity
import com.einekratzekatze.batteryalarm.R
import com.einekratzekatze.batteryalarm.data.TriggerRepository
import com.einekratzekatze.batteryalarm.model.ActionType
import com.einekratzekatze.batteryalarm.model.BatteryTrigger
import com.einekratzekatze.batteryalarm.model.Direction
import com.einekratzekatze.batteryalarm.receiver.AlarmDismissReceiver

class BatteryMonitorService : Service() {

    private lateinit var triggerRepository: TriggerRepository
    private lateinit var notificationManager: NotificationManager
    private var previousBatteryLevel = -1
    private var isCharging = false
    private val firedTriggers = mutableSetOf<String>()

    private val triggerDeleteReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_TRIGGER_DELETED) {
                val triggerId = intent.getStringExtra(EXTRA_TRIGGER_ID)
                triggerId?.let { clearTriggerState(it) }
            }
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent?.let {
                val level = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val status = it.getIntExtra(BatteryManager.EXTRA_STATUS, -1)

                if (level >= 0 && scale > 0) {
                    val batteryPct = (level * 100) / scale
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                            status == BatteryManager.BATTERY_STATUS_FULL

                    onBatteryChanged(batteryPct, charging)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        triggerRepository = TriggerRepository(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        createNotificationChannels()
        startForeground(NOTIFICATION_ID, createServiceNotification())

        // Register battery receiver
        val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        registerReceiver(batteryReceiver, batteryFilter)

        // Register trigger delete receiver
        val deleteFilter = IntentFilter(ACTION_TRIGGER_DELETED)
        ContextCompat.registerReceiver(this, triggerDeleteReceiver, deleteFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(batteryReceiver)
        unregisterReceiver(triggerDeleteReceiver)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun onBatteryChanged(currentLevel: Int, charging: Boolean) {
        if (charging && !isCharging) {
            // Plugged in: dismiss any fired DISCHARGING triggers
            dismissFiredTriggersByDirection(Direction.DISCHARGING)
        } else if (!charging && isCharging) {
            // Unplugged: dismiss any fired CHARGING triggers
            dismissFiredTriggersByDirection(Direction.CHARGING)
        }

        if (previousBatteryLevel != -1) {
            checkTriggers(previousBatteryLevel, currentLevel, charging)
        }

        previousBatteryLevel = currentLevel
        isCharging = charging

        notificationManager.notify(NOTIFICATION_ID, createServiceNotification(currentLevel, charging))
    }

    private fun dismissFiredTriggersByDirection(direction: Direction) {
        val allTriggers = triggerRepository.getAllTriggers()
        val toRemove = firedTriggers.filter { triggerId ->
            allTriggers.find { it.id == triggerId }?.direction == direction
        }
        toRemove.forEach { clearTriggerState(it) }
    }

    private fun checkTriggers(previousLevel: Int, currentLevel: Int, charging: Boolean) {
        val enabledTriggers = triggerRepository.getEnabledTriggers()

        enabledTriggers.forEach { trigger ->
            val shouldTrigger = when (trigger.direction) {
                Direction.CHARGING -> {
                    charging && previousLevel < trigger.percentage && currentLevel >= trigger.percentage
                }
                Direction.DISCHARGING -> {
                    !charging && previousLevel > trigger.percentage && currentLevel <= trigger.percentage
                }
            }

            if (shouldTrigger && !firedTriggers.contains(trigger.id)) {
                firedTriggers.add(trigger.id)
                fireTrigger(trigger)
            }

            // Reset trigger if we've moved away from threshold
            if (firedTriggers.contains(trigger.id)) {
                val movedAway = when (trigger.direction) {
                    Direction.CHARGING -> currentLevel < trigger.percentage - TRIGGER_RESET_THRESHOLD
                    Direction.DISCHARGING -> currentLevel > trigger.percentage + TRIGGER_RESET_THRESHOLD
                }
                if (movedAway) {
                    firedTriggers.remove(trigger.id)
                }
            }
        }
    }

    private fun fireTrigger(trigger: BatteryTrigger) {
        if (trigger.actionType == ActionType.FULL_ALARM) {
            // AlarmSoundService runs as a foreground service and owns the alarm notification
            val soundIntent = Intent(this, AlarmSoundService::class.java).apply {
                putExtra(AlarmSoundService.EXTRA_TRIGGER_ID, trigger.id)
                putExtra(AlarmSoundService.EXTRA_TRIGGER_LABEL, trigger.label)
                putExtra(AlarmSoundService.EXTRA_TRIGGER_PERCENTAGE, trigger.percentage)
                putExtra(AlarmSoundService.EXTRA_TRIGGER_DIRECTION, trigger.direction.name)
            }
            try {
                ContextCompat.startForegroundService(this, soundIntent)
                return
            } catch (e: Exception) {
                // Fall through to a plain high-priority notification so the alert isn't lost
                Log.e(TAG, "Could not start AlarmSoundService", e)
            }
        }

        val notification = createTriggerNotification(trigger)
        val notificationId = trigger.id.hashCode()
        notificationManager.notify(notificationId, notification)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val channels = listOf(
                NotificationChannel(
                    CHANNEL_SERVICE,
                    "Battery Monitor Service",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Persistent notification for battery monitoring service"
                    setShowBadge(false)
                },
                NotificationChannel(
                    CHANNEL_NORMAL,
                    "Battery Notifications",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Standard battery level notifications"
                },
                NotificationChannel(
                    CHANNEL_ALARM,
                    "Battery Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "High-priority battery alerts with sound and vibration"
                    setSound(alarmSound, audioAttributes)
                    enableVibration(true)
                },
                NotificationChannel(
                    CHANNEL_FULL_ALARM,
                    "Battery Full Alarms",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Critical battery alarms with full-screen notification"
                    setSound(alarmSound, audioAttributes)
                    enableVibration(true)
                    setBypassDnd(true)
                }
            )

            notificationManager.createNotificationChannels(channels)
        }
    }

    private fun createServiceNotification(batteryPct: Int = -1, isCharging: Boolean = false): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val contentText = if (batteryPct >= 0) {
            val state = if (isCharging) "Charging" else "Discharging"
            "$state · $batteryPct%"
        } else {
            "Monitoring battery level for triggers"
        }

        return NotificationCompat.Builder(this, CHANNEL_SERVICE)
            .setContentTitle("Battery Monitor Active")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.baseline_add_24)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun createTriggerNotification(trigger: BatteryTrigger): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val channelId = when (trigger.actionType) {
            ActionType.NOTIFICATION -> CHANNEL_NORMAL
            ActionType.PRIORITY_NOTIFICATION, ActionType.ALERT -> CHANNEL_ALARM
            ActionType.FULL_ALARM -> CHANNEL_FULL_ALARM
        }

        val direction = trigger.direction.displayText

        val builder = NotificationCompat.Builder(this, channelId)
            .setContentTitle(trigger.label)
            .setContentText("Battery $direction ${trigger.percentage}%")
            .setSmallIcon(R.drawable.baseline_add_24)
            .setContentIntent(pendingIntent)
            .setAutoCancel(trigger.actionType != ActionType.FULL_ALARM)
            .setOngoing(trigger.actionType == ActionType.FULL_ALARM)  // Non-dismissible for full alarm
            .setPriority(
                if (trigger.actionType == ActionType.NOTIFICATION)
                    NotificationCompat.PRIORITY_DEFAULT
                else
                    NotificationCompat.PRIORITY_HIGH
            )
            .setCategory(
                if (trigger.actionType == ActionType.ALERT || trigger.actionType == ActionType.FULL_ALARM)
                    NotificationCompat.CATEGORY_ALARM
                else
                    NotificationCompat.CATEGORY_EVENT
            )

        // Add full-screen intent and dismiss action for FULL_ALARM
        if (trigger.actionType == ActionType.FULL_ALARM) {
            val fullScreenIntent = Intent(this, FullScreenAlarmActivity::class.java).apply {
                putExtra(FullScreenAlarmActivity.EXTRA_LABEL, trigger.label)
                putExtra(FullScreenAlarmActivity.EXTRA_MESSAGE, "Battery $direction ${trigger.percentage}%")
                putExtra(FullScreenAlarmActivity.EXTRA_TRIGGER_ID, trigger.id)
            }
            val fullScreenPendingIntent = PendingIntent.getActivity(
                this, trigger.id.hashCode(), fullScreenIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.setFullScreenIntent(fullScreenPendingIntent, true)

            // Add Dismiss action button
            val dismissIntent = Intent(this, AlarmDismissReceiver::class.java).apply {
                action = AlarmDismissReceiver.ACTION_DISMISS_ALARM
                putExtra(AlarmDismissReceiver.EXTRA_TRIGGER_ID, trigger.id)
            }
            val dismissPendingIntent = PendingIntent.getBroadcast(
                this, trigger.id.hashCode() + 1, dismissIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(
                R.drawable.baseline_add_24,
                "Dismiss",
                dismissPendingIntent
            )
        }

        return builder.build()
    }

    private fun clearTriggerState(triggerId: String) {
        // Remove from fired triggers
        firedTriggers.remove(triggerId)

        // Cancel notification if displayed
        val notificationId = triggerId.hashCode()
        notificationManager.cancel(notificationId)

        // Stop alarm sound if running
        val stopIntent = Intent(AlarmSoundService.ACTION_STOP_ALARM).apply {
            putExtra(AlarmSoundService.EXTRA_TRIGGER_ID, triggerId)
        }
        sendBroadcast(stopIntent)
    }

    companion object {
        private const val TAG = "BatteryMonitorService"
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_SERVICE = "battery_service"
        private const val CHANNEL_NORMAL = "battery_normal"
        private const val CHANNEL_ALARM = "battery_alarm"
        const val CHANNEL_FULL_ALARM = "battery_full_alarm"
        private const val TRIGGER_RESET_THRESHOLD = 2 // Reset trigger when 2% away from threshold

        // Broadcast action for trigger deletion
        const val ACTION_TRIGGER_DELETED = "com.einekratzekatze.batteryalarm.TRIGGER_DELETED"
        const val EXTRA_TRIGGER_ID = "trigger_id"

        // Helper method for testing notifications from AlarmCreatorActivity
        fun createTestNotification(context: Context, trigger: BatteryTrigger): Notification {
            val intent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context, 0, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val channelId = when (trigger.actionType) {
                ActionType.NOTIFICATION -> CHANNEL_NORMAL
                ActionType.PRIORITY_NOTIFICATION, ActionType.ALERT -> CHANNEL_ALARM
                ActionType.FULL_ALARM -> CHANNEL_FULL_ALARM
            }

            val direction = trigger.direction.displayText

            val builder = NotificationCompat.Builder(context, channelId)
                .setContentTitle(trigger.label)
                .setContentText("Battery $direction ${trigger.percentage}%")
                .setSmallIcon(R.drawable.baseline_add_24)
                .setContentIntent(pendingIntent)
                .setAutoCancel(trigger.actionType != ActionType.FULL_ALARM)
                .setOngoing(trigger.actionType == ActionType.FULL_ALARM)  // Non-dismissible for full alarm
                .setPriority(
                    if (trigger.actionType == ActionType.NOTIFICATION)
                        NotificationCompat.PRIORITY_DEFAULT
                    else
                        NotificationCompat.PRIORITY_HIGH
                )
                .setCategory(
                    if (trigger.actionType == ActionType.ALERT || trigger.actionType == ActionType.FULL_ALARM)
                        NotificationCompat.CATEGORY_ALARM
                    else
                        NotificationCompat.CATEGORY_EVENT
                )

            // Add full-screen intent and dismiss action for FULL_ALARM
            if (trigger.actionType == ActionType.FULL_ALARM) {
                val fullScreenIntent = Intent(context, FullScreenAlarmActivity::class.java).apply {
                    putExtra(FullScreenAlarmActivity.EXTRA_LABEL, trigger.label)
                    putExtra(FullScreenAlarmActivity.EXTRA_MESSAGE, "Battery $direction ${trigger.percentage}%")
                    putExtra(FullScreenAlarmActivity.EXTRA_TRIGGER_ID, trigger.id)
                }
                val fullScreenPendingIntent = PendingIntent.getActivity(
                    context, trigger.id.hashCode(), fullScreenIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                builder.setFullScreenIntent(fullScreenPendingIntent, true)

                // Add Dismiss action button
                val dismissIntent = Intent(context, AlarmDismissReceiver::class.java).apply {
                    action = AlarmDismissReceiver.ACTION_DISMISS_ALARM
                    putExtra(AlarmDismissReceiver.EXTRA_TRIGGER_ID, trigger.id)
                }
                val dismissPendingIntent = PendingIntent.getBroadcast(
                    context, trigger.id.hashCode() + 1, dismissIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                builder.addAction(
                    R.drawable.baseline_add_24,
                    "Dismiss",
                    dismissPendingIntent
                )

                // Start alarm sound for test
                val soundIntent = Intent(context, AlarmSoundService::class.java).apply {
                    putExtra(AlarmSoundService.EXTRA_TRIGGER_ID, trigger.id)
                    putExtra(AlarmSoundService.EXTRA_TRIGGER_LABEL, trigger.label)
                    putExtra(AlarmSoundService.EXTRA_TRIGGER_PERCENTAGE, trigger.percentage)
                    putExtra(AlarmSoundService.EXTRA_TRIGGER_DIRECTION, trigger.direction.name)
                }
                ContextCompat.startForegroundService(context, soundIntent)
            }

            return builder.build()
        }
    }
}
