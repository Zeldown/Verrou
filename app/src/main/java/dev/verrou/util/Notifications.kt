package dev.verrou.util

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import dev.verrou.R
import dev.verrou.Verrou
import dev.verrou.service.LockAppReceiver
import dev.verrou.ui.MainActivity

public class Notifications(private val context: Context) {

	private val manager: NotificationManager = this.context.getSystemService(NotificationManager::class.java)

	public fun createChannels() {
		this.manager.createNotificationChannels(
			listOf(
				NotificationChannel("alerts", this.context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH),
				NotificationChannel("apps", this.context.getString(R.string.channel_apps), NotificationManager.IMPORTANCE_DEFAULT),
				NotificationChannel("hidden", this.context.getString(R.string.channel_hidden), NotificationManager.IMPORTANCE_DEFAULT),
				NotificationChannel("protection", this.context.getString(R.string.channel_protection), NotificationManager.IMPORTANCE_MIN),
			),
		)
	}

	public fun protection(): Notification = Notification.Builder(this.context, "protection")
		.setSmallIcon(R.drawable.ic_lock)
		.setContentTitle(this.context.getString(R.string.notification_protection_title))
		.setContentText(this.context.getString(R.string.notification_protection_text))
		.setContentIntent(this.openApp())
		.setOngoing(true)
		.build()

	public fun alertAccessibilityOff() {
		this.notify(2, Notification.Builder(this.context, "alerts")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(this.context.getString(R.string.notification_off_title))
			.setContentText(this.context.getString(R.string.notification_off_text))
			.setContentIntent(this.openApp())
			.setAutoCancel(true)
			.build())
	}

	public fun alertInterrupted() {
		this.notify(3, Notification.Builder(this.context, "alerts")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(this.context.getString(R.string.notification_interrupted_title))
			.setContentText(this.context.getString(R.string.notification_interrupted_text))
			.setContentIntent(this.openApp())
			.setAutoCancel(true)
			.build())
	}

	public fun alertFingerprint() {
		this.notify(4, Notification.Builder(this.context, "alerts")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(this.context.getString(R.string.notification_fingerprint_title))
			.setContentText(this.context.getString(R.string.notification_fingerprint_text))
			.setContentIntent(this.openApp())
			.setAutoCancel(true)
			.build())
	}

	public fun alertService() {
		this.notify(5, Notification.Builder(this.context, "alerts")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(this.context.getString(R.string.notification_service_title))
			.setContentText(this.context.getString(R.string.notification_service_text))
			.setContentIntent(this.openApp())
			.setAutoCancel(true)
			.build())
	}

	public fun alertScreenLock() {
		this.notify(6, Notification.Builder(this.context, "alerts")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(this.context.getString(R.string.notification_screen_lock_title))
			.setContentText(this.context.getString(R.string.notification_screen_lock_text))
			.setContentIntent(this.openApp())
			.setAutoCancel(true)
			.build())
	}

	public fun alertAdmin() {
		this.notify(7, Notification.Builder(this.context, "alerts")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(this.context.getString(R.string.notification_admin_title))
			.setContentText(this.context.getString(R.string.notification_admin_text))
			.setContentIntent(this.openApp())
			.setAutoCancel(true)
			.build())
	}

	public fun alertListener() {
		this.notify(8, Notification.Builder(this.context, "alerts")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(this.context.getString(R.string.notification_listener_title))
			.setContentText(this.context.getString(R.string.notification_listener_text))
			.setContentIntent(this.openApp())
			.setAutoCancel(true)
			.build())
	}

	public fun alertKeyboard() {
		this.notify(10, Notification.Builder(this.context, "alerts")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(this.context.getString(R.string.notification_keyboard_title))
			.setContentText(this.context.getString(R.string.notification_keyboard_text))
			.setContentIntent(this.openApp())
			.setAutoCancel(true)
			.build())
	}

	public fun alertReset() {
		this.notify(11, Notification.Builder(this.context, "alerts")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(this.context.getString(R.string.notification_reset_title))
			.setContentText(this.context.getString(R.string.notification_reset_text))
			.setContentIntent(this.openApp())
			.setAutoCancel(true)
			.build())
	}

	public fun alertSuspended(label: String) {
		this.notify(9, Notification.Builder(this.context, "alerts")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(this.context.getString(R.string.notification_suspended_title, label))
			.setContentText(this.context.getString(R.string.notification_suspended_text))
			.setContentIntent(this.openApp())
			.setAutoCancel(true)
			.build())
	}

	public fun proposeLock(packageName: String, label: String) {
		val intent = Intent(this.context, LockAppReceiver::class.java).putExtra(LockAppReceiver.EXTRA_PACKAGE, packageName)
		val action = PendingIntent.getBroadcast(this.context, packageName.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
		this.notify(packageName.hashCode(), Notification.Builder(this.context, "apps")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(this.context.getString(R.string.notification_new_app_title, label))
			.setContentText(this.context.getString(R.string.notification_new_app_text))
			.addAction(Notification.Action.Builder(null, this.context.getString(R.string.notification_new_app_action), action).build())
			.setAutoCancel(true)
			.build())
	}

	public fun hidden(packageName: String, label: String, count: Int) {
		val launch = this.context.packageManager.getLaunchIntentForPackage(packageName)
		val builder = Notification.Builder(this.context, "hidden")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(label)
			.setContentText(this.context.resources.getQuantityString(R.plurals.notification_hidden, count, count))
			.setAutoCancel(true)
		if (launch != null) {
			builder.setContentIntent(PendingIntent.getActivity(this.context, packageName.hashCode(), launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
		}
		this.notify(Notifications.HIDDEN_BASE + packageName.hashCode(), builder.build())
	}

	public fun cancel(id: Int) {
		this.manager.cancel(id)
	}

	private fun notify(id: Int, notification: Notification) {
		if (notification.channelId == "alerts") {
			Verrou.of(this.context).checkAlerts()
		}
		if (this.context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
			this.manager.notify(id, notification)
		}
	}

	private fun openApp(): PendingIntent = PendingIntent.getActivity(this.context, 0, Intent(this.context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

	public companion object {
		public const val HIDDEN_BASE: Int = 100_000
	}
}