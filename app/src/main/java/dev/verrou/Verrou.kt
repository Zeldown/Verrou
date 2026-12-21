package dev.verrou

import android.app.KeyguardManager
import android.content.Context
import android.graphics.Rect
import android.os.SystemClock
import android.provider.Settings
import dev.verrou.data.Journal
import dev.verrou.data.JournalType
import dev.verrou.data.StateStore
import dev.verrou.data.VerrouState
import dev.verrou.lock.Guard
import dev.verrou.lock.LockRules
import dev.verrou.lock.Sessions
import dev.verrou.lock.SystemApps
import dev.verrou.security.KeystoreKeys
import dev.verrou.security.LockoutPolicy
import dev.verrou.security.PinHasher
import dev.verrou.security.RecoverySecrets
import dev.verrou.ui.apps.AppCatalog
import dev.verrou.util.Notifications
import dev.verrou.util.Permissions
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex

public class Verrou(context: Context) {

	public val keys: KeystoreKeys = KeystoreKeys()

	public val store: StateStore = StateStore(context, this.keys)

	public val journal: Journal = Journal(this.store)

	public val hasher: PinHasher = PinHasher(this.keys)

	public val secrets: RecoverySecrets = RecoverySecrets()

	public val lockout: LockoutPolicy = LockoutPolicy()

	public val rules: LockRules = LockRules()

	public val sessions: Sessions = Sessions()

	public val attempts: Mutex = Mutex()

	public val system: SystemApps = SystemApps(context)

	public val guard: Guard = Guard(context.packageName, this.rules, this.sessions, { this.system.packages }, { this.catalog.excluded() }, { this.catalog.hosts(it) })

	public val permissions: Permissions = Permissions(context)

	public val catalog: AppCatalog = AppCatalog(context)

	public val accessibilityActive: MutableStateFlow<Boolean> = MutableStateFlow(false)

	public val lockWindow: MutableStateFlow<Rect?> = MutableStateFlow(null)

	public val screenOff: MutableStateFlow<Long> = MutableStateFlow(0L)

	public val elsewhere: MutableStateFlow<Long> = MutableStateFlow(0L)

	public var adminRemovedAt: Long = -10_000L

	private var clockOffset: Long = System.currentTimeMillis() - SystemClock.elapsedRealtime()

	@Synchronized
	public fun clockChanged(context: Context, zone: Boolean) {
		val offset = System.currentTimeMillis() - SystemClock.elapsedRealtime()
		val jump = abs(offset - this.clockOffset)
		this.clockOffset = offset
		val manual = Settings.Global.getInt(context.contentResolver, if (zone) Settings.Global.AUTO_TIME_ZONE else Settings.Global.AUTO_TIME, 1) == 0
		if (!manual && (zone || jump < 120_000L)) {
			return
		}
		this.store.launchUpdate { state ->
			if (!this.scheduled(state)) state else state.copy(clockTampered = true, journal = this.journal.append(state.journal, JournalType.CLOCK_CHANGED, null))
		}
	}

	public fun scheduled(state: VerrouState): Boolean = state.schedules.any { (packageName, schedules) -> packageName in state.locked && schedules.isNotEmpty() }

	public fun beat(state: VerrouState, boot: Int): VerrouState = state.copy(guardSeen = System.currentTimeMillis(), savedOffset = System.currentTimeMillis() - SystemClock.elapsedRealtime(), savedBoot = boot)

	public fun heartbeat(context: Context) {
		val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
		this.store.launchUpdate { this.beat(it, boot) }
	}

	public fun checkClockAtStart(context: Context) {
		val state = this.store.now()
		val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
		val now = System.currentTimeMillis()
		val offset = now - SystemClock.elapsedRealtime()
		val saved = state.savedOffset
		val jumped = (state.savedBoot == boot && saved != null && abs(offset - saved) > 120_000L) || (state.guardSeen != null && now < state.guardSeen - 120_000L)
		this.clockOffset = offset
		if (!jumped || !this.scheduled(state)) {
			return
		}
		this.store.launchUpdate { current -> current.copy(clockTampered = true, journal = this.journal.append(current.journal, JournalType.CLOCK_CHANGED, null)) }
	}

	public fun checkAutoTime(context: Context) {
		val state = this.store.now()
		val manual = Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME, 1) == 0 || Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME_ZONE, 1) == 0
		if (!manual || !this.scheduled(state) || state.clockTampered) {
			return
		}
		this.store.launchUpdate { current -> current.copy(clockTampered = true, journal = this.journal.append(current.journal, JournalType.CLOCK_CHANGED, null)) }
	}

	public fun checkSuspended(context: Context) {
		val state = this.store.now()
		val suspended = state.locked.intersect(this.catalog.excluded())
		if (suspended == state.suspended) {
			return
		}
		val added = suspended - state.suspended.orEmpty()
		added.forEach { Notifications(context).alertSuspended(this.catalog.label(it)) }
		this.store.launchUpdate { current ->
			current.copy(suspended = suspended, journal = added.fold(current.journal) { journal, packageName -> this.journal.append(journal, JournalType.LOCK_SUSPENDED, packageName) })
		}
	}

	public fun checkScreenLock(context: Context) {
		if (this.store.now().recovery?.deviceCredential != true || context.getSystemService(KeyguardManager::class.java).isDeviceSecure) {
			return
		}
		Notifications(context).alertScreenLock()
		this.store.launchUpdate { current ->
			val recovery = current.recovery?.copy(deviceCredential = false)
			current.copy(recovery = recovery?.takeIf { it.key != null || it.questions.isNotEmpty() || it.biometric }, journal = this.journal.append(current.journal, JournalType.SCREEN_LOCK_REMOVED, null))
		}
	}

	public fun checkAlerts() {
		val off = !this.permissions.hasAlerts()
		val state = this.store.now()
		if (!state.onboarded || state.alertsOff == off) {
			return
		}
		this.store.launchUpdate { current -> current.copy(alertsOff = off, journal = if (off) this.journal.append(current.journal, JournalType.NOTIFICATIONS_OFF, null) else current.journal) }
	}

	public fun checkNotificationAccess() {
		val state = this.store.now()
		val access = this.permissions.hasNotificationAccess()
		val off = state.listenerGranted && state.locked.any { it in state.hiddenNotifications } && !access
		if (!state.onboarded || (state.hidingOff == off && (state.listenerGranted || !access))) {
			return
		}
		this.store.launchUpdate { current -> current.copy(hidingOff = off, listenerGranted = current.listenerGranted || access, journal = if (off) this.journal.append(current.journal, JournalType.HIDING_OFF, null) else current.journal) }
	}

	public fun noteAccessibilityOff(context: Context) {
		val state = this.store.now()
		if (!state.onboarded || !this.guard.isActive(state) || this.permissions.hasAccessibility()) {
			return
		}
		val last = state.journal.lastOrNull { it.type == JournalType.ACCESSIBILITY_OFF || it.type == JournalType.ACCESSIBILITY_ON || it.type == JournalType.PROTECTION_INTERRUPTED }?.type
		if (last == JournalType.ACCESSIBILITY_OFF || last == JournalType.PROTECTION_INTERRUPTED) {
			return
		}
		Notifications(context).alertAccessibilityOff()
		this.store.launchUpdate { current ->
			val journal = if (current.guardBoot != null) this.journal.append(current.journal, JournalType.PROTECTION_INTERRUPTED, null, current.guardSeen ?: System.currentTimeMillis()) else this.journal.append(current.journal, JournalType.ACCESSIBILITY_OFF, null)
			current.copy(guardBoot = null, journal = journal)
		}
	}

	public fun freezeLockouts(context: Context) {
		val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
		val now = SystemClock.elapsedRealtime()
		runBlocking { this@Verrou.store.update { it.copy(guardBoot = null, lockout = this@Verrou.lockout.freeze(it.lockout, now, boot), recoveryLockout = this@Verrou.lockout.freeze(it.recoveryLockout, now, boot)) } }
	}

	public fun relockAll() {
		this.screenOff.value = SystemClock.elapsedRealtime()
		this.sessions.closeAll()
		this.guard.reset()
	}

	public companion object {
		public fun of(context: Context): Verrou = (context.applicationContext as VerrouApplication).verrou
	}
}