package dev.verrou.data

public class Journal(private val store: StateStore) {

	private val minor: Set<JournalType> = setOf(JournalType.APP_LOCKED, JournalType.APP_UNLOCKED, JournalType.NEW_APP)

	public fun record(type: JournalType, packageName: String? = null) {
		this.store.launchUpdate { state -> state.copy(journal = this.append(state.journal, type, packageName)) }
	}

	public fun append(journal: List<JournalEntry>, type: JournalType, packageName: String?, time: Long = System.currentTimeMillis()): List<JournalEntry> {
		val now = time
		val last = journal.lastOrNull()
		if (type == JournalType.FAILED_ATTEMPTS && last != null && last.type == type && last.packageName == packageName && now - last.time in 0L..<600_000L) {
			return journal.dropLast(1) + last.copy(time = now, count = last.count + 1)
		}
		if (type != JournalType.FAILED_ATTEMPTS) {
			val index = journal.indices.reversed().take(2).firstOrNull { journal[it].type == type && journal[it].packageName == packageName && now - journal[it].time in 0L..<600_000L }
			if (index != null) {
				val merged = journal[index].copy(time = now, count = journal[index].count + 1)
				return journal.filterIndexed { position, _ -> position != index } + merged
			}
		}
		return this.trim(journal + JournalEntry(now, type, packageName))
	}

	public fun audit(before: VerrouState, after: VerrouState): List<JournalEntry> {
		if (!before.onboarded) {
			return after.journal
		}
		var journal = after.journal
		if (after.relock != before.relock) {
			journal = this.append(journal, JournalType.RELOCK_CHANGED, null)
		}
		if (before.lockRecents && !after.lockRecents) {
			journal = this.append(journal, JournalType.RECENTS_OFF, null)
		}
		for (packageName in before.schedules.keys + after.schedules.keys) {
			if (before.schedules[packageName] != after.schedules[packageName]) {
				journal = this.append(journal, JournalType.SCHEDULE_CHANGED, packageName)
			}
		}
		for (packageName in before.hiddenNotifications - after.hiddenNotifications) {
			if (packageName in after.locked) {
				journal = this.append(journal, JournalType.NOTIFICATIONS_SHOWN, packageName)
			}
		}
		if (after.recovery != before.recovery) {
			journal = this.append(journal, JournalType.RECOVERY_CHANGED, null)
		}
		return journal
	}

	private fun trim(journal: List<JournalEntry>): List<JournalEntry> {
		if (journal.size <= 500) {
			return journal
		}
		val excess = journal.size - 500
		val removable = journal.withIndex().filter { it.value.type in this.minor }.take(excess).mapTo(HashSet()) { it.index }
		return journal.filterIndexed { index, _ -> index !in removable }.takeLast(500)
	}


}