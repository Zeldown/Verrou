package dev.verrou.lock

import android.graphics.Rect
import dev.verrou.data.VerrouState
import java.time.LocalDateTime

public class Guard(private val ownPackage: String, private val rules: LockRules, private val sessions: Sessions) {

	private var visible: Set<String> = emptySet()

	@Synchronized
	public fun evaluate(state: VerrouState, windows: List<VisibleWindow>, own: List<Rect>): Verdict {
		val packages = windows.mapTo(HashSet()) { it.packageName }
		for (gone in this.visible - packages) {
			this.sessions.left(gone, state.relock)
		}
		this.visible = packages
		val now = LocalDateTime.now()
		val blocked = windows.filter { it.packageName != this.ownPackage && this.isProtected(it.packageName, state, now) && !this.sessions.isOpen(it.packageName, state.relock) }
		val covers = blocked.map { it.bounds }.filter { bounds -> own.none { it.contains(bounds) } }
		return Verdict(covers, blocked.firstOrNull()?.packageName)
	}

	@Synchronized
	public fun reset() {
		this.visible = emptySet()
	}

	private fun isProtected(packageName: String, state: VerrouState, now: LocalDateTime): Boolean {
		if (packageName == Guard.RECENTS) {
			return state.lockRecents && state.locked.isNotEmpty()
		}
		return this.rules.isProtected(packageName, state, now)
	}

	public data class VisibleWindow(public val packageName: String, public val bounds: Rect)

	public data class Verdict(public val covers: List<Rect>, public val target: String?)

	public companion object {
		public const val RECENTS: String = "dev.verrou.recents"
	}
}