package dev.verrou.data

public class Journal(private val store: StateStore) {

	public fun record(type: JournalType, packageName: String? = null) {
		this.store.launchUpdate { state -> state.copy(journal = this.append(state.journal, type, packageName)) }
	}

	public fun append(journal: List<JournalEntry>, type: JournalType, packageName: String?): List<JournalEntry> {
		val now = System.currentTimeMillis()
		val kept = journal.filter { now - it.time < 30L * 24L * 3_600_000L }
		val last = kept.lastOrNull()
		if (type == JournalType.FAILED_ATTEMPTS && last != null && last.type == type && last.packageName == packageName && now - last.time < 600_000L) {
			return kept.dropLast(1) + last.copy(time = now, count = last.count + 1)
		}
		return (kept + JournalEntry(now, type, packageName)).takeLast(500)
	}
}