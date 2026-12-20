package dev.verrou.lock

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import dev.verrou.Verrou
import dev.verrou.data.JournalType
import dev.verrou.data.Lockout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

public class Unlocker(private val context: Context, private val verrou: Verrou) {

	public suspend fun remaining(): Long {
		val state = this.verrou.store.now()
		val lockout = state.lockout ?: return 0L
		val now = SystemClock.elapsedRealtime()
		val boot = this.bootCount()
		if (lockout.bootCount != boot) {
			this.verrou.store.update { it.copy(lockout = this.verrou.lockout.restart(lockout, now, boot)) }
		}
		return this.verrou.lockout.remaining(lockout, now, boot)
	}

	public suspend fun submit(pin: CharArray, packageName: String?): Result {
		val state = this.verrou.store.now()
		val record = state.pin ?: return Result.Success
		if (this.verrou.lockout.requiresRecovery(state.failures)) {
			return Result.RecoveryRequired
		}
		val result = this.attempt(packageName, null) { this.verrou.hasher.verify(pin, record) }
		pin.fill(' ')
		if (result == Result.Success) {
			this.succeed(packageName)
		}
		return result
	}

	public suspend fun recoverWithKey(input: String): Result {
		val record = this.verrou.store.now().recovery?.key ?: return Result.Wrong
		val key = this.verrou.secrets.normalizeKey(input)
		val result = this.attempt(null, JournalType.RECOVERY_KEY) { this.verrou.hasher.verify(key, record) }
		key.fill(' ')
		return result
	}

	public suspend fun recoverWithAnswers(answers: List<String>): Result {
		val questions = this.verrou.store.now().recovery?.questions.orEmpty()
		if (questions.isEmpty() || questions.size != answers.size) {
			return Result.Wrong
		}
		return this.attempt(null, JournalType.RECOVERY_QUESTIONS) {
			questions.zip(answers).all { (question, answer) ->
				val normalized = this.verrou.secrets.normalizeAnswer(answer)
				val valid = this.verrou.hasher.verify(normalized, question.answer)
				normalized.fill(' ')
				valid
			}
		}
	}

	private suspend fun attempt(packageName: String?, recovery: JournalType?, check: () -> Boolean): Result {
		val remaining = this.remaining()
		if (remaining > 0L) {
			return Result.LockedOut(remaining)
		}
		val valid = withContext(Dispatchers.Default) { check() }
		if (valid) {
			if (recovery != null) {
				this.verrou.store.update { it.copy(failures = 0, lockout = null, journal = this.verrou.journal.append(it.journal, recovery, null)) }
			}
			return Result.Success
		}
		val state = this.verrou.store.now()
		val failures = state.failures + 1
		val delay = this.verrou.lockout.delayAfter(failures)
		val lockout = if (delay > 0L) Lockout(SystemClock.elapsedRealtime() + delay, this.bootCount(), delay) else null
		this.verrou.store.update { it.copy(failures = failures, lockout = lockout, journal = this.verrou.journal.append(it.journal, JournalType.FAILED_ATTEMPTS, packageName)) }
		if (recovery == null && this.verrou.lockout.requiresRecovery(failures)) {
			return Result.RecoveryRequired
		}
		return if (delay > 0L) Result.LockedOut(delay) else Result.Wrong
	}

	public suspend fun replacePin(pin: CharArray) {
		val record = withContext(Dispatchers.Default) { this@Unlocker.verrou.hasher.create(pin) }
		pin.fill(' ')
		this.verrou.store.update { it.copy(pin = record, failures = 0, lockout = null, journal = this.verrou.journal.append(it.journal, JournalType.PIN_CHANGED, null)) }
	}

	public suspend fun succeed(packageName: String?, recovery: JournalType? = null) {
		this.verrou.store.update { state ->
			val journal = if (recovery != null) this.verrou.journal.append(state.journal, recovery, packageName) else state.journal
			state.copy(failures = 0, lockout = null, clockTampered = false, journal = journal)
		}
		if (packageName != null) {
			this.verrou.sessions.authorize(packageName)
		}
	}

	private fun bootCount(): Int = Settings.Global.getInt(this.context.contentResolver, Settings.Global.BOOT_COUNT, 0)

	public sealed interface Result {
		public data object Success : Result
		public data object Wrong : Result
		public data object RecoveryRequired : Result
		public data class LockedOut(public val remaining: Long) : Result
	}
}