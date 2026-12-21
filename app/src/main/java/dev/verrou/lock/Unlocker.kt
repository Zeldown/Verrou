package dev.verrou.lock

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import dev.verrou.Verrou
import dev.verrou.data.JournalType
import dev.verrou.data.Lockout
import dev.verrou.security.LockoutPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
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
			questions.zip(answers).map { (question, answer) ->
				val normalized = this.verrou.secrets.normalizeAnswer(answer)
				val valid = this.verrou.hasher.verify(normalized, question.answer)
				normalized.fill(' ')
				valid
			}.all { it }
		}
	}

	private suspend fun attempt(packageName: String?, recovery: JournalType?, check: () -> Boolean): Result = this.verrou.attempts.withLock {
		val remaining = if (recovery == null) this.remaining() else 0L
		if (remaining > 0L) {
			return@withLock Result.LockedOut(remaining)
		}
		val key = recovery == JournalType.RECOVERY_KEY
		if (recovery != null && !key) {
			val capped = this.recoveryRemaining()
			if (capped > 0L) {
				return@withLock Result.LockedOut(capped)
			}
		}
		val boot = this.bootCount()
		val now = SystemClock.elapsedRealtime()
		val before = this.verrou.store.now()
		val updated = if (key) before else this.verrou.store.update { state ->
			if (recovery != null) {
				val recoveryFailures = state.recoveryFailures + 1
				val capped = this.verrou.lockout.recoveryCapped(recoveryFailures)
				state.copy(recoveryFailures = recoveryFailures, recoveryLockout = if (capped) Lockout(now + LockoutPolicy.RECOVERY_DELAY, boot, LockoutPolicy.RECOVERY_DELAY) else state.recoveryLockout)
			} else {
				val failures = state.failures + 1
				val delay = this.verrou.lockout.delayAfter(failures)
				state.copy(failures = failures, lockout = if (delay > 0L) Lockout(now + delay, boot, delay) else null)
			}
		}
		val charged = key || if (recovery != null) updated.recoveryFailures > before.recoveryFailures else updated.failures > before.failures
		if (!charged) {
			return@withLock Result.LockedOut(60_000L)
		}
		withContext(NonCancellable) {
			val valid = withContext(Dispatchers.Default) { check() }
			if (valid) {
				this@Unlocker.verrou.store.update { state ->
					if (recovery != null) {
						state.copy(failures = 0, lockout = null, recoveryFailures = 0, recoveryLockout = null, clockTampered = false, journal = this@Unlocker.verrou.journal.append(state.journal, recovery, null))
					} else {
						state.copy(failures = 0, lockout = null, clockTampered = false, recoveryFailures = if (state.recoveryLockout == null) 0 else state.recoveryFailures)
					}
				}
				return@withContext Result.Success
			}
			this@Unlocker.verrou.store.update { it.copy(journal = this@Unlocker.verrou.journal.append(it.journal, if (recovery != null) JournalType.RECOVERY_FAILED else JournalType.FAILED_ATTEMPTS, if (recovery != null) null else packageName)) }
			val wait = when {
				key -> 0L
				recovery != null -> updated.recoveryLockout?.takeIf { this@Unlocker.verrou.lockout.recoveryCapped(updated.recoveryFailures) }?.duration ?: 0L
				else -> updated.lockout?.duration ?: 0L
			}
			if (wait > 0L) Result.LockedOut(wait) else Result.Wrong
		}
	}

	public suspend fun recoveryRemaining(): Long {
		val state = this.verrou.store.now()
		val lockout = state.recoveryLockout
		if (lockout == null) {
			if (this.verrou.lockout.recoveryCapped(state.recoveryFailures)) {
				this.verrou.store.update { it.copy(recoveryFailures = 0) }
			}
			return 0L
		}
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
		this.verrou.store.update { it.copy(pin = record, failures = 0, lockout = null, clockTampered = false, journal = this.verrou.journal.append(it.journal, JournalType.PIN_CHANGED, null)) }
	}

	public suspend fun succeed(packageName: String?, recovery: JournalType? = null) {
		this.verrou.store.update { state ->
			val journal = if (recovery != null) this.verrou.journal.append(state.journal, recovery, packageName) else state.journal
			state.copy(journal = journal)
		}
		if (packageName != null) {
			this.verrou.sessions.authorize(packageName)
			val locked = this.verrou.store.now().locked
			this.verrou.catalog.hosts(packageName).filter { it !in locked }.forEach { this.verrou.sessions.authorize(it) }
		}
	}

	private fun bootCount(): Int = Settings.Global.getInt(this.context.contentResolver, Settings.Global.BOOT_COUNT, 0)

	public sealed interface Result {
		public data object Success : Result
		public data object Wrong : Result
		public data class LockedOut(public val remaining: Long) : Result
	}
}