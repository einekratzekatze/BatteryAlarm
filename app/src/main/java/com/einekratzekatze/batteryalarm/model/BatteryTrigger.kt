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


package com.einekratzekatze.batteryalarm.model

import java.util.UUID

data class BatteryTrigger(
    val id: String = UUID.randomUUID().toString(),
    val percentage: Int,
    val direction: Direction,
    val actionType: ActionType,
    val isEnabled: Boolean = true,
    val label: String
) {
    init {
        require(percentage in 0..100) { "Percentage must be between 0 and 100" }
        require(label.isNotBlank()) { "Label cannot be blank" }
    }
}
