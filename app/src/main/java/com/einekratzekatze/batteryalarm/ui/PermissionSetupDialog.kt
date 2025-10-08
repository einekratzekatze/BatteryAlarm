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


package com.einekratzekatze.batteryalarm.ui

import android.app.Activity
import android.os.Build
import com.einekratzekatze.batteryalarm.util.PermissionHelper
import com.google.android.material.dialog.MaterialAlertDialogBuilder

object PermissionSetupDialog {

    fun show(activity: Activity, onComplete: () -> Unit) {
        val status = PermissionHelper.checkAllPermissions(activity)

        if (status.allGranted) {
            onComplete()
            return
        }

        // Build permission requirements list
        val missingPermissions = mutableListOf<String>()
        if (!status.hasNotificationPermission) {
            missingPermissions.add("• Notifications - Required to show battery alarms")
        }
        if (!status.canUseFullScreenIntent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            missingPermissions.add("• Full screen intent - Required for full alarm to wake screen when locked")
        }
        if (!status.isBatteryOptimizationDisabled) {
            missingPermissions.add("• Battery optimization exemption - Required to monitor battery in background")
        }

        val message = buildString {
            append("Battery Alarm needs the following permissions to work properly:\n\n")
            append(missingPermissions.joinToString("\n"))
            append("\n\nWe'll guide you through the setup process.")
        }

        MaterialAlertDialogBuilder(activity)
            .setTitle("Setup Required")
            .setMessage(message)
            .setPositiveButton("Continue") { _, _ ->
                requestPermissionsSequentially(activity, status, onComplete)
            }
            .setNegativeButton("Skip") { _, _ ->
                onComplete()
            }
            .setCancelable(false)
            .show()
    }

    private fun requestPermissionsSequentially(
        activity: Activity,
        status: PermissionHelper.PermissionStatus,
        onComplete: () -> Unit
    ) {
        // Step 1: Request POST_NOTIFICATIONS
        if (!status.hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            showNotificationPermissionDialog(activity) {
                PermissionHelper.requestNotificationPermission(activity)
                // Continue to next step after user interacts
                proceedToFullScreenIntent(activity, onComplete)
            }
            return
        }

        // Step 2: Full screen intent
        proceedToFullScreenIntent(activity, onComplete)
    }

    private fun proceedToFullScreenIntent(activity: Activity, onComplete: () -> Unit) {
        if (!PermissionHelper.canUseFullScreenIntent(activity) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            showFullScreenIntentDialog(activity) {
                PermissionHelper.openFullScreenIntentSettings(activity)
                // Continue to next step
                proceedToBatteryOptimization(activity, onComplete)
            }
            return
        }

        // Step 3: Battery optimization
        proceedToBatteryOptimization(activity, onComplete)
    }

    private fun proceedToBatteryOptimization(activity: Activity, onComplete: () -> Unit) {
        if (!PermissionHelper.isBatteryOptimizationDisabled(activity)) {
            showBatteryOptimizationDialog(activity) {
                PermissionHelper.requestBatteryOptimizationExemption(activity)
                onComplete()
            }
            return
        }

        onComplete()
    }

    private fun showNotificationPermissionDialog(activity: Activity, onContinue: () -> Unit) {
        MaterialAlertDialogBuilder(activity)
            .setTitle("Allow Notifications")
            .setMessage("Battery Alarm needs notification permission to alert you when battery thresholds are reached.\n\nPlease tap 'Allow' on the next screen.")
            .setPositiveButton("Continue") { _, _ ->
                onContinue()
            }
            .setNegativeButton("Skip") { _, _ ->
                proceedToFullScreenIntent(activity) {}
            }
            .show()
    }

    private fun showFullScreenIntentDialog(activity: Activity, onContinue: () -> Unit) {
        MaterialAlertDialogBuilder(activity)
            .setTitle("Enable Full Screen Alarms")
            .setMessage("For full alarms to wake your screen when locked:\n\n1. Tap 'Open Settings'\n2. Enable 'Full screen intent' or 'Display over other apps'\n3. Return to the app")
            .setPositiveButton("Open Settings") { _, _ ->
                onContinue()
            }
            .setNegativeButton("Skip") { _, _ ->
                proceedToBatteryOptimization(activity) {}
            }
            .show()
    }

    private fun showBatteryOptimizationDialog(activity: Activity, onContinue: () -> Unit) {
        MaterialAlertDialogBuilder(activity)
            .setTitle("Disable Battery Optimization")
            .setMessage("Battery Alarm needs to run in the background to monitor battery levels.\n\nPlease tap 'Allow' or 'Don't optimize' on the next screen.")
            .setPositiveButton("Continue") { _, _ ->
                onContinue()
            }
            .setNegativeButton("Skip") { _, _ ->
                // All done
            }
            .show()
    }
}
