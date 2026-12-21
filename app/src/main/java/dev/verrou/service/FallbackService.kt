package dev.verrou.service

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Rect
import android.os.SystemClock
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import dev.verrou.Verrou
import dev.verrou.lock.Guard
import dev.verrou.ui.lock.LockActivity
import dev.verrou.util.Notifications
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

public class FallbackService : LifecycleService() {

	private lateinit var verrou: Verrou

	private lateinit var cover: CoverOverlay

	private var foreground: String? = null

	private var since: Long = 0L

	private var lastLaunch: Long = 0L

	private val screenReceiver: BroadcastReceiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context, intent: Intent) {
			if (intent.action == Intent.ACTION_SHUTDOWN) {
				this@FallbackService.verrou.freezeLockouts(context)
				return
			}
			if (intent.action == Intent.ACTION_TIME_CHANGED || intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
				this@FallbackService.verrou.clockChanged(context, intent.action == Intent.ACTION_TIMEZONE_CHANGED)
				return
			}
			if (intent.action == Intent.ACTION_USER_PRESENT) {
				this@FallbackService.verrou.checkScreenLock(context)
				this@FallbackService.verrou.checkAlerts()
			}
			this@FallbackService.verrou.relockAll()
		}
	}

	override fun onCreate() {
		super.onCreate()
		this.verrou = Verrou.of(this)
		this.verrou.checkClockAtStart(this)
		this.cover = CoverOverlay(this, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
		this.startForeground(1, Notifications(this).protection(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
		ContextCompat.registerReceiver(this, this.screenReceiver, IntentFilter().apply {
			this.addAction(Intent.ACTION_SCREEN_OFF)
			this.addAction(Intent.ACTION_DREAMING_STARTED)
			this.addAction(Intent.ACTION_USER_PRESENT)
			this.addAction(Intent.ACTION_SHUTDOWN)
			this.addAction(Intent.ACTION_TIME_CHANGED)
			this.addAction(Intent.ACTION_TIMEZONE_CHANGED)
		}, ContextCompat.RECEIVER_NOT_EXPORTED)
		this.since = System.currentTimeMillis() - 10_000L
		this.lifecycleScope.launch {
			while (this.isActive) {
				if (this@FallbackService.verrou.accessibilityActive.value || !this@FallbackService.verrou.permissions.hasUsageAccess()) {
					this@FallbackService.stopSelf()
					return@launch
				}
				this@FallbackService.poll()
				delay(200L)
			}
		}
	}

	override fun onDestroy() {
		this.unregisterReceiver(this.screenReceiver)
		this.cover.hide()
		super.onDestroy()
	}

	private fun poll() {
		val state = this.verrou.store.current.value ?: return
		val now = System.currentTimeMillis()
		val events = this.getSystemService(UsageStatsManager::class.java).queryEvents(this.since, now)
		val event = UsageEvents.Event()
		while (events.hasNextEvent()) {
			events.getNextEvent(event)
			if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
				this.foreground = event.packageName
			}
		}
		this.since = now - 1L
		val current = this.foreground ?: return
		if (current != this.packageName && current !in this.verrou.system.packages && current !in Guard.SHEETS) {
			this.verrou.elsewhere.value = SystemClock.elapsedRealtime()
		}
		val screen = this.getSystemService(WindowManager::class.java).currentWindowMetrics.bounds
		val visible = if (current == this.packageName) emptyList() else listOf(Guard.VisibleWindow(current, screen, 0, true))
		val own = if (current == this.packageName) listOf(Guard.VisibleWindow(current, Rect(screen), 1, true)) else emptyList()
		val verdict = this.verrou.guard.evaluate(state, visible, own, screen, current in Guard.SHEETS)
		if (this.verrou.permissions.hasOverlay()) {
			this.cover.show(verdict.covers)
		}
		val target = verdict.target ?: return
		val elapsed = SystemClock.elapsedRealtime()
		if (elapsed - this.lastLaunch < 700L) {
			return
		}
		this.lastLaunch = elapsed
		this.startActivity(LockActivity.intent(this, target))
	}

	public companion object {
		public fun start(context: Context) {
			val verrou = Verrou.of(context)
			if (verrou.accessibilityActive.value || !verrou.permissions.hasUsageAccess()) {
				return
			}
			try {
				ContextCompat.startForegroundService(context, Intent(context, FallbackService::class.java))
			} catch (_: IllegalStateException) {
			}
		}

		public fun stop(context: Context) {
			context.stopService(Intent(context, FallbackService::class.java))
		}
	}
}