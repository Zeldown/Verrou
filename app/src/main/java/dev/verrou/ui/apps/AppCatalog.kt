package dev.verrou.ui.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import java.text.Collator
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

public class AppCatalog(private val context: Context) {

	private val icons: ConcurrentHashMap<String, Bitmap> = ConcurrentHashMap()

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
		activities
			.map { it.activityInfo.packageName }
			.distinct()
			.filter { it != this@AppCatalog.context.packageName }
			.map { App(it, this@AppCatalog.label(it)) }
			.sortedWith { first, second -> collator.compare(first.label, second.label) }
	}

	public fun label(packageName: String): String {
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

	public fun hasLauncher(packageName: String): Boolean = this.context.packageManager.getLaunchIntentForPackage(packageName) != null

	public data class App(public val packageName: String, public val label: String)
}