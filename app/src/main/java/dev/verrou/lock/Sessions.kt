package dev.verrou.lock

import android.os.SystemClock
import dev.verrou.data.RelockMode
import java.util.concurrent.CopyOnWriteArrayList

public class Sessions(private val clock: () -> Long = SystemClock::elapsedRealtime) {

	private val open: HashMap<String, Session> = HashMap()

	private val listeners: CopyOnWriteArrayList<(String) -> Unit> = CopyOnWriteArrayList()

	private val closers: CopyOnWriteArrayList<(String) -> Unit> = CopyOnWriteArrayList()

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
			return true
		}
		this.open.remove(packageName)
		this.closers.forEach { it(packageName) }
		return false
	}

	@Synchronized
	public fun resume(packageName: String, relock: RelockMode): Boolean {
		if (!this.isOpen(packageName, relock)) {
			return false
		}
		this.open[packageName]?.let { this.open[packageName] = it.copy(left = null) }
		return true
	}

	@Synchronized
	public fun expire(relock: RelockMode) {
		this.open.keys.toList().forEach { this.isOpen(it, relock) }
	}

	@Synchronized
	public fun left(packageName: String, relock: RelockMode): Boolean {
		val session = this.open[packageName] ?: return true
		if (session.left != null || relock.delay == null) {
			return true
		}
		val now = this.clock()
		if (now - session.authorized < 1_500L) {
			return false
		}
		if (relock.delay == 0L) {
			this.open.remove(packageName)
			this.closers.forEach { it(packageName) }
			return true
		}
		this.open[packageName] = session.copy(left = now)
		return true
	}

	@Synchronized
	public fun present(): Set<String> = this.open.filterValues { it.left == null }.keys.toSet()

	@Synchronized
	public fun close(packageName: String) {
		this.open.remove(packageName)
	}

	@Synchronized
	public fun closeAll() {
		val closed = this.open.keys.toList()
		this.open.clear()
		closed.forEach { packageName -> this.closers.forEach { it(packageName) } }
	}

	public fun onAuthorize(listener: (String) -> Unit) {
		this.listeners += listener
	}

	public fun removeOnAuthorize(listener: (String) -> Unit) {
		this.listeners -= listener
	}

	public fun onClose(listener: (String) -> Unit) {
		this.closers += listener
	}

	public fun removeOnClose(listener: (String) -> Unit) {
		this.closers -= listener
	}

	private data class Session(val authorized: Long, val left: Long?)
}