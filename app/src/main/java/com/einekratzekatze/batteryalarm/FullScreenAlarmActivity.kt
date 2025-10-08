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


package com.einekratzekatze.batteryalarm

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.einekratzekatze.batteryalarm.databinding.ActivityFullScreenAlarmBinding
import com.einekratzekatze.batteryalarm.service.AlarmSoundService

class FullScreenAlarmActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFullScreenAlarmBinding
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Show when locked and turn screen on
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        // Keep screen on
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Acquire wake lock
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.FULL_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
            "BatteryAlarm::FullScreenAlarm"
        ).apply {
            acquire(10 * 60 * 1000L) // 10 minutes timeout
        }

        binding = ActivityFullScreenAlarmBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Get alarm details from intent
        val label = intent.getStringExtra(EXTRA_LABEL) ?: "Battery Alarm"
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: "Battery level threshold reached"
        val triggerId = intent.getStringExtra(EXTRA_TRIGGER_ID) ?: ""

        binding.tvAlarmLabel.text = label
        binding.tvAlarmMessage.text = message

        binding.btnDismiss.setOnClickListener {
            dismissAlarm(triggerId)
        }
    }

    private fun dismissAlarm(triggerId: String) {
        // Stop alarm sound service with trigger ID
        val stopIntent = Intent(this, AlarmSoundService::class.java).apply {
            putExtra(AlarmSoundService.EXTRA_TRIGGER_ID, triggerId)
        }
        stopService(stopIntent)

        // Cancel the notification
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(triggerId.hashCode())

        // Release wake lock
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }

        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }
    }

    companion object {
        const val EXTRA_LABEL = "label"
        const val EXTRA_MESSAGE = "message"
        const val EXTRA_TRIGGER_ID = "trigger_id"
    }
}
