package dev.verrou.lock

import android.os.SystemClock
import dev.verrou.data.RelockMode
import java.util.concurrent.CopyOnWriteArrayList

public class Sessions(private val clock: () -> Long = SystemClock::elapsedRealtime) {

	private val open: HashMap<String, Session> = HashMap()

	private val listeners: CopyOnWriteArrayList<(String) -> Unit> = CopyOnWriteArrayList()

	@Synchronized
	public fun authorize(packageName: String) {
		this.open[packageName] = Session(this.clock(), null)
		this.listeners.forEach { it(packageName) }
	}

	@Synchronized
	public fun isOpen(packageName: String, relock: RelockMode): Boolean {
		val session = this.open[packageName] ?: return false
		val left = session.left ?: return true
		val delay = relock.delay ?: return true
		if (this.clock() - left < delay) {
			this.open[packageName] = session.copy(left = null)
			return true
		}
		this.open.remove(packageName)
		return false
	}

	@Synchronized
	public fun left(packageName: String, relock: RelockMode) {
		val session = this.open[packageName] ?: return
		if (session.left != null || relock.delay == null) {
			return
		}
		val now = this.clock()
		if (now - session.authorized < 1_500L) {
			return
		}
		if (relock.delay == 0L) {
			this.open.remove(packageName)
			return
		}
		this.open[packageName] = session.copy(left = now)
	}

	@Synchronized
	public fun close(packageName: String) {
		this.open.remove(packageName)
	}

	@Synchronized
	public fun closeAll() {
		this.open.clear()
	}

	public fun onAuthorize(listener: (String) -> Unit) {
		this.listeners += listener
	}

	public fun removeOnAuthorize(listener: (String) -> Unit) {
		this.listeners -= listener
	}

	private data class Session(val authorized: Long, val left: Long?)
}