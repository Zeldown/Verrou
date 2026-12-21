package dev.verrou.service

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import dev.verrou.Verrou
import dev.verrou.util.Notifications
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

public class NotificationGuardService : NotificationListenerService() {

	private lateinit var verrou: Verrou

	private lateinit var notifications: Notifications

	private val keys: HashMap<String, MutableSet<String>> = HashMap()

	private var scope: CoroutineScope? = null

	private val screenReceiver: BroadcastReceiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context, intent: Intent) {
			this@NotificationGuardService.rescan()
		}
	}

	private val listener: (String) -> Unit = { packageName ->
		this.keys.remove(packageName)
		this.notifications.cancel(Notifications.HIDDEN_BASE + packageName.hashCode())
	}

	private val closer: (String) -> Unit = { packageName ->
		this.rescan(packageName)
	}

	override fun onListenerConnected() {
		super.onListenerConnected()
		this.verrou = Verrou.of(this)
		this.notifications = Notifications(this)
		this.verrou.sessions.onAuthorize(this.listener)
		this.verrou.sessions.onClose(this.closer)
		ContextCompat.registerReceiver(this, this.screenReceiver, IntentFilter(Intent.ACTION_SCREEN_ON), ContextCompat.RECEIVER_NOT_EXPORTED)
		val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
		this.scope = scope
		scope.launch { this@NotificationGuardService.verrou.store.current.filterNotNull().collect { this@NotificationGuardService.rescan() } }
		scope.launch {
			while (true) {
				delay(60_000L - System.currentTimeMillis() % 60_000L + 500L)
				val state = this@NotificationGuardService.verrou.store.current.value ?: continue
				this@NotificationGuardService.verrou.sessions.expire(state.relock)
				if (state.schedules.isNotEmpty()) {
					this@NotificationGuardService.rescan()
				}
			}
		}
	}

	override fun onListenerDisconnected() {
		this.scope?.cancel()
		this.scope = null
		this.unregisterReceiver(this.screenReceiver)
		this.verrou.sessions.removeOnAuthorize(this.listener)
		this.verrou.sessions.removeOnClose(this.closer)
		super.onListenerDisconnected()
	}

	override fun onNotificationPosted(notification: StatusBarNotification) {
		this.guard(notification)
	}

	private fun rescan(packageName: String? = null) {
		try {
			this.activeNotifications?.filter { packageName == null || it.packageName == packageName }?.forEach { this.guard(it) }
		} catch (_: SecurityException) {
			return
		}
	}

	private fun guard(notification: StatusBarNotification) {
		val packageName = notification.packageName
		if (packageName == this.packageName || !notification.isClearable) {
			return
		}
		val state = this.verrou.store.current.value ?: return
		if (packageName !in state.hiddenNotifications || packageName in this.verrou.catalog.excluded() || !this.verrou.rules.isProtected(packageName, state, LocalDateTime.now()) || this.verrou.sessions.isOpen(packageName, state.relock)) {
			return
		}
		try {
			this.snoozeNotification(notification.key, 3_600_000L)
		} catch (_: SecurityException) {
			return
		}
		if (notification.isGroup && notification.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) {
			return
		}
		val hiddenKeys = this.keys.getOrPut(packageName) { HashSet() }
		hiddenKeys += notification.key
		val count = hiddenKeys.size
		this.notifications.hidden(packageName, this.verrou.catalog.label(packageName), count)
	}
}