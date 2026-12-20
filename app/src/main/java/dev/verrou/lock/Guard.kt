package dev.verrou.lock

import android.graphics.Rect
import dev.verrou.data.VerrouState
import java.time.LocalDateTime

public class Guard(private val ownPackage: String, private val rules: LockRules, private val sessions: Sessions, private val system: () -> Set<String>) {

	private var visible: Set<String> = emptySet()

	private val pending: MutableSet<String> = HashSet()

	@Synchronized
	public fun evaluate(state: VerrouState, windows: List<VisibleWindow>, own: List<Rect>, screen: Rect): Verdict {
		val packages = windows.mapTo(HashSet()) { it.packageName }
		this.pending.removeAll(packages)
		for (gone in (this.visible - packages) + this.pending.toList()) {
			if (this.sessions.left(gone, state.relock)) {
				this.pending.remove(gone)
			} else {
				this.pending.add(gone)
			}
		}
		this.visible = packages
		val now = LocalDateTime.now()
		val blocked = windows.filter { it.packageName != this.ownPackage && this.isProtected(it.packageName, state, now) && !this.sessions.isOpen(it.packageName, state.relock) }
		val covers = blocked.map { it.bounds }.filter { bounds -> !this.fills(bounds, screen) || own.none { it.contains(bounds) } }
		return Verdict(covers, blocked.firstOrNull()?.packageName)
	}

	@Synchronized
	public fun reset() {
		this.visible = emptySet()
		this.pending.clear()
	}

	public fun isActive(state: VerrouState): Boolean = state.locked.isNotEmpty() || (state.onboarded && state.reinforced)

	private fun fills(bounds: Rect, screen: Rect): Boolean = bounds.width() * bounds.height() >= screen.width() * screen.height() * 9 / 10

	private fun isProtected(packageName: String, state: VerrouState, now: LocalDateTime): Boolean {
		if (packageName == Guard.RECENTS) {
			return state.lockRecents && this.isActive(state)
		}
		if (state.onboarded && state.reinforced && packageName in this.system()) {
			return true
		}
		return this.rules.isProtected(packageName, state, now)
	}

	public data class VisibleWindow(public val packageName: String, public val bounds: Rect)

	public data class Verdict(public val covers: List<Rect>, public val target: String?)

	public companion object {
		public const val RECENTS: String = "dev.verrou.recents"
	}
}