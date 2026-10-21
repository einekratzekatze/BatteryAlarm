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
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import com.einekratzekatze.batteryalarm.data.TriggerRepository
import com.einekratzekatze.batteryalarm.databinding.ActivityAlarmCreatorBinding
import com.einekratzekatze.batteryalarm.model.ActionType
import com.einekratzekatze.batteryalarm.model.BatteryTrigger
import com.einekratzekatze.batteryalarm.model.Direction
import com.einekratzekatze.batteryalarm.service.BatteryMonitorService

class AlarmCreatorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAlarmCreatorBinding
    private lateinit var triggerRepository: TriggerRepository
    private var editingTriggerId: String? = null
    private var isUpdatingFromSlider = false
    private var isUpdatingFromEditText = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityAlarmCreatorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Create Alarm"

        triggerRepository = TriggerRepository(this)

        setupUI()
        setDefaultName()
        loadTriggerIfEditing()
    }

    private fun setupUI() {
        // Sync slider -> EditText
        binding.sliderPercentage.addOnChangeListener { _, value, fromUser ->
            if (fromUser && !isUpdatingFromEditText) {
                isUpdatingFromSlider = true
                binding.etPercentage.setText(value.toInt().toString())
                isUpdatingFromSlider = false
            }
        }

        // Sync EditText -> slider with validation
        binding.etPercentage.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(editable: android.text.Editable?) {
                if (isUpdatingFromSlider) return

                val text = editable?.toString() ?: return
                if (text.isEmpty()) return

                // Remove leading zeros without causing flashing
                val cleaned = when {
                    text == "0" -> "0"
                    text == "00" || text == "000" -> {
                        editable.replace(0, editable.length, "0")
                        return
                    }
                    text.startsWith("0") && text.length > 1 -> text.trimStart('0')
                    else -> text
                }

                // Limit to 2 digits or exactly "100"
                val limited = when {
                    cleaned.length > 3 -> cleaned.substring(0, 3)
                    cleaned.length == 3 && cleaned != "100" -> cleaned.substring(0, 2)
                    else -> cleaned
                }

                // Update EditText if cleaned/limited
                if (limited != text) {
                    val cursorPos = binding.etPercentage.selectionStart
                    editable.replace(0, editable.length, limited)
                    binding.etPercentage.setSelection(minOf(cursorPos, limited.length))
                    return
                }

                // Sync to slider
                val value = limited.toIntOrNull()
                if (value != null && value in 0..100) {
                    isUpdatingFromEditText = true
                    binding.sliderPercentage.value = value.toFloat()
                    isUpdatingFromEditText = false
                }
            }
        })

        binding.btnTest.setOnClickListener {
            testNotification()
        }

        binding.btnSave.setOnClickListener {
            saveTrigger()
        }

        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setDefaultName() {
        if (editingTriggerId == null) {
            val defaultName = generateDefaultName()

            // Set as hint (placeholder) instead of actual text
            binding.tilName.placeholderText = defaultName

            // Make text gray initially and select all on focus
            val typedValue = android.util.TypedValue()
            theme.resolveAttribute(com.google.android.material.R.attr.colorOnSurfaceVariant, typedValue, true)
            binding.etName.setTextColor(typedValue.data)

            // Set default text that will be replaced
            binding.etName.setText(defaultName)

            binding.etName.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    // Restore normal color and select all
                    val normalTypedValue = android.util.TypedValue()
                    theme.resolveAttribute(com.google.android.material.R.attr.colorOnSurface, normalTypedValue, true)
                    binding.etName.setTextColor(normalTypedValue.data)
                    binding.etName.selectAll()
                }
            }
        }
    }

    private fun generateDefaultName(): String {
        val existingNames = triggerRepository.getAllTriggers()
            .map { it.label }
            .toSet()

        // Find first available "Alarm X" number
        var number = 1
        while (existingNames.contains("Alarm $number")) {
            number++
        }

        return "Alarm $number"
    }

    private fun loadTriggerIfEditing() {
        editingTriggerId = intent.getStringExtra(EXTRA_TRIGGER_ID)
        editingTriggerId?.let { id ->
            supportActionBar?.title = "Edit Alarm"

            val triggers = triggerRepository.getAllTriggers()
            val trigger = triggers.find { it.id == id } ?: return

            binding.etName.setText(trigger.label)
            binding.sliderPercentage.value = trigger.percentage.toFloat()
            binding.etPercentage.setText(trigger.percentage.toString())

            when (trigger.direction) {
                Direction.CHARGING -> binding.toggleDirection.check(R.id.btnCharging)
                Direction.DISCHARGING -> binding.toggleDirection.check(R.id.btnDischarging)
            }

            when (trigger.actionType) {
                ActionType.NOTIFICATION -> binding.radioGroupAction.check(R.id.rbNotification)
                ActionType.PRIORITY_NOTIFICATION -> binding.radioGroupAction.check(R.id.rbPriority)
                ActionType.ALERT -> binding.radioGroupAction.check(R.id.rbAlert)
                ActionType.FULL_ALARM -> binding.radioGroupAction.check(R.id.rbFullAlarm)
            }
        }
    }

    private fun testNotification() {
        val inputName = binding.etName.text?.toString()?.trim()
        val name = if (inputName.isNullOrBlank()) {
            binding.tilName.placeholderText?.toString() ?: generateDefaultName()
        } else {
            inputName
        }

        val percentageText = binding.etPercentage.text?.toString()
        val percentage = percentageText?.toIntOrNull() ?: 50

        val direction = when (binding.toggleDirection.checkedButtonId) {
            R.id.btnCharging -> Direction.CHARGING
            R.id.btnDischarging -> Direction.DISCHARGING
            else -> Direction.CHARGING
        }

        val actionType = when (binding.radioGroupAction.checkedRadioButtonId) {
            R.id.rbNotification -> ActionType.NOTIFICATION
            R.id.rbPriority -> ActionType.PRIORITY_NOTIFICATION
            R.id.rbAlert -> ActionType.ALERT
            R.id.rbFullAlarm -> ActionType.FULL_ALARM
            else -> ActionType.ALERT
        }

        // Create temporary trigger for testing
        val testTrigger = BatteryTrigger(
            id = "test_notification",
            percentage = percentage,
            direction = direction,
            actionType = actionType,
            isEnabled = true,
            label = name
        )

        // Create and show notification using service's notification creation logic
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // For Full Alarm, check permission on Android 14+
        if (actionType == ActionType.FULL_ALARM && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (!notificationManager.canUseFullScreenIntent()) {
                android.widget.Toast.makeText(
                    this,
                    "Full screen intent permission not granted. Please enable in Settings > Apps > Battery Alarm > Notifications",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }

        val notification = BatteryMonitorService.createTestNotification(this, testTrigger)
        // For a full alarm, AlarmSoundService posts and owns the notification
        if (actionType != ActionType.FULL_ALARM) {
            notificationManager.notify(System.currentTimeMillis().toInt(), notification)
        }
    }

    private fun saveTrigger() {
        val inputName = binding.etName.text?.toString()?.trim()

        // Use placeholder hint if name is empty
        val name = if (inputName.isNullOrBlank()) {
            binding.tilName.placeholderText?.toString() ?: generateDefaultName()
        } else {
            inputName
        }

        binding.tilName.error = null

        val percentageText = binding.etPercentage.text?.toString()
        val percentage = percentageText?.toIntOrNull() ?: 50

        if (percentage !in 0..100) {
            binding.etPercentage.error = "Must be 0-100"
            return
        }
        binding.etPercentage.error = null

        val direction = when (binding.toggleDirection.checkedButtonId) {
            R.id.btnCharging -> Direction.CHARGING
            R.id.btnDischarging -> Direction.DISCHARGING
            else -> Direction.CHARGING
        }

        val actionType = when (binding.radioGroupAction.checkedRadioButtonId) {
            R.id.rbNotification -> ActionType.NOTIFICATION
            R.id.rbPriority -> ActionType.PRIORITY_NOTIFICATION
            R.id.rbAlert -> ActionType.ALERT
            R.id.rbFullAlarm -> ActionType.FULL_ALARM
            else -> ActionType.ALERT
        }

        // Use local variable to enable smart cast
        val triggerIdToEdit = editingTriggerId

        val trigger = if (triggerIdToEdit != null) {
            // Editing existing trigger - preserve ID
            BatteryTrigger(
                id = triggerIdToEdit,
                percentage = percentage,
                direction = direction,
                actionType = actionType,
                isEnabled = true,
                label = name
            )
        } else {
            // Creating new trigger - auto-generate ID
            BatteryTrigger(
                percentage = percentage,
                direction = direction,
                actionType = actionType,
                isEnabled = true,
                label = name
            )
        }

        triggerRepository.saveTrigger(trigger)
        finish()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        const val EXTRA_TRIGGER_ID = "trigger_id"
    }
}
