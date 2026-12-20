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
		if (this.verrou.lockout.requiresDeviceCredential(state.failures)) {
			return Result.DeviceCredentialRequired
		}
		val remaining = this.remaining()
		if (remaining > 0L) {
			return Result.LockedOut(remaining)
		}
		val valid = withContext(Dispatchers.Default) { this@Unlocker.verrou.hasher.verify(pin, record) }
		pin.fill(' ')
		if (valid) {
			this.succeed(packageName)
			return Result.Success
		}
		val failures = state.failures + 1
		val delay = this.verrou.lockout.delayAfter(failures)
		val lockout = if (delay > 0L) Lockout(SystemClock.elapsedRealtime() + delay, this.bootCount(), delay) else null
		this.verrou.store.update { it.copy(failures = failures, lockout = lockout, journal = this.verrou.journal.append(it.journal, JournalType.FAILED_ATTEMPTS, packageName)) }
		if (this.verrou.lockout.requiresDeviceCredential(failures)) {
			return Result.DeviceCredentialRequired
		}
		return if (delay > 0L) Result.LockedOut(delay) else Result.Wrong
	}

	public suspend fun succeed(packageName: String?, deviceCredential: Boolean = false) {
		this.verrou.store.update { state ->
			val journal = if (deviceCredential) this.verrou.journal.append(state.journal, JournalType.DEVICE_CREDENTIAL, packageName) else state.journal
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
		public data object DeviceCredentialRequired : Result
		public data class LockedOut(public val remaining: Long) : Result
	}
}