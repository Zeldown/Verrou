package dev.verrou.lock

import android.graphics.Rect
import android.os.Build
import dev.verrou.data.RelockMode
import dev.verrou.data.VerrouState
import java.time.LocalDateTime

public class Guard(private val ownPackage: String, private val rules: LockRules, private val sessions: Sessions, private val system: () -> Set<String>, private val excluded: () -> Set<String>, private val hosts: (String) -> Set<String>) {

	private var visible: Set<String> = emptySet()

	private val pending: MutableSet<String> = HashSet()

	@Synchronized
	public fun evaluate(state: VerrouState, windows: List<VisibleWindow>, own: List<VisibleWindow>, screen: Rect, hold: Boolean): Verdict {
		val packages = windows.filter { it.application }.mapTo(HashSet()) { it.packageName }
		this.pending.removeAll(packages)
		if (hold) {
			this.visible = this.visible + packages
		} else {
			for (gone in (this.visible - packages) + (this.sessions.present() - packages) + this.pending.toList()) {
				if (this.sessions.left(gone, this.relock(gone, state))) {
					this.pending.remove(gone)
				} else {
					this.pending.add(gone)
				}
			}
			this.visible = packages
		}
		val now = LocalDateTime.now()
		val blocked = windows.filter { window ->
			val guarded = this.isProtected(window.packageName, state, now) || (this.isReinforced(state) && window.packageName in Guard.PERMISSION_CONTROLLERS && this.fills(window.bounds, screen))
			val relock = this.relock(window.packageName, state)
			val open = if (window.application) this.sessions.resume(window.packageName, relock) else this.sessions.isOpen(window.packageName, relock)
			window.packageName != this.ownPackage && guarded && !open
		}
		val exposed = blocked.filter { window -> !this.fills(window.bounds, screen) || (!window.application && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) || own.none { it.layer > window.layer && it.bounds.contains(window.bounds) } }
		val split = exposed.any { it.application && !this.fills(it.bounds, screen) }
		val shielded = own.isNotEmpty() && !split && exposed.none { this.fills(it.bounds, screen) || it.focused }
		val covers = exposed.flatMap { window ->
			val touchable = window.application || own.none { it.focused && it.layer < window.layer }
			val holes = own.filter { it.layer != Int.MAX_VALUE && (it.layer > window.layer || (it.focused && !window.application && Build.VERSION.SDK_INT < Build.VERSION_CODES.S)) }
			holes.fold(listOf(Rect(window.bounds))) { parts, hole -> parts.flatMap { Guard.subtract(it, hole.bounds) } }.map { Cover(it, touchable) }
		}
		return Verdict(covers, blocked.firstOrNull { it.application }?.packageName, shielded, split)
	}

	@Synchronized
	public fun hasPending(): Boolean = this.pending.isNotEmpty()

	@Synchronized
	public fun reset() {
		this.visible = emptySet()
		this.pending.clear()
	}

	@Synchronized
	public fun needsLock(packageName: String, state: VerrouState): Boolean = packageName != this.ownPackage && this.isProtected(packageName, state, LocalDateTime.now()) && !this.sessions.isOpen(packageName, this.relock(packageName, state))

	public fun relock(packageName: String, state: VerrouState): RelockMode = if (packageName in this.system() || packageName in Guard.PERMISSION_CONTROLLERS || packageName == Guard.SHORTCUTS || packageName == Guard.PICKER || packageName == Guard.RECENTS) RelockMode.LEAVE else state.relock

	public fun isActive(state: VerrouState): Boolean = state.locked.isNotEmpty() || (state.onboarded && state.reinforced)

	private fun isReinforced(state: VerrouState): Boolean = state.onboarded && state.reinforced

	private fun fills(bounds: Rect, screen: Rect): Boolean = bounds.width() * bounds.height() >= screen.width() * screen.height() * 9 / 10

	private fun isProtected(packageName: String, state: VerrouState, now: LocalDateTime): Boolean {
		if (packageName == Guard.RECENTS || packageName == Guard.PICKER) {
			return state.lockRecents && this.isActive(state)
		}
		if (packageName == Guard.SHORTCUTS) {
			return this.isReinforced(state)
		}
		if (this.isReinforced(state) && packageName in this.system()) {
			return true
		}
		if (packageName in this.excluded()) {
			return false
		}
		return this.rules.isProtected(packageName, state, now) || state.locked.any { packageName in this.hosts(it) && this.rules.isProtected(it, state, now) }
	}

	public data class VisibleWindow(public val packageName: String, public val bounds: Rect, public val layer: Int, public val focused: Boolean, public val application: Boolean = true)

	public data class Cover(public val bounds: Rect, public val touchable: Boolean)

	public data class Verdict(public val covers: List<Cover>, public val target: String?, public val shielded: Boolean, public val split: Boolean)

	public companion object {
		public const val RECENTS: String = "dev.verrou.recents"

		public const val SHORTCUTS: String = "dev.verrou.shortcuts"

		public const val PICKER: String = "dev.verrou.picker"

		public fun subtract(area: Rect, hole: Rect): List<Rect> {
			if (hole.left >= area.right || hole.right <= area.left || hole.top >= area.bottom || hole.bottom <= area.top) {
				return listOf(area)
			}
			val parts = ArrayList<Rect>()
			if (hole.top > area.top) {
				parts += Rect(area.left, area.top, area.right, hole.top)
			}
			if (hole.bottom < area.bottom) {
				parts += Rect(area.left, hole.bottom, area.right, area.bottom)
			}
			val top = maxOf(area.top, hole.top)
			val bottom = minOf(area.bottom, hole.bottom)
			if (hole.left > area.left) {
				parts += Rect(area.left, top, hole.left, bottom)
			}
			if (hole.right < area.right) {
				parts += Rect(hole.right, top, area.right, bottom)
			}
			return parts
		}

		public val PERMISSION_CONTROLLERS: Set<String> = setOf("com.android.permissioncontroller", "com.google.android.permissioncontroller")

		public val SHEETS: Set<String> = setOf(
			"android",
			"com.android.systemui",
			"com.android.intentresolver",
			"com.android.permissioncontroller",
			"com.google.android.permissioncontroller",
			"com.android.providers.media.module",
			"com.google.android.providers.media.module",
		)
	}
}