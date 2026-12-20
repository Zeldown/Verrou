package dev.verrou.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.verrou.Verrou
import dev.verrou.util.Notifications
import java.time.LocalDateTime

public class NotificationGuardService : NotificationListenerService() {

	private lateinit var verrou: Verrou

	private lateinit var notifications: Notifications

	private val counts: HashMap<String, Int> = HashMap()

	private val listener: (String) -> Unit = { packageName ->
		this.counts.remove(packageName)
		this.notifications.cancel(Notifications.HIDDEN_BASE + packageName.hashCode())
	}

	private val closer: (String) -> Unit = { packageName ->
		this.activeNotifications.filter { it.packageName == packageName }.forEach { this.guard(it) }
	}

	override fun onListenerConnected() {
		super.onListenerConnected()
		this.verrou = Verrou.of(this)
		this.notifications = Notifications(this)
		this.verrou.sessions.onAuthorize(this.listener)
		this.verrou.sessions.onClose(this.closer)
		this.activeNotifications.forEach { this.guard(it) }
	}

	override fun onListenerDisconnected() {
		this.verrou.sessions.removeOnAuthorize(this.listener)
		this.verrou.sessions.removeOnClose(this.closer)
		super.onListenerDisconnected()
	}

	override fun onNotificationPosted(notification: StatusBarNotification) {
		this.guard(notification)
	}

	private fun guard(notification: StatusBarNotification) {
		val packageName = notification.packageName
		if (packageName == this.packageName || !notification.isClearable) {
			return
		}
		val state = this.verrou.store.current.value ?: return
		if (packageName !in state.hiddenNotifications || !this.verrou.rules.isProtected(packageName, state, LocalDateTime.now()) || this.verrou.sessions.isOpen(packageName, state.relock)) {
			return
		}
		this.snoozeNotification(notification.key, 3_600_000L)
		if (notification.isGroup && notification.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) {
			return
		}
		val count = (this.counts[packageName] ?: 0) + 1
		this.counts[packageName] = count
		this.notifications.hidden(packageName, this.verrou.catalog.label(packageName), count)
	}
}