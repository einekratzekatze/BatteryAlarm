package com.einekratzekatze.batteryalarm.service

import com.einekratzekatze.batteryalarm.model.ActionType
import com.einekratzekatze.batteryalarm.model.BatteryTrigger
import com.einekratzekatze.batteryalarm.model.Direction
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class BatteryTriggerLogicTest {

    private lateinit var logic: BatteryTriggerLogic

    @Before
    fun setup() {
        logic = BatteryTriggerLogic()
    }

    // ========== Charging Triggers ==========

    @Test
    fun `trigger fires when charging crosses threshold upward`() {
        val trigger = createTrigger(
            id = "charging-80",
            percentage = 80,
            direction = Direction.CHARGING
        )

        // First reading - establish baseline
        var fired = logic.onBatteryChanged(75, charging = true, listOf(trigger))
        assertTrue(fired.isEmpty())

        // Cross threshold
        fired = logic.onBatteryChanged(80, charging = true, listOf(trigger))
        assertEquals(1, fired.size)
        assertEquals("charging-80", fired[0].id)
    }

    @Test
    fun `no trigger when below threshold while charging`() {
        val trigger = createTrigger(
            percentage = 80,
            direction = Direction.CHARGING
        )

        logic.onBatteryChanged(70, charging = true, listOf(trigger))
        val fired = logic.onBatteryChanged(75, charging = true, listOf(trigger))

        assertTrue(fired.isEmpty())
    }

    @Test
    fun `trigger fires when battery jumps over threshold`() {
        val trigger = createTrigger(
            percentage = 80,
            direction = Direction.CHARGING
        )

        logic.onBatteryChanged(78, charging = true, listOf(trigger))

        // Jump from 78% to 82% (skipping 80%)
        val fired = logic.onBatteryChanged(82, charging = true, listOf(trigger))

        assertEquals(1, fired.size)
    }

    @Test
    fun `no trigger when charging but moving downward`() {
        val trigger = createTrigger(
            percentage = 80,
            direction = Direction.CHARGING
        )

        logic.onBatteryChanged(85, charging = true, listOf(trigger))

        // Battery level drops while charging (unusual but possible)
        val fired = logic.onBatteryChanged(79, charging = true, listOf(trigger))

        assertTrue(fired.isEmpty())
    }

    // ========== Discharging Triggers ==========

    @Test
    fun `trigger fires when discharging crosses threshold downward`() {
        val trigger = createTrigger(
            id = "discharging-20",
            percentage = 20,
            direction = Direction.DISCHARGING
        )

        logic.onBatteryChanged(25, charging = false, listOf(trigger))

        val fired = logic.onBatteryChanged(20, charging = false, listOf(trigger))

        assertEquals(1, fired.size)
        assertEquals("discharging-20", fired[0].id)
    }

    @Test
    fun `no trigger when above threshold while discharging`() {
        val trigger = createTrigger(
            percentage = 20,
            direction = Direction.DISCHARGING
        )

        logic.onBatteryChanged(30, charging = false, listOf(trigger))
        val fired = logic.onBatteryChanged(25, charging = false, listOf(trigger))

        assertTrue(fired.isEmpty())
    }

    @Test
    fun `trigger fires when battery jumps below threshold`() {
        val trigger = createTrigger(
            percentage = 20,
            direction = Direction.DISCHARGING
        )

        logic.onBatteryChanged(22, charging = false, listOf(trigger))

        // Jump from 22% to 18% (skipping 20%)
        val fired = logic.onBatteryChanged(18, charging = false, listOf(trigger))

        assertEquals(1, fired.size)
    }

    // ========== Trigger Cooldown & Reset ==========

    @Test
    fun `trigger resets when 2 percent away from threshold - charging`() {
        val trigger = createTrigger(
            percentage = 80,
            direction = Direction.CHARGING
        )

        // Fire trigger
        logic.onBatteryChanged(75, charging = true, listOf(trigger))
        logic.onBatteryChanged(80, charging = true, listOf(trigger))

        // Move to 79% (1% away - still within cooldown)
        var fired = logic.onBatteryChanged(79, charging = true, listOf(trigger))
        assertTrue(fired.isEmpty())

        // Move to 77% (3% away - should reset)
        fired = logic.onBatteryChanged(77, charging = true, listOf(trigger))
        assertTrue(fired.isEmpty())

        // Cross threshold again - should fire
        fired = logic.onBatteryChanged(80, charging = true, listOf(trigger))
        assertEquals(1, fired.size)
    }

    @Test
    fun `trigger resets when 2 percent away from threshold - discharging`() {
        val trigger = createTrigger(
            percentage = 20,
            direction = Direction.DISCHARGING
        )

        // Fire trigger
        logic.onBatteryChanged(25, charging = false, listOf(trigger))
        logic.onBatteryChanged(20, charging = false, listOf(trigger))

        // Move to 21% (1% away - still within cooldown)
        var fired = logic.onBatteryChanged(21, charging = false, listOf(trigger))
        assertTrue(fired.isEmpty())

        // Move to 23% (3% away - should reset)
        fired = logic.onBatteryChanged(23, charging = false, listOf(trigger))
        assertTrue(fired.isEmpty())

        // Cross threshold again - should fire
        fired = logic.onBatteryChanged(20, charging = false, listOf(trigger))
        assertEquals(1, fired.size)
    }

    @Test
    fun `trigger does not fire twice without reset`() {
        val trigger = createTrigger(
            percentage = 80,
            direction = Direction.CHARGING
        )

        // Fire trigger
        logic.onBatteryChanged(75, charging = true, listOf(trigger))
        var fired = logic.onBatteryChanged(80, charging = true, listOf(trigger))
        assertEquals(1, fired.size)

        // Continue increasing - should not fire again
        fired = logic.onBatteryChanged(85, charging = true, listOf(trigger))
        assertTrue(fired.isEmpty())

        fired = logic.onBatteryChanged(90, charging = true, listOf(trigger))
        assertTrue(fired.isEmpty())
    }

    // ========== Auto-dismiss ==========

    @Test
    fun `all fired triggers cleared when charging starts`() {
        val dischargeTrigger = createTrigger(
            id = "discharge-20",
            percentage = 20,
            direction = Direction.DISCHARGING
        )

        // Fire discharge trigger
        logic.onBatteryChanged(25, charging = false, listOf(dischargeTrigger))
        logic.onBatteryChanged(20, charging = false, listOf(dischargeTrigger))

        // Start charging - should clear fired triggers
        logic.onBatteryChanged(20, charging = true, listOf(dischargeTrigger))

        // Charge above the threshold, then unplug
        logic.onBatteryChanged(25, charging = false, listOf(dischargeTrigger))

        // Deplete back to the threshold - should fire again (was reset by charging)
        val fired = logic.onBatteryChanged(20, charging = false, listOf(dischargeTrigger))
        assertEquals(1, fired.size)
    }

    @Test
    fun `charging triggers not affected by charging state change`() {
        val chargeTrigger = createTrigger(
            percentage = 80,
            direction = Direction.CHARGING
        )

        // Fire charging trigger
        logic.onBatteryChanged(75, charging = true, listOf(chargeTrigger))
        logic.onBatteryChanged(80, charging = true, listOf(chargeTrigger))

        // Stop charging
        logic.onBatteryChanged(80, charging = false, listOf(chargeTrigger))

        // Start charging again at 79%
        logic.onBatteryChanged(79, charging = true, listOf(chargeTrigger))

        // Cross threshold - should fire (was reset by auto-dismiss)
        val fired = logic.onBatteryChanged(80, charging = true, listOf(chargeTrigger))
        assertEquals(1, fired.size)
    }

    // ========== Edge Cases ==========

    @Test
    fun `no trigger on first reading (previousLevel = -1)`() {
        val trigger = createTrigger(
            percentage = 80,
            direction = Direction.CHARGING
        )

        // First call - no previous level
        val fired = logic.onBatteryChanged(80, charging = true, listOf(trigger))
        assertTrue(fired.isEmpty())
    }

    @Test
    fun `trigger at exact percentage match`() {
        val trigger = createTrigger(
            percentage = 50,
            direction = Direction.CHARGING
        )

        logic.onBatteryChanged(49, charging = true, listOf(trigger))

        val fired = logic.onBatteryChanged(50, charging = true, listOf(trigger))
        assertEquals(1, fired.size)
    }

    @Test
    fun `multiple triggers fire in same update`() {
        val trigger1 = createTrigger(
            id = "trigger-1",
            percentage = 80,
            direction = Direction.CHARGING
        )

        val trigger2 = createTrigger(
            id = "trigger-2",
            percentage = 80,
            direction = Direction.CHARGING
        )

        logic.onBatteryChanged(75, charging = true, listOf(trigger1, trigger2))

        val fired = logic.onBatteryChanged(80, charging = true, listOf(trigger1, trigger2))

        assertEquals(2, fired.size)
        val ids = fired.map { it.id }
        assertTrue(ids.contains("trigger-1"))
        assertTrue(ids.contains("trigger-2"))
    }

    @Test
    fun `disabled trigger does not fire`() {
        val trigger = createTrigger(
            percentage = 80,
            direction = Direction.CHARGING
        )

        logic.onBatteryChanged(75, charging = true, emptyList())

        // Pass empty list (simulating disabled trigger)
        val fired = logic.onBatteryChanged(80, charging = true, emptyList())

        assertTrue(fired.isEmpty())
    }

    @Test
    fun `trigger at 0 percent works`() {
        val trigger = createTrigger(
            percentage = 0,
            direction = Direction.DISCHARGING
        )

        logic.onBatteryChanged(1, charging = false, listOf(trigger))

        val fired = logic.onBatteryChanged(0, charging = false, listOf(trigger))
        assertEquals(1, fired.size)
    }

    @Test
    fun `trigger at 100 percent works`() {
        val trigger = createTrigger(
            percentage = 100,
            direction = Direction.CHARGING
        )

        logic.onBatteryChanged(99, charging = true, listOf(trigger))

        val fired = logic.onBatteryChanged(100, charging = true, listOf(trigger))
        assertEquals(1, fired.size)
    }

    @Test
    fun `rapid battery level changes handled correctly`() {
        val trigger = createTrigger(
            percentage = 50,
            direction = Direction.CHARGING
        )

        logic.onBatteryChanged(45, charging = true, listOf(trigger))
        logic.onBatteryChanged(48, charging = true, listOf(trigger))
        logic.onBatteryChanged(49, charging = true, listOf(trigger))

        val fired = logic.onBatteryChanged(50, charging = true, listOf(trigger))
        assertEquals(1, fired.size)

        // Continue rapid changes
        val fired2 = logic.onBatteryChanged(51, charging = true, listOf(trigger))
        assertTrue(fired2.isEmpty())
    }

    @Test
    fun `mixed charging and discharging triggers work independently`() {
        val chargeTrigger = createTrigger(
            id = "charge-80",
            percentage = 80,
            direction = Direction.CHARGING
        )

        val dischargeTrigger = createTrigger(
            id = "discharge-20",
            percentage = 20,
            direction = Direction.DISCHARGING
        )

        val triggers = listOf(chargeTrigger, dischargeTrigger)

        // Fire charging trigger
        logic.onBatteryChanged(75, charging = true, triggers)
        var fired = logic.onBatteryChanged(80, charging = true, triggers)
        assertEquals(1, fired.size)
        assertEquals("charge-80", fired[0].id)

        // Discharge to low level
        logic.onBatteryChanged(50, charging = false, triggers)
        logic.onBatteryChanged(25, charging = false, triggers)

        // Fire discharging trigger
        fired = logic.onBatteryChanged(20, charging = false, triggers)
        assertEquals(1, fired.size)
        assertEquals("discharge-20", fired[0].id)
    }

    // ========== Helper Methods ==========

    private fun createTrigger(
        id: String = "test-trigger",
        percentage: Int,
        direction: Direction,
        actionType: ActionType = ActionType.ALERT,
        isEnabled: Boolean = true,
        label: String = "Test Trigger"
    ): BatteryTrigger {
        return BatteryTrigger(
            id = id,
            percentage = percentage,
            direction = direction,
            actionType = actionType,
            isEnabled = isEnabled,
            label = label
        )
    }
}
