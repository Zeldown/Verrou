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
		this.manager.deleteNotificationChannel("hidden")
		this.manager.createNotificationChannels(
			listOf(
				NotificationChannel("alerts", this.context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH),
				NotificationChannel("apps", this.context.getString(R.string.channel_apps), NotificationManager.IMPORTANCE_DEFAULT),
				NotificationChannel("hidden_quiet", this.context.getString(R.string.channel_hidden), NotificationManager.IMPORTANCE_LOW),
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
		this.alert(2, this.context.getString(R.string.notification_off_title), this.context.getString(R.string.notification_off_text))
	}

	public fun alertInterrupted() {
		this.alert(3, this.context.getString(R.string.notification_interrupted_title), this.context.getString(R.string.notification_interrupted_text))
	}

	public fun alertFingerprint() {
		this.alert(4, this.context.getString(R.string.notification_fingerprint_title), this.context.getString(R.string.notification_fingerprint_text))
	}

	public fun alertService() {
		this.alert(5, this.context.getString(R.string.notification_service_title), this.context.getString(R.string.notification_service_text))
	}

	public fun alertScreenLock() {
		this.alert(6, this.context.getString(R.string.notification_screen_lock_title), this.context.getString(R.string.notification_screen_lock_text))
	}

	public fun alertAdmin() {
		this.alert(7, this.context.getString(R.string.notification_admin_title), this.context.getString(R.string.notification_admin_text))
	}

	public fun alertListener() {
		this.alert(8, this.context.getString(R.string.notification_listener_title), this.context.getString(R.string.notification_listener_text))
	}

	public fun alertKeyboard() {
		this.alert(10, this.context.getString(R.string.notification_keyboard_title), this.context.getString(R.string.notification_keyboard_text))
	}

	public fun alertReset() {
		this.alert(11, this.context.getString(R.string.notification_reset_title), this.context.getString(R.string.notification_reset_text))
	}

	public fun alertSuspended(label: String) {
		this.alert(9, this.context.getString(R.string.notification_suspended_title, label), this.context.getString(R.string.notification_suspended_text))
	}

	public fun proposeLock(packageName: String, label: String) {
		val intent = Intent(this.context, LockAppReceiver::class.java).putExtra(LockAppReceiver.EXTRA_PACKAGE, packageName)
		val action = PendingIntent.getBroadcast(this.context, packageName.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
		this.notify(packageName.hashCode(), Notification.Builder(this.context, "apps")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(this.context.getString(R.string.notification_new_app_title, label))
			.setContentText(this.context.getString(R.string.notification_new_app_text))
			.addAction(Notification.Action.Builder(null, this.context.getString(R.string.notification_new_app_action), action).build())
			.setContentIntent(this.openApp())
			.setAutoCancel(true)
			.build())
	}

	public fun hidden(packageName: String, label: String, count: Int) {
		val launch = this.context.packageManager.getLaunchIntentForPackage(packageName)
		val builder = Notification.Builder(this.context, "hidden_quiet")
			.setSmallIcon(R.drawable.ic_lock)
			.setOnlyAlertOnce(true)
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

	private fun alert(id: Int, title: String, text: String) {
		this.notify(id, Notification.Builder(this.context, "alerts")
			.setSmallIcon(R.drawable.ic_lock)
			.setContentTitle(title)
			.setContentText(text)
			.setStyle(Notification.BigTextStyle().bigText(text))
			.setContentIntent(this.openApp())
			.setAutoCancel(true)
			.build())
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