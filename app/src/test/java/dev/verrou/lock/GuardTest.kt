package dev.verrou.lock

import android.graphics.Rect
import dev.verrou.data.RelockMode
import dev.verrou.data.VerrouState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

public class GuardTest {

	private var now: Long = 0L

	private val sessions: Sessions = Sessions { this.now }

	private val guard: Guard = Guard("dev.verrou", LockRules(), this.sessions, { emptySet() }, { emptySet() }, { emptySet() })

	private val screen: Rect = Rect()

	@Test
	public fun sessionOpenedOffScreenEndsAfterTheGrace() {
		val state = VerrouState(onboarded = true, locked = setOf("a"))
		this.sessions.authorize("a")
		this.now = 2_000L
		this.guard.evaluate(state, emptyList(), emptyList(), this.screen, false, false)
		assertFalse(this.sessions.isOpen("a", state.relock))
	}

	@Test
	public fun overlayDoesNotExtendTheRelockDelay() {
		val state = VerrouState(onboarded = true, locked = setOf("a"), relock = RelockMode.ONE_MINUTE)
		val app = Guard.VisibleWindow("a", this.screen, 1, true)
		val overlay = Guard.VisibleWindow("a", this.screen, 2, false, false)
		this.sessions.authorize("a")
		this.now = 2_000L
		this.guard.evaluate(state, listOf(app), emptyList(), this.screen, false, false)
		this.now = 5_000L
		this.guard.evaluate(state, listOf(overlay), emptyList(), this.screen, false, false)
		this.now = 30_000L
		this.guard.evaluate(state, listOf(overlay), emptyList(), this.screen, false, false)
		assertTrue(this.sessions.isOpen("a", state.relock))
		this.now = 70_000L
		val verdict = this.guard.evaluate(state, listOf(overlay), emptyList(), this.screen, false, false)
		assertFalse(this.sessions.isOpen("a", state.relock))
		assertEquals(1, verdict.covers.size)
	}

	@Test
	public fun lockedWebAppLocksItsBrowser() {
		val guard = Guard("dev.verrou", LockRules(), this.sessions, { emptySet() }, { emptySet() }, { if (it == "web") setOf("browser") else emptySet() })
		val state = VerrouState(onboarded = true, locked = setOf("web"))
		val verdict = guard.evaluate(state, listOf(Guard.VisibleWindow("browser", this.screen, 1, true)), emptyList(), this.screen, false, false)
		assertEquals("browser", verdict.target)
	}

	@Test
	public fun overlayIsCoveredWithoutOpeningTheLockScreen() {
		val state = VerrouState(onboarded = true, locked = setOf("a"))
		val overlay = Guard.VisibleWindow("a", this.screen, 2, false, false)
		val verdict = this.guard.evaluate(state, listOf(overlay), emptyList(), this.screen, false, true)
		assertNull(verdict.target)
		assertEquals(1, verdict.covers.size)
	}

	@Test
	public fun systemSheetKeepsTheSessionOfTheAppBelow() {
		val state = VerrouState(onboarded = true, locked = setOf("a"))
		this.sessions.authorize("a")
		this.now = 2_000L
		this.guard.evaluate(state, listOf(Guard.VisibleWindow("a", this.screen, 1, true)), emptyList(), this.screen, false, false)
		this.now = 5_000L
		this.guard.evaluate(state, emptyList(), emptyList(), this.screen, true, false)
		assertTrue(this.sessions.isOpen("a", state.relock))
	}
}