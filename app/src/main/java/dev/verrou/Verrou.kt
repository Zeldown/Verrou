package dev.verrou

import android.content.Context
import android.graphics.Rect
import android.os.SystemClock
import dev.verrou.data.Journal
import dev.verrou.data.StateStore
import dev.verrou.lock.Guard
import dev.verrou.lock.LockRules
import dev.verrou.lock.Sessions
import dev.verrou.lock.SystemApps
import dev.verrou.security.KeystoreKeys
import dev.verrou.security.LockoutPolicy
import dev.verrou.security.PinHasher
import dev.verrou.security.RecoverySecrets
import dev.verrou.ui.apps.AppCatalog
import dev.verrou.util.Permissions
import kotlinx.coroutines.flow.MutableStateFlow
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

	public val guard: Guard = Guard(context.packageName, this.rules, this.sessions, { this.system.packages }, { this.catalog.excluded() })

	public val permissions: Permissions = Permissions(context)

	public val catalog: AppCatalog = AppCatalog(context)

	public val accessibilityActive: MutableStateFlow<Boolean> = MutableStateFlow(false)

	public val lockWindow: MutableStateFlow<Rect?> = MutableStateFlow(null)

	public val screenOff: MutableStateFlow<Long> = MutableStateFlow(0L)

	public val elsewhere: MutableStateFlow<Long> = MutableStateFlow(0L)

	public fun relockAll() {
		this.screenOff.value = SystemClock.elapsedRealtime()
		this.sessions.closeAll()
		this.guard.reset()
	}

	public companion object {
		public fun of(context: Context): Verrou = (context.applicationContext as VerrouApplication).verrou
	}
}