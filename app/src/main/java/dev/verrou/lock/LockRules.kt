package dev.verrou.lock

import dev.verrou.data.Schedule
import dev.verrou.data.VerrouState
import java.time.LocalDateTime

public class LockRules {

	public fun isProtected(packageName: String, state: VerrouState, now: LocalDateTime): Boolean {
		if (packageName !in state.locked) {
			return false
		}
		val schedules = state.schedules[packageName].orEmpty()
		if (schedules.isEmpty() || state.clockTampered) {
			return true
		}
		return schedules.any { this.covers(it, now) }
	}

	public fun covers(schedule: Schedule, now: LocalDateTime): Boolean {
		val minute = now.hour * 60 + now.minute
		val day = now.dayOfWeek.value - 1
		val previous = (day + 6) % 7
		if (schedule.start == schedule.end) {
			return this.hasDay(schedule, day)
		}
		if (schedule.start < schedule.end) {
			return this.hasDay(schedule, day) && minute >= schedule.start && minute < schedule.end
		}
		return (this.hasDay(schedule, day) && minute >= schedule.start) || (this.hasDay(schedule, previous) && minute < schedule.end)
	}

	private fun hasDay(schedule: Schedule, day: Int): Boolean = schedule.days and (1 shl day) != 0
}