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

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.provider.Settings
import android.view.View
import com.google.android.material.snackbar.Snackbar
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.einekratzekatze.batteryalarm.data.TriggerRepository
import com.einekratzekatze.batteryalarm.databinding.ActivityMainBinding
import com.einekratzekatze.batteryalarm.service.BatteryMonitorService
import com.einekratzekatze.batteryalarm.ui.PermissionSetupDialog
import com.einekratzekatze.batteryalarm.ui.TriggerAdapter
import com.einekratzekatze.batteryalarm.util.PermissionHelper

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var triggerRepository: TriggerRepository
    private lateinit var adapter: TriggerAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = "Battery Alarms"

        triggerRepository = TriggerRepository(this)

        setupRecyclerView()

        // Check permissions on first launch
        checkAndRequestPermissions()

        binding.fab.setOnClickListener {
            startActivity(Intent(this, AlarmCreatorActivity::class.java))
        }
    }

    private fun checkAndRequestPermissions() {
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val isFirstLaunch = prefs.getBoolean("is_first_launch", true)

        if (isFirstLaunch) {
            // Show permission setup on first launch
            PermissionSetupDialog.show(this) {
                prefs.edit().putBoolean("is_first_launch", false).apply()
                startBatteryMonitorService()
            }
        } else {
            // Start service immediately on subsequent launches
            startBatteryMonitorService()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        updateThemeIcon(menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_theme_toggle -> {
                toggleTheme()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun toggleTheme() {
        val currentMode = AppCompatDelegate.getDefaultNightMode()
        val newMode = if (currentMode == AppCompatDelegate.MODE_NIGHT_YES) {
            AppCompatDelegate.MODE_NIGHT_NO
        } else {
            AppCompatDelegate.MODE_NIGHT_YES
        }
        AppCompatDelegate.setDefaultNightMode(newMode)
    }

    private fun updateThemeIcon(menu: Menu) {
        val themeItem = menu.findItem(R.id.action_theme_toggle)

        // Check actual current theme (not just the setting)
        val nightMode = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        val isDarkMode = nightMode == android.content.res.Configuration.UI_MODE_NIGHT_YES

        // Light mode: show moon (to switch to dark)
        // Dark mode: show sun (to switch to light)
        val iconRes = if (isDarkMode) {
            R.drawable.baseline_light_mode_24  // Sun icon
        } else {
            R.drawable.baseline_dark_mode_24   // Moon icon
        }
        themeItem?.setIcon(iconRes)
    }

    override fun onResume() {
        super.onResume()
        loadTriggers()
        updatePermissionWarning()
    }

    private var permissionSnackbar: Snackbar? = null

    /** Keeps a persistent warning visible while a permission needed for reliable alarms is missing. */
    private fun updatePermissionWarning() {
        permissionSnackbar?.dismiss()
        permissionSnackbar = null

        val status = PermissionHelper.checkAllPermissions(this)
        val (message, fix) = when {
            !status.hasNotificationPermission ->
                "Notifications are blocked - alarms cannot be shown" to {
                    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                }
            !status.canUseFullScreenIntent ->
                "Full screen alarms are not allowed - the screen won't wake" to {
                    PermissionHelper.openFullScreenIntentSettings(this)
                }
            !status.isBatteryOptimizationDisabled ->
                "Battery optimization may stop alarms from triggering" to {
                    PermissionHelper.requestBatteryOptimizationExemption(this)
                }
            else -> return
        }

        permissionSnackbar = Snackbar.make(binding.root, message, Snackbar.LENGTH_INDEFINITE)
            .setAction("Fix") { fix() }
            .also { it.show() }
    }

    private fun setupRecyclerView() {
        adapter = TriggerAdapter(
            onToggleEnabled = { triggerId, enabled ->
                triggerRepository.updateTriggerEnabled(triggerId, enabled)
            },
            onTriggerClick = { trigger ->
                val intent = Intent(this, AlarmCreatorActivity::class.java).apply {
                    putExtra(AlarmCreatorActivity.EXTRA_TRIGGER_ID, trigger.id)
                }
                startActivity(intent)
            },
            onDeleteClick = { trigger ->
                showDeleteConfirmation(trigger)
            }
        )

        binding.contentMain.recyclerViewTriggers.adapter = adapter

        // Swipe to delete
        val itemTouchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            0,
            ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.adapterPosition
                val trigger = adapter.currentList[position]
                triggerRepository.deleteTrigger(trigger.id)
                loadTriggers()
            }
        })
        itemTouchHelper.attachToRecyclerView(binding.contentMain.recyclerViewTriggers)
    }

    private fun loadTriggers() {
        val triggers = triggerRepository.getAllTriggers()
        adapter.submitList(triggers.toList())  // Create new list instance for DiffUtil

        if (triggers.isEmpty()) {
            binding.contentMain.tvEmptyState.visibility = View.VISIBLE
            binding.contentMain.recyclerViewTriggers.visibility = View.GONE
        } else {
            binding.contentMain.tvEmptyState.visibility = View.GONE
            binding.contentMain.recyclerViewTriggers.visibility = View.VISIBLE
        }
    }

    private fun startBatteryMonitorService() {
        val serviceIntent = Intent(this, BatteryMonitorService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }

    private fun showDeleteConfirmation(trigger: com.einekratzekatze.batteryalarm.model.BatteryTrigger) {
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle("Delete Alarm")
            .setMessage("Delete \"${trigger.label}\"?")
            .setPositiveButton("Delete") { _, _ ->
                deleteTrigger(trigger)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteTrigger(trigger: com.einekratzekatze.batteryalarm.model.BatteryTrigger) {
        // 1. Delete from repository
        triggerRepository.deleteTrigger(trigger.id)

        // 2. Notify service to clear state
        val intent = Intent(BatteryMonitorService.ACTION_TRIGGER_DELETED).apply {
            putExtra(BatteryMonitorService.EXTRA_TRIGGER_ID, trigger.id)
        }
        sendBroadcast(intent)

        // 3. Reload UI
        loadTriggers()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        when (requestCode) {
            PermissionHelper.REQUEST_POST_NOTIFICATIONS -> {
                // Permission result handled, dialog flow continues automatically
            }
        }
    }
}