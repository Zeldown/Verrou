package dev.verrou.lock

import dev.verrou.data.RelockMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

public class SessionsTest {

	private var now: Long = 0L

	private val sessions: Sessions = Sessions { this.now }

	@Test
	public fun leavingRelocksImmediately() {
		this.sessions.authorize("a")
		this.now = 5_000L
		this.sessions.left("a", RelockMode.LEAVE)
		assertFalse(this.sessions.isOpen("a", RelockMode.LEAVE))
	}

	@Test
	public fun leavingRightAfterUnlockIsDeferred() {
		this.sessions.authorize("a")
		this.now = 500L
		assertFalse(this.sessions.left("a", RelockMode.LEAVE))
		assertTrue(this.sessions.isOpen("a", RelockMode.LEAVE))
		this.now = 2_000L
		assertTrue(this.sessions.left("a", RelockMode.LEAVE))
		assertFalse(this.sessions.isOpen("a", RelockMode.LEAVE))
	}

	@Test
	public fun relockingNotifiesListeners() {
		val closed = ArrayList<String>()
		this.sessions.onClose { closed += it }
		this.sessions.authorize("a")
		this.sessions.closeAll()
		assertEquals(listOf("a"), closed)
	}

	@Test
	public fun delayedModesKeepTheAppOpenUntilTheDelay() {
		this.sessions.authorize("a")
		this.now = 5_000L
		this.sessions.left("a", RelockMode.ONE_MINUTE)
		this.now = 30_000L
		assertTrue(this.sessions.isOpen("a", RelockMode.ONE_MINUTE))
		this.sessions.left("a", RelockMode.ONE_MINUTE)
		this.now = 200_000L
		assertFalse(this.sessions.isOpen("a", RelockMode.ONE_MINUTE))
	}

	@Test
	public fun checkingDoesNotExtendTheDelay() {
		this.sessions.authorize("a")
		this.now = 5_000L
		this.sessions.left("a", RelockMode.ONE_MINUTE)
		this.now = 30_000L
		assertTrue(this.sessions.isOpen("a", RelockMode.ONE_MINUTE))
		this.now = 70_000L
		assertFalse(this.sessions.isOpen("a", RelockMode.ONE_MINUTE))
	}

	@Test
	public fun comingBackWithinTheDelayKeepsTheAppOpen() {
		this.sessions.authorize("a")
		this.now = 5_000L
		this.sessions.left("a", RelockMode.ONE_MINUTE)
		this.now = 30_000L
		assertTrue(this.sessions.resume("a", RelockMode.ONE_MINUTE))
		this.now = 500_000L
		assertTrue(this.sessions.isOpen("a", RelockMode.ONE_MINUTE))
	}

	@Test
	public fun expiringNotifiesListeners() {
		val closed = ArrayList<String>()
		this.sessions.onClose { closed += it }
		this.sessions.authorize("a")
		this.now = 5_000L
		this.sessions.left("a", RelockMode.ONE_MINUTE)
		this.now = 70_000L
		this.sessions.expire(RelockMode.ONE_MINUTE)
		assertEquals(listOf("a"), closed)
	}

	@Test
	public fun screenOffModeIgnoresLeaving() {
		this.sessions.authorize("a")
		this.now = 900_000L
		this.sessions.left("a", RelockMode.SCREEN_OFF)
		assertTrue(this.sessions.isOpen("a", RelockMode.SCREEN_OFF))
		this.sessions.closeAll()
		assertFalse(this.sessions.isOpen("a", RelockMode.SCREEN_OFF))
	}
}