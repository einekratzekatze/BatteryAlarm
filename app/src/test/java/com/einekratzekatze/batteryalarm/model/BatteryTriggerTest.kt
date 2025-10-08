package com.einekratzekatze.batteryalarm.model

import org.junit.Assert.*
import org.junit.Test

class BatteryTriggerTest {

    @Test
    fun `create valid trigger with all fields`() {
        val trigger = BatteryTrigger(
            id = "test-id",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            isEnabled = true,
            label = "Test Alarm"
        )

        assertEquals("test-id", trigger.id)
        assertEquals(80, trigger.percentage)
        assertEquals(Direction.CHARGING, trigger.direction)
        assertEquals(ActionType.ALERT, trigger.actionType)
        assertTrue(trigger.isEnabled)
        assertEquals("Test Alarm", trigger.label)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `throw exception when percentage is below 0`() {
        BatteryTrigger(
            percentage = -1,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = "Test"
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `throw exception when percentage is above 100`() {
        BatteryTrigger(
            percentage = 101,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = "Test"
        )
    }

    @Test
    fun `accept percentage at boundary 0`() {
        val trigger = BatteryTrigger(
            percentage = 0,
            direction = Direction.DISCHARGING,
            actionType = ActionType.NOTIFICATION,
            label = "Low Battery"
        )
        assertEquals(0, trigger.percentage)
    }

    @Test
    fun `accept percentage at boundary 100`() {
        val trigger = BatteryTrigger(
            percentage = 100,
            direction = Direction.CHARGING,
            actionType = ActionType.NOTIFICATION,
            label = "Full Battery"
        )
        assertEquals(100, trigger.percentage)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `throw exception when label is blank`() {
        BatteryTrigger(
            percentage = 50,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = "   "
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `throw exception when label is empty string`() {
        BatteryTrigger(
            percentage = 50,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = ""
        )
    }

    @Test
    fun `generate unique id by default`() {
        val trigger1 = BatteryTrigger(
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = "Alarm 1"
        )

        val trigger2 = BatteryTrigger(
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = "Alarm 2"
        )

        assertNotEquals(trigger1.id, trigger2.id)
        assertTrue(trigger1.id.isNotEmpty())
        assertTrue(trigger2.id.isNotEmpty())
    }

    @Test
    fun `isEnabled defaults to true`() {
        val trigger = BatteryTrigger(
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = "Test"
        )

        assertTrue(trigger.isEnabled)
    }

    @Test
    fun `copy creates new instance with modified fields`() {
        val original = BatteryTrigger(
            id = "original-id",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            isEnabled = true,
            label = "Original"
        )

        val modified = original.copy(
            percentage = 20,
            isEnabled = false,
            label = "Modified"
        )

        assertEquals("original-id", modified.id)
        assertEquals(20, modified.percentage)
        assertEquals(Direction.CHARGING, modified.direction)
        assertEquals(ActionType.ALERT, modified.actionType)
        assertFalse(modified.isEnabled)
        assertEquals("Modified", modified.label)

        // Original unchanged
        assertEquals(80, original.percentage)
        assertTrue(original.isEnabled)
        assertEquals("Original", original.label)
    }

    @Test
    fun `equals returns true for same data`() {
        val trigger1 = BatteryTrigger(
            id = "same-id",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            isEnabled = true,
            label = "Test"
        )

        val trigger2 = BatteryTrigger(
            id = "same-id",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            isEnabled = true,
            label = "Test"
        )

        assertEquals(trigger1, trigger2)
        assertEquals(trigger1.hashCode(), trigger2.hashCode())
    }

    @Test
    fun `equals returns false for different id`() {
        val trigger1 = BatteryTrigger(
            id = "id-1",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            isEnabled = true,
            label = "Test"
        )

        val trigger2 = BatteryTrigger(
            id = "id-2",
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            isEnabled = true,
            label = "Test"
        )

        assertNotEquals(trigger1, trigger2)
    }

    @Test
    fun `test all direction enum values`() {
        val charging = BatteryTrigger(
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = "Charging"
        )

        val discharging = BatteryTrigger(
            percentage = 20,
            direction = Direction.DISCHARGING,
            actionType = ActionType.ALERT,
            label = "Discharging"
        )

        assertEquals(Direction.CHARGING, charging.direction)
        assertEquals(Direction.DISCHARGING, discharging.direction)
    }

    @Test
    fun `test all action type enum values`() {
        val notification = BatteryTrigger(
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.NOTIFICATION,
            label = "Notification"
        )

        val priority = BatteryTrigger(
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.PRIORITY_NOTIFICATION,
            label = "Priority"
        )

        val alarm = BatteryTrigger(
            percentage = 80,
            direction = Direction.CHARGING,
            actionType = ActionType.ALERT,
            label = "Alarm"
        )

        assertEquals(ActionType.NOTIFICATION, notification.actionType)
        assertEquals(ActionType.PRIORITY_NOTIFICATION, priority.actionType)
        assertEquals(ActionType.ALERT, alarm.actionType)
    }
}
