package dev.verrou.util

import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import dev.verrou.R
import dev.verrou.service.AdminReceiver
import dev.verrou.service.LockAccessibilityService
import dev.verrou.service.NotificationGuardService

public class Permissions(private val context: Context) {

	public fun hasAccessibility(): Boolean {
		val enabled = Settings.Secure.getString(this.context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
		val component = ComponentName(this.context, LockAccessibilityService::class.java)
		return enabled.split(':').any { ComponentName.unflattenFromString(it) == component }
	}

	public fun hasAdmin(): Boolean = this.context.getSystemService(DevicePolicyManager::class.java).isAdminActive(ComponentName(this.context, AdminReceiver::class.java))

	public fun removeAdmin() {
		this.context.getSystemService(DevicePolicyManager::class.java).removeActiveAdmin(ComponentName(this.context, AdminReceiver::class.java))
	}

	public fun hasAlerts(): Boolean {
		val manager = this.context.getSystemService(NotificationManager::class.java)
		val importance = manager.getNotificationChannel("alerts")?.importance ?: NotificationManager.IMPORTANCE_HIGH
		return manager.areNotificationsEnabled() && importance >= NotificationManager.IMPORTANCE_DEFAULT
	}

	public fun alertsIntent(): Intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, this.context.packageName)

	public fun hasShortcut(): Boolean {
		val component = ComponentName(this.context, LockAccessibilityService::class.java)
		return listOf("accessibility_shortcut_target_service", "accessibility_button_targets", "accessibility_gesture_targets").any { key ->
			val value = try {
				Settings.Secure.getString(this.context.contentResolver, key)
			} catch (_: SecurityException) {
				null
			}
			value.orEmpty().split(':').any { ComponentName.unflattenFromString(it) == component }
		}
	}

	public fun hasOverlay(): Boolean = Settings.canDrawOverlays(this.context)

	public fun hasBattery(): Boolean = this.context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(this.context.packageName)

	public fun hasUsageAccess(): Boolean {
		val appOps = this.context.getSystemService(AppOpsManager::class.java)
		return appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), this.context.packageName) == AppOpsManager.MODE_ALLOWED
	}

	public fun hasNotificationAccess(): Boolean = this.context.packageName in NotificationManagerCompat.getEnabledListenerPackages(this.context)

	public fun isDebuggingEnabled(): Boolean = Settings.Global.getInt(this.context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1 || Settings.Global.getInt(this.context.contentResolver, "adb_wifi_enabled", 0) == 1

	public fun accessibilityIntent(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

	public fun adminIntent(): Intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
		.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, ComponentName(this.context, AdminReceiver::class.java))
		.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, this.context.getString(R.string.admin_explanation))

	public fun overlayIntent(): Intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, this.packageUri())

	public fun batteryIntent(): Intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, this.packageUri())

	public fun usageAccessIntent(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, this.packageUri())

	public fun notificationAccessIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
		.putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(this.context, NotificationGuardService::class.java).flattenToString())

	public fun appDetailsIntent(): Intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, this.packageUri())

	private fun packageUri(): Uri = Uri.fromParts("package", this.context.packageName, null)
}