package dev.verrou.security

import dev.verrou.data.Lockout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

public class LockoutPolicyTest {

	private val policy: LockoutPolicy = LockoutPolicy()

	@Test
	public fun fourAttemptsAreFree() {
		for (failures in 0..4) {
			assertEquals(0L, this.policy.delayAfter(failures))
		}
	}

	@Test
	public fun delaysGrowThenCap() {
		assertEquals(60_000L, this.policy.delayAfter(5))
		assertEquals(300_000L, this.policy.delayAfter(6))
		assertEquals(900_000L, this.policy.delayAfter(7))
		assertEquals(1_800_000L, this.policy.delayAfter(8))
		assertEquals(3_600_000L, this.policy.delayAfter(9))
		assertEquals(3_600_000L, this.policy.delayAfter(19))
	}

	@Test
	public fun delayStaysAtOneHourAfterManyFailures() {
		assertEquals(3_600_000L, this.policy.delayAfter(20))
		assertEquals(3_600_000L, this.policy.delayAfter(500))
	}

	@Test
	public fun freezingKeepsOnlyTheTimeLeft() {
		val lockout = Lockout(100_000L, 3, 60_000L)
		assertEquals(Lockout(100_000L, 3, 30_000L), this.policy.freeze(lockout, 70_000L, 3))
		assertNull(this.policy.freeze(lockout, 120_000L, 3))
		assertEquals(lockout, this.policy.freeze(lockout, 70_000L, 4))
	}

	@Test
	public fun recoveryIsCappedAfterTenAttempts() {
		assertFalse(this.policy.recoveryCapped(9))
		assertTrue(this.policy.recoveryCapped(10))
		assertEquals(86_400_000L, LockoutPolicy.RECOVERY_DELAY)
	}

	@Test
	public fun remainingCountsDownOnSameBoot() {
		val lockout = Lockout(10_000L, 3, 60_000L)
		assertEquals(4_000L, this.policy.remaining(lockout, 6_000L, 3))
		assertEquals(0L, this.policy.remaining(lockout, 12_000L, 3))
	}

	@Test
	public fun rebootRestartsTheFullDelay() {
		val lockout = Lockout(10_000L, 3, 60_000L)
		assertEquals(60_000L, this.policy.remaining(lockout, 500L, 4))
		assertEquals(Lockout(60_500L, 4, 60_000L), this.policy.restart(lockout, 500L, 4))
	}
}