package com.einekratzekatze.batteryalarm.data

import android.content.Context
import android.content.SharedPreferences
import com.einekratzekatze.batteryalarm.model.ActionType
import com.einekratzekatze.batteryalarm.model.BatteryTrigger
import com.einekratzekatze.batteryalarm.model.Direction
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.*

class TriggerRepositoryTest {

    private lateinit var repository: TriggerRepository
    private lateinit var mockContext: Context
    private lateinit var mockPrefs: SharedPreferences
    private lateinit var mockEditor: SharedPreferences.Editor

    // In-memory storage to simulate SharedPreferences
    private val prefsStorage = mutableMapOf<String, String>()

    @Before
    fun setup() {
        mockContext = mock(Context::class.java)
        mockPrefs = mock(SharedPreferences::class.java)
        mockEditor = mock(SharedPreferences.Editor::class.java)

        // Setup mock behavior
        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockPrefs)
        `when`(mockPrefs.edit()).thenReturn(mockEditor)
        `when`(mockEditor.putString(anyString(), anyString())).thenReturn(mockEditor)

        // Simulate storage
        `when`(mockPrefs.getString(anyString(), org.mockito.ArgumentMatchers.any())).thenAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            val default = invocation.getArgument<String>(1)
            prefsStorage[key] ?: default
        }

        doAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            val value = invocation.getArgument<String>(1)
            prefsStorage[key] = value
            mockEditor
        }.`when`(mockEditor).putString(anyString(), anyString())

        doAnswer {
            // Apply is synchronous in tests
            null
        }.`when`(mockEditor).apply()

        repository = TriggerRepository(mockContext)
    }

    @Test
    fun `getAllTriggers returns empty list when no data`() {
        val triggers = repository.getAllTriggers()
        assertTrue(triggers.isEmpty())
    }

    @Test
    fun `save new trigger adds to SharedPreferences`() {
        val trigger = BatteryTrigger(
            id = "test-1",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            isEnabled = true,
            label = "Test Alarm"
        )

        repository.saveTrigger(trigger)

        verify(mockEditor).putString(eq("triggers"), anyString())
        verify(mockEditor).apply()

        val retrieved = repository.getAllTriggers()
        assertEquals(1, retrieved.size)
        assertEquals(trigger, retrieved[0])
    }

    @Test
    fun `save existing trigger updates entry`() {
        val original = BatteryTrigger(
            id = "test-1",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            isEnabled = true,
            label = "Original"
        )

        repository.saveTrigger(original)

        val updated = original.copy(
            percentage = 20,
            label = "Updated"
        )

        repository.saveTrigger(updated)

        val triggers = repository.getAllTriggers()
        assertEquals(1, triggers.size)
        assertEquals(20, triggers[0].percentage)
        assertEquals("Updated", triggers[0].label)
    }

    @Test
    fun `delete trigger removes from list`() {
        val trigger1 = BatteryTrigger(
            id = "test-1",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = "Alarm 1"
        )

        val trigger2 = BatteryTrigger(
            id = "test-2",
            percentage = 20,
            direction = Direction.DISCHARGING,
            actionType = ActionType.NOTIFICATION,
            label = "Alarm 2"
        )

        repository.saveTrigger(trigger1)
        repository.saveTrigger(trigger2)

        assertEquals(2, repository.getAllTriggers().size)

        repository.deleteTrigger("test-1")

        val remaining = repository.getAllTriggers()
        assertEquals(1, remaining.size)
        assertEquals("test-2", remaining[0].id)
    }

    @Test
    fun `getAllTriggers returns all saved triggers`() {
        val trigger1 = BatteryTrigger(
            id = "test-1",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = "Alarm 1"
        )

        val trigger2 = BatteryTrigger(
            id = "test-2",
            percentage = 20,
            direction = Direction.DISCHARGING,
            actionType = ActionType.NOTIFICATION,
            label = "Alarm 2"
        )

        val trigger3 = BatteryTrigger(
            id = "test-3",
            percentage = 50,
            direction = Direction.CHARGING,
            actionType = ActionType.PRIORITY_NOTIFICATION,
            label = "Alarm 3"
        )

        repository.saveTrigger(trigger1)
        repository.saveTrigger(trigger2)
        repository.saveTrigger(trigger3)

        val triggers = repository.getAllTriggers()
        assertEquals(3, triggers.size)
    }

    @Test
    fun `getEnabledTriggers filters disabled triggers`() {
        val enabled = BatteryTrigger(
            id = "enabled",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            isEnabled = true,
            label = "Enabled"
        )

        val disabled = BatteryTrigger(
            id = "disabled",
            percentage = 20,
            direction = Direction.DISCHARGING,
            actionType = ActionType.ALERT,
            isEnabled = false,
            label = "Disabled"
        )

        repository.saveTrigger(enabled)
        repository.saveTrigger(disabled)

        val enabledTriggers = repository.getEnabledTriggers()
        assertEquals(1, enabledTriggers.size)
        assertEquals("enabled", enabledTriggers[0].id)
        assertTrue(enabledTriggers[0].isEnabled)
    }

    @Test
    fun `updateTriggerEnabled changes only enabled state`() {
        val trigger = BatteryTrigger(
            id = "test-1",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            isEnabled = true,
            label = "Test"
        )

        repository.saveTrigger(trigger)

        repository.updateTriggerEnabled("test-1", false)

        val updated = repository.getAllTriggers()[0]
        assertFalse(updated.isEnabled)
        assertEquals(80, updated.percentage)
        assertEquals("Test", updated.label)
        assertEquals(Direction.CHARGING, updated.direction)
    }

    @Test
    fun `handle corrupted JSON gracefully returns empty list`() {
        prefsStorage["triggers"] = "{ invalid json }"

        val triggers = repository.getAllTriggers()
        assertTrue(triggers.isEmpty())
    }

    @Test
    fun `multiple triggers with same percentage stored correctly`() {
        val trigger1 = BatteryTrigger(
            id = "test-1",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = "Alarm 1"
        )

        val trigger2 = BatteryTrigger(
            id = "test-2",
            percentage = 80,
            direction = Direction.DISCHARGING,
            actionType = ActionType.NOTIFICATION,
            label = "Alarm 2"
        )

        repository.saveTrigger(trigger1)
        repository.saveTrigger(trigger2)

        val triggers = repository.getAllTriggers()
        assertEquals(2, triggers.size)

        val ids = triggers.map { it.id }
        assertTrue(ids.contains("test-1"))
        assertTrue(ids.contains("test-2"))
    }

    @Test
    fun `serialize and deserialize maintains data integrity`() {
        val original = BatteryTrigger(
            id = "test-id",
            percentage = 75,
            direction = Direction.DISCHARGING,
            actionType = ActionType.PRIORITY_NOTIFICATION,
            isEnabled = false,
            label = "Test Alarm"
        )

        repository.saveTrigger(original)

        val retrieved = repository.getAllTriggers()[0]

        assertEquals(original.id, retrieved.id)
        assertEquals(original.percentage, retrieved.percentage)
        assertEquals(original.direction, retrieved.direction)
        assertEquals(original.actionType, retrieved.actionType)
        assertEquals(original.isEnabled, retrieved.isEnabled)
        assertEquals(original.label, retrieved.label)
    }

    @Test
    fun `delete non-existent trigger does not crash`() {
        val trigger = BatteryTrigger(
            id = "test-1",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = "Test"
        )

        repository.saveTrigger(trigger)

        repository.deleteTrigger("non-existent-id")

        val triggers = repository.getAllTriggers()
        assertEquals(1, triggers.size)
        assertEquals("test-1", triggers[0].id)
    }

    @Test
    fun `updateTriggerEnabled on non-existent trigger does nothing`() {
        val trigger = BatteryTrigger(
            id = "test-1",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            isEnabled = true,
            label = "Test"
        )

        repository.saveTrigger(trigger)

        repository.updateTriggerEnabled("non-existent-id", false)

        val triggers = repository.getAllTriggers()
        assertEquals(1, triggers.size)
        assertTrue(triggers[0].isEnabled)
    }
}
