package dev.verrou.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.content.ContextCompat
import dev.verrou.Verrou
import dev.verrou.data.JournalType
import dev.verrou.lock.Guard
import dev.verrou.ui.lock.LockActivity
import dev.verrou.util.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

public class LockAccessibilityService : AccessibilityService() {

	private lateinit var verrou: Verrou

	private lateinit var cover: CoverOverlay

	private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())

	private var recents: Boolean = false

	private var lastLaunch: Long = 0L

	private var lastTarget: String? = null

	private val screenReceiver: BroadcastReceiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context, intent: Intent) {
			when (intent.action) {
				Intent.ACTION_SCREEN_OFF -> {
					this@LockAccessibilityService.verrou.sessions.closeAll()
					this@LockAccessibilityService.verrou.guard.reset()
				}
				Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON -> this@LockAccessibilityService.evaluate()
				Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> this@LockAccessibilityService.onClockChanged()
			}
		}
	}

	private val packageReceiver: BroadcastReceiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context, intent: Intent) {
			if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
				return
			}
			val packageName = intent.data?.schemeSpecificPart ?: return
			this@LockAccessibilityService.onPackageAdded(packageName)
		}
	}

	override fun onServiceConnected() {
		super.onServiceConnected()
		this.verrou = Verrou.of(this)
		this.cover = CoverOverlay(this, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
		this.verrou.accessibilityActive.value = true
		this.verrou.store.now()
		ContextCompat.registerReceiver(this, this.screenReceiver, IntentFilter().apply {
			this.addAction(Intent.ACTION_SCREEN_OFF)
			this.addAction(Intent.ACTION_SCREEN_ON)
			this.addAction(Intent.ACTION_USER_PRESENT)
			this.addAction(Intent.ACTION_TIME_CHANGED)
			this.addAction(Intent.ACTION_TIMEZONE_CHANGED)
		}, ContextCompat.RECEIVER_NOT_EXPORTED)
		ContextCompat.registerReceiver(this, this.packageReceiver, IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { this.addDataScheme("package") }, ContextCompat.RECEIVER_NOT_EXPORTED)
		this.verrou.store.launchUpdate { state ->
			if (state.journal.lastOrNull { it.type == JournalType.ACCESSIBILITY_OFF || it.type == JournalType.ACCESSIBILITY_ON }?.type == JournalType.ACCESSIBILITY_OFF) {
				state.copy(journal = this.verrou.journal.append(state.journal, JournalType.ACCESSIBILITY_ON, null))
			} else {
				state
			}
		}
		this.scope.launch { this@LockAccessibilityService.verrou.store.current.filterNotNull().collect { this@LockAccessibilityService.evaluate() } }
	}

	override fun onAccessibilityEvent(event: AccessibilityEvent) {
		if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
			val name = event.className?.toString().orEmpty()
			if (event.packageName?.toString() != this.packageName && (name.contains("Recents") || name.contains("Overview"))) {
				this.recents = true
			} else if (name.isNotEmpty() && !name.startsWith("android.widget") && !name.startsWith("android.app.Dialog")) {
				this.recents = false
			}
		}
		this.evaluate()
	}

	override fun onInterrupt() {
	}

	override fun onUnbind(intent: Intent?): Boolean {
		this.shutdown()
		return super.onUnbind(intent)
	}

	override fun onDestroy() {
		this.shutdown()
		super.onDestroy()
	}

	private fun shutdown() {
		if (!this::verrou.isInitialized || !this.verrou.accessibilityActive.value) {
			return
		}
		this.verrou.accessibilityActive.value = false
		this.cover.hide()
		this.scope.cancel()
		this.unregisterReceiver(this.screenReceiver)
		this.unregisterReceiver(this.packageReceiver)
		this.verrou.journal.record(JournalType.ACCESSIBILITY_OFF)
		Notifications(this).alertAccessibilityOff()
		FallbackService.start(this)
	}

	private fun evaluate() {
		if (!this::verrou.isInitialized) {
			return
		}
		val state = this.verrou.store.current.value ?: return
		if (state.locked.isEmpty()) {
			this.cover.hide()
			return
		}
		val visible = ArrayList<Guard.VisibleWindow>()
		val own = ArrayList<Rect>()
		for (window in this.windows) {
			if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) {
				continue
			}
			val packageName = window.root?.packageName?.toString() ?: continue
			val bounds = Rect()
			window.getBoundsInScreen(bounds)
			if (packageName == this.packageName) {
				own += bounds
			} else {
				visible += Guard.VisibleWindow(packageName, bounds)
			}
		}
		if (this.recents) {
			visible += Guard.VisibleWindow(Guard.RECENTS, this.getSystemService(WindowManager::class.java).currentWindowMetrics.bounds)
		}
		val verdict = this.verrou.guard.evaluate(state, visible, own)
		this.cover.show(verdict.covers)
		val target = verdict.target ?: return
		val now = SystemClock.elapsedRealtime()
		if (own.isNotEmpty() && target == this.lastTarget) {
			return
		}
		if (target == this.lastTarget && now - this.lastLaunch < 700L) {
			return
		}
		this.lastTarget = target
		this.lastLaunch = now
		this.startActivity(LockActivity.intent(this, target))
	}

	private fun onClockChanged() {
		this.verrou.store.launchUpdate { state ->
			if (state.schedules.isEmpty()) {
				state
			} else {
				state.copy(clockTampered = true, journal = this.verrou.journal.append(state.journal, JournalType.CLOCK_CHANGED, null))
			}
		}
	}

	private fun onPackageAdded(packageName: String) {
		val state = this.verrou.store.current.value ?: return
		if (!state.proposeNewApps || packageName in state.locked || !this.verrou.catalog.hasLauncher(packageName)) {
			return
		}
		this.verrou.journal.record(JournalType.NEW_APP, packageName)
		Notifications(this).proposeLock(packageName, this.verrou.catalog.label(packageName))
	}
}