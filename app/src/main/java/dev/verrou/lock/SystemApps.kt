package dev.verrou.lock

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

public class SystemApps(private val context: Context) {

	public val packages: Set<String> by lazy { this.resolve() }

	private fun resolve(): Set<String> {
		val manager = this.context.packageManager
		val own = Uri.fromParts("package", this.context.packageName, null)
		val intents = listOf(
			Intent(Settings.ACTION_SETTINGS),
			Intent(Intent.ACTION_DELETE, own),
			Intent(Intent.ACTION_UNINSTALL_PACKAGE, own),
			Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, own),
			Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS),
			Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
			Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, own),
			Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
			Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
			Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
		)
		val resolved = intents.flatMap { intent ->
			val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
				manager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
			} else {
				@Suppress("DEPRECATION")
				manager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
			}
			activities.map { it.activityInfo.packageName }
		}
		val known = listOf(
			"com.android.settings",
			"com.android.vending",
			"com.android.packageinstaller",
			"com.google.android.packageinstaller",
			"com.miui.securitycenter",
			"com.samsung.android.lool",
			"com.samsung.android.sm.devicesecurity",
			"com.coloros.safecenter",
			"com.oplus.safecenter",
			"com.oplus.battery",
			"com.huawei.systemmanager",
			"com.hihonor.systemmanager",
			"com.iqoo.secure",
			"com.oneplus.security",
			"com.transsion.phonemaster",
			"com.google.android.apps.wellbeing",
			"com.samsung.android.forest",
			"com.samsung.accessibility",
			"com.sec.android.easyMover",
			"com.miui.huanji",
			"com.miui.backup",
			"com.coloros.backuprestore",
			"com.oplus.phoneclone",
			"com.hicloud.android.clone",
			"com.huawei.KoBackup",
			"com.vivo.easyshare",
		).filter { this.installed(it) }
		val home = manager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
		val excluded = setOfNotNull(this.context.packageName, home, "android", "com.android.systemui")
		return (resolved + known).filter { it !in excluded }.toSet()
	}

	private fun installed(packageName: String): Boolean = try {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
			this.context.packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
		} else {
			@Suppress("DEPRECATION")
			this.context.packageManager.getApplicationInfo(packageName, 0)
		}
		true
	} catch (_: PackageManager.NameNotFoundException) {
		false
	}
}