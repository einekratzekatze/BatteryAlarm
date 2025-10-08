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


package com.einekratzekatze.batteryalarm.data

import android.content.Context
import android.content.SharedPreferences
import com.einekratzekatze.batteryalarm.model.ActionType
import com.einekratzekatze.batteryalarm.model.BatteryTrigger
import com.einekratzekatze.batteryalarm.model.Direction
import org.json.JSONArray
import org.json.JSONObject

class TriggerRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getAllTriggers(): List<BatteryTrigger> {
        val triggersJson = prefs.getString(KEY_TRIGGERS, null) ?: return emptyList()
        return try {
            val jsonArray = JSONArray(triggersJson)
            (0 until jsonArray.length()).map { index ->
                jsonArray.getJSONObject(index).toBatteryTrigger()
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveTrigger(trigger: BatteryTrigger) {
        val triggers = getAllTriggers().toMutableList()
        val existingIndex = triggers.indexOfFirst { it.id == trigger.id }

        if (existingIndex >= 0) {
            triggers[existingIndex] = trigger
        } else {
            triggers.add(trigger)
        }

        saveTriggers(triggers)
    }

    fun deleteTrigger(triggerId: String) {
        val triggers = getAllTriggers().filter { it.id != triggerId }
        saveTriggers(triggers)
    }

    fun updateTriggerEnabled(triggerId: String, enabled: Boolean) {
        val triggers = getAllTriggers().map {
            if (it.id == triggerId) it.copy(isEnabled = enabled) else it
        }
        saveTriggers(triggers)
    }

    fun getEnabledTriggers(): List<BatteryTrigger> {
        return getAllTriggers().filter { it.isEnabled }
    }

    private fun saveTriggers(triggers: List<BatteryTrigger>) {
        val jsonArray = JSONArray()
        triggers.forEach { trigger ->
            jsonArray.put(trigger.toJson())
        }
        prefs.edit().putString(KEY_TRIGGERS, jsonArray.toString()).apply()
    }

    private fun BatteryTrigger.toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("percentage", percentage)
            put("direction", direction.name)
            put("actionType", actionType.name)
            put("isEnabled", isEnabled)
            put("label", label)
        }
    }

    private fun JSONObject.toBatteryTrigger(): BatteryTrigger {
        return BatteryTrigger(
            id = getString("id"),
            percentage = getInt("percentage"),
            direction = Direction.valueOf(getString("direction")),
            actionType = ActionType.valueOf(getString("actionType")),
            isEnabled = getBoolean("isEnabled"),
            label = getString("label")
        )
    }

    companion object {
        private const val PREFS_NAME = "battery_alarm_prefs"
        private const val KEY_TRIGGERS = "triggers"
    }
}
