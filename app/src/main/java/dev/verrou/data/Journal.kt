package dev.verrou.data

public class Journal(private val store: StateStore) {

	public fun record(type: JournalType, packageName: String? = null) {
		this.store.launchUpdate { state -> state.copy(journal = this.append(state.journal, type, packageName)) }
	}

	public fun append(journal: List<JournalEntry>, type: JournalType, packageName: String?): List<JournalEntry> {
		val now = System.currentTimeMillis()
		val last = journal.lastOrNull()
		if (type == JournalType.FAILED_ATTEMPTS && last != null && last.type == type && last.packageName == packageName && now - last.time in 0L..<600_000L) {
			return journal.dropLast(1) + last.copy(time = now, count = last.count + 1)
		}
		return (journal + JournalEntry(now, type, packageName)).takeLast(500)
	}
}