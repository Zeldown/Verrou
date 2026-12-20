package dev.verrou.security

import dev.verrou.data.Lockout

public class LockoutPolicy {

	public fun delayAfter(failures: Int): Long {
		if (failures < 5) {
			return 0L
		}
		val minutes = longArrayOf(1L, 5L, 15L, 30L, 60L)
		return minutes[minOf(failures - 5, minutes.size - 1)] * 60_000L
	}

	public fun recoveryCapped(failures: Int): Boolean = failures >= 10

	public fun remaining(lockout: Lockout?, now: Long, bootCount: Int): Long {
		if (lockout == null) {
			return 0L
		}
		if (lockout.bootCount != bootCount) {
			return lockout.duration
		}
		return maxOf(0L, lockout.until - now)
	}

	public fun restart(lockout: Lockout, now: Long, bootCount: Int): Lockout = Lockout(now + lockout.duration, bootCount, lockout.duration)

	public fun freeze(lockout: Lockout?, now: Long, bootCount: Int): Lockout? {
		if (lockout == null || lockout.bootCount != bootCount) {
			return lockout
		}
		val left = lockout.until - now
		return if (left > 0L) Lockout(lockout.until, bootCount, left) else null
	}

	public companion object {
		public const val RECOVERY_DELAY: Long = 86_400_000L
	}
}