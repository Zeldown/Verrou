package dev.verrou.ui.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import androidx.core.graphics.drawable.toBitmap
import dev.verrou.R
import dev.verrou.lock.Guard
import java.text.Collator
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

public class AppCatalog(private val context: Context) {

	private val icons: ConcurrentHashMap<String, Bitmap> = ConcurrentHashMap()

	private val hosts: ConcurrentHashMap<String, String> = ConcurrentHashMap()

	private var excluded: Set<String> = emptySet()

	private var checkedAt: Long = -10_000L

	public suspend fun load(): List<App> = withContext(Dispatchers.IO) {
		val manager = this@AppCatalog.context.packageManager
		val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
		val collator = Collator.getInstance()
		val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
			manager.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
		} else {
			@Suppress("DEPRECATION")
			manager.queryIntentActivities(launcher, 0)
		}
		val excluded = this@AppCatalog.excluded()
		activities
			.map { it.activityInfo.packageName }
			.distinct()
			.filter { it !in excluded }
			.map { App(it, this@AppCatalog.label(it)) }
			.sortedWith { first, second -> collator.compare(first.label, second.label) }
	}

	@Synchronized
	public fun excluded(): Set<String> {
		val now = SystemClock.elapsedRealtime()
		if (now - this.checkedAt < 10_000L) {
			return this.excluded
		}
		val manager = this.context.packageManager
		val home = manager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
		val dialer = this.context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
		val keyboards = this.context.getSystemService(InputMethodManager::class.java)?.inputMethodList?.map { it.packageName }.orEmpty()
		this.excluded = setOfNotNull(this.context.packageName, home, dialer) + keyboards
		this.checkedAt = now
		return this.excluded
	}

	public fun label(packageName: String): String {
		when (packageName) {
			Guard.RECENTS -> return this.context.getString(R.string.recents_label)
			Guard.SHORTCUTS -> return this.context.getString(R.string.shortcuts_label)
		}
		val manager = this.context.packageManager
		return try {
			manager.getApplicationLabel(manager.getApplicationInfo(packageName, 0)).toString()
		} catch (_: PackageManager.NameNotFoundException) {
			packageName
		}
	}

	public fun icon(packageName: String): Bitmap? {
		this.icons[packageName]?.let { return it }
		val size = (48 * this.context.resources.displayMetrics.density).toInt()
		return try {
			val bitmap = this.context.packageManager.getApplicationIcon(packageName).toBitmap(size, size)
			this.icons[packageName] = bitmap
			bitmap
		} catch (_: PackageManager.NameNotFoundException) {
			null
		}
	}

	public fun host(packageName: String): String? = this.hosts.getOrPut(packageName) { this.findHost(packageName).orEmpty() }.ifEmpty { null }

	public fun hasLauncher(packageName: String): Boolean = this.context.packageManager.getLaunchIntentForPackage(packageName) != null

	private fun findHost(packageName: String): String? {
		val manager = this.context.packageManager
		return try {
			val runtime = manager.getApplicationInfo(packageName, PackageManager.GET_META_DATA).metaData?.getString("org.chromium.webapk.shell_apk.runtimeHost")
			val launch = manager.getLaunchIntentForPackage(packageName)?.component
			val trusted = launch != null && manager.getActivityInfo(launch, PackageManager.GET_META_DATA).metaData?.containsKey("android.support.customtabs.trusted.DEFAULT_URL") == true
			when {
				runtime != null -> runtime
				packageName.startsWith("org.chromium.webapk.") || trusted -> manager.resolveActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName?.takeIf { it != "android" } ?: "com.android.chrome"
				else -> null
			}
		} catch (_: PackageManager.NameNotFoundException) {
			null
		}
	}

	public data class App(public val packageName: String, public val label: String)
}