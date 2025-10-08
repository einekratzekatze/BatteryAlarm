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

import com.einekratzekatze.batteryalarm.model.BatteryTrigger
import com.einekratzekatze.batteryalarm.model.Direction

/**
 * Testable battery trigger logic extracted from BatteryMonitorService.
 * Handles threshold crossing detection, trigger cooldown, and auto-dismiss behavior.
 */
class BatteryTriggerLogic {

    private var previousBatteryLevel = -1
    private var isCharging = false
    private val firedTriggers = mutableSetOf<String>()

    /**
     * Process battery change and return list of triggers that should fire.
     *
     * @param currentLevel Current battery level (0-100)
     * @param charging Whether device is currently charging
     * @param enabledTriggers List of enabled triggers to check
     * @return List of triggers that should fire now
     */
    fun onBatteryChanged(
        currentLevel: Int,
        charging: Boolean,
        enabledTriggers: List<BatteryTrigger>
    ): List<BatteryTrigger> {
        val triggersToFire = mutableListOf<BatteryTrigger>()

        // Auto-dismiss depletion triggers when charging starts
        if (charging && !isCharging) {
            firedTriggers.clear()
        }

        // Don't check triggers on first reading
        if (previousBatteryLevel != -1) {
            triggersToFire.addAll(
                checkTriggers(previousBatteryLevel, currentLevel, charging, enabledTriggers)
            )
        }

        previousBatteryLevel = currentLevel
        isCharging = charging

        return triggersToFire
    }

    /**
     * Check all triggers and return those that should fire.
     */
    private fun checkTriggers(
        previousLevel: Int,
        currentLevel: Int,
        charging: Boolean,
        enabledTriggers: List<BatteryTrigger>
    ): List<BatteryTrigger> {
        val triggersToFire = mutableListOf<BatteryTrigger>()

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
                triggersToFire.add(trigger)
                firedTriggers.add(trigger.id)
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

        return triggersToFire
    }

    /**
     * Reset internal state (useful for testing).
     */
    fun reset() {
        previousBatteryLevel = -1
        isCharging = false
        firedTriggers.clear()
    }

    companion object {
        const val TRIGGER_RESET_THRESHOLD = 2 // Reset trigger when 2% away from threshold
    }
}
