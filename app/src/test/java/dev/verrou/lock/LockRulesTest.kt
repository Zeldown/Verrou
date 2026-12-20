package dev.verrou.lock

import dev.verrou.data.Schedule
import dev.verrou.data.VerrouState
import java.time.LocalDateTime
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public class LockRulesTest {

	private val rules: LockRules = LockRules()

	private val weekdays: Schedule = Schedule(8 * 60, 18 * 60, 0b0011111)

	private val night: Schedule = Schedule(21 * 60, 7 * 60, 0b0000001)

	@Test
	public fun unlockedAppIsNeverProtected() {
		assertFalse(this.rules.isProtected("a", VerrouState(), LocalDateTime.of(2026, 12, 21, 10, 0)))
	}

	@Test
	public fun lockedAppWithoutScheduleIsAlwaysProtected() {
		assertTrue(this.rules.isProtected("a", VerrouState(locked = setOf("a")), LocalDateTime.of(2026, 12, 20, 3, 0)))
	}

	@Test
	public fun scheduleCoversItsRangeOnly() {
		assertTrue(this.rules.covers(this.weekdays, LocalDateTime.of(2026, 12, 21, 8, 0)))
		assertTrue(this.rules.covers(this.weekdays, LocalDateTime.of(2026, 12, 21, 17, 59)))
		assertFalse(this.rules.covers(this.weekdays, LocalDateTime.of(2026, 12, 21, 18, 0)))
		assertFalse(this.rules.covers(this.weekdays, LocalDateTime.of(2026, 12, 19, 10, 0)))
	}

	@Test
	public fun overnightRangeContinuesOnTheNextDay() {
		assertTrue(this.rules.covers(this.night, LocalDateTime.of(2026, 12, 21, 22, 0)))
		assertTrue(this.rules.covers(this.night, LocalDateTime.of(2026, 12, 22, 6, 30)))
		assertFalse(this.rules.covers(this.night, LocalDateTime.of(2026, 12, 22, 22, 0)))
	}

	@Test
	public fun changedClockKeepsScheduledAppsLocked() {
		val state = VerrouState(locked = setOf("a"), schedules = mapOf("a" to listOf(this.weekdays)), clockTampered = true)
		assertTrue(this.rules.isProtected("a", state, LocalDateTime.of(2026, 12, 19, 10, 0)))
		assertFalse(this.rules.isProtected("a", state.copy(clockTampered = false), LocalDateTime.of(2026, 12, 19, 10, 0)))
	}
}