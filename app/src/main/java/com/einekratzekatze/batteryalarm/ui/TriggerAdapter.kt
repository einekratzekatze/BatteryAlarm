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

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.einekratzekatze.batteryalarm.databinding.ItemTriggerBinding
import com.einekratzekatze.batteryalarm.model.ActionType
import com.einekratzekatze.batteryalarm.model.BatteryTrigger
import com.einekratzekatze.batteryalarm.model.Direction

class TriggerAdapter(
    private val onToggleEnabled: (String, Boolean) -> Unit,
    private val onTriggerClick: (BatteryTrigger) -> Unit,
    private val onDeleteClick: (BatteryTrigger) -> Unit
) : ListAdapter<BatteryTrigger, TriggerAdapter.TriggerViewHolder>(TriggerDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TriggerViewHolder {
        val binding = ItemTriggerBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return TriggerViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TriggerViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TriggerViewHolder(
        private val binding: ItemTriggerBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(trigger: BatteryTrigger) {
            binding.tvLabel.text = trigger.label

            // Apply transparency if disabled (reduce alpha by 1/3)
            binding.tvLabel.alpha = if (trigger.isEnabled) 1.0f else 0.67f

            val direction = when (trigger.direction) {
                Direction.CHARGING -> "Charging"
                Direction.DISCHARGING -> "Discharging"
            }

            val actionType = when (trigger.actionType) {
                ActionType.NOTIFICATION -> "Notification"
                ActionType.PRIORITY_NOTIFICATION -> "Priority"
                ActionType.ALERT -> "Alert"
                ActionType.FULL_ALARM -> "Full Alarm"
            }

            binding.tvDetails.text = "${trigger.percentage}% • $direction • $actionType"

            binding.switchEnabled.setOnCheckedChangeListener(null)
            binding.switchEnabled.isChecked = trigger.isEnabled
            binding.switchEnabled.setOnCheckedChangeListener { _, isChecked ->
                onToggleEnabled(trigger.id, isChecked)
            }

            binding.btnDelete.setOnClickListener {
                onDeleteClick(trigger)
            }

            binding.root.setOnClickListener {
                onTriggerClick(trigger)
            }
        }
    }

    private class TriggerDiffCallback : DiffUtil.ItemCallback<BatteryTrigger>() {
        override fun areItemsTheSame(oldItem: BatteryTrigger, newItem: BatteryTrigger): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: BatteryTrigger, newItem: BatteryTrigger): Boolean {
            return oldItem == newItem
        }
    }
}
