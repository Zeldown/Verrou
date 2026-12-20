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
		val intents = listOf(
			Intent(Settings.ACTION_SETTINGS),
			Intent(Intent.ACTION_DELETE, Uri.fromParts("package", this.context.packageName, null)),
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
		val known = listOf("com.android.settings", "com.google.android.packageinstaller", "com.android.packageinstaller", "com.android.vending").filter { this.installed(it) }
		return (resolved + known).filter { it != this.context.packageName && it != "android" }.toSet()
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