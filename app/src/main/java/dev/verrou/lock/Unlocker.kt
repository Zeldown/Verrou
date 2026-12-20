package dev.verrou.lock

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import dev.verrou.Verrou
import dev.verrou.data.JournalType
import dev.verrou.data.Lockout
import dev.verrou.security.LockoutPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

public class Unlocker(private val context: Context, private val verrou: Verrou) {

	private val mutex: Mutex = Mutex()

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

	private suspend fun attempt(packageName: String?, recovery: JournalType?, check: () -> Boolean): Result = this.mutex.withLock {
		val remaining = this.remaining()
		if (remaining > 0L) {
			return@withLock Result.LockedOut(remaining)
		}
		if (recovery != null) {
			val capped = this.recoveryRemaining()
			if (capped > 0L) {
				return@withLock Result.LockedOut(capped)
			}
		}
		val valid = withContext(Dispatchers.Default) { check() }
		if (valid) {
			if (recovery != null) {
				this.verrou.store.update { it.copy(failures = 0, lockout = null, recoveryFailures = 0, recoveryLockout = null, journal = this.verrou.journal.append(it.journal, recovery, null)) }
			}
			return@withLock Result.Success
		}
		val boot = this.bootCount()
		val now = SystemClock.elapsedRealtime()
		val updated = this.verrou.store.update { state ->
			val failures = state.failures + 1
			val delay = this.verrou.lockout.delayAfter(failures)
			val recoveryFailures = if (recovery != null) state.recoveryFailures + 1 else state.recoveryFailures
			val recoveryLockout = if (recovery != null && this.verrou.lockout.recoveryCapped(recoveryFailures)) Lockout(now + LockoutPolicy.RECOVERY_DELAY, boot, LockoutPolicy.RECOVERY_DELAY) else state.recoveryLockout
			state.copy(
				failures = failures,
				lockout = if (delay > 0L) Lockout(now + delay, boot, delay) else null,
				recoveryFailures = recoveryFailures,
				recoveryLockout = recoveryLockout,
				journal = this.verrou.journal.append(state.journal, JournalType.FAILED_ATTEMPTS, packageName),
			)
		}
		if (recovery == null && this.verrou.lockout.requiresRecovery(updated.failures)) {
			return@withLock Result.RecoveryRequired
		}
		val wait = maxOf(updated.lockout?.duration ?: 0L, if (recovery != null) updated.recoveryLockout?.takeIf { this.verrou.lockout.recoveryCapped(updated.recoveryFailures) }?.duration ?: 0L else 0L)
		if (wait > 0L) Result.LockedOut(wait) else Result.Wrong
	}

	private suspend fun recoveryRemaining(): Long {
		val state = this.verrou.store.now()
		val lockout = state.recoveryLockout ?: return 0L
		val now = SystemClock.elapsedRealtime()
		val boot = this.bootCount()
		if (lockout.bootCount != boot) {
			this.verrou.store.update { it.copy(recoveryLockout = this.verrou.lockout.restart(lockout, now, boot)) }
		}
		val remaining = this.verrou.lockout.remaining(lockout, now, boot)
		if (remaining == 0L && this.verrou.lockout.recoveryCapped(state.recoveryFailures)) {
			this.verrou.store.update { it.copy(recoveryFailures = 0, recoveryLockout = null) }
		}
		return remaining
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