package dev.verrou.service

import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.database.ContentObserver
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import dev.verrou.Verrou
import dev.verrou.data.JournalType
import dev.verrou.lock.Guard
import dev.verrou.ui.lock.LockActivity
import dev.verrou.util.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

public class LockAccessibilityService : AccessibilityService() {

	private lateinit var verrou: Verrou

	private lateinit var cover: CoverOverlay

	private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())

	private var recents: Boolean = false

	private var shortcuts: Boolean = false

	private var picker: Boolean = false

	private var panel: Set<String> = emptySet()

	private var panelWindow: Int = -1

	private var panelDialog: Boolean = false

	private var lastLaunch: Long = 0L

	private var lastTarget: String? = null

	private val owners: HashMap<Int, String> = HashMap()

	private val activities: HashMap<String, Boolean> = HashMap()

	private var opened: String? = null

	private var recheck: Job? = null

	private var deferred: Job? = null

	private val bursts: HashMap<String, Int> = HashMap()

	private var burstSecond: Long = 0L

	private var resumedSince: Long = System.currentTimeMillis() - 3_600_000L

	private val activitiesResumed: LinkedHashMap<String, String> = LinkedHashMap()

	private val servicesObserver: ContentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
		override fun onChange(selfChange: Boolean) {
			this@LockAccessibilityService.onServicesChanged()
		}
	}

	private val reopenRecents: (String) -> Unit = { packageName ->
		if (packageName == Guard.RECENTS) {
			this.scope.launch {
				delay(300L)
				this@LockAccessibilityService.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
			}
		}
	}

	private var pendingUntil: Long = 0L

	private var recentsOwners: Set<String> = emptySet()

	private var recentsLabels: Set<String> = emptySet()

	private val screenReceiver: BroadcastReceiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context, intent: Intent) {
			when (intent.action) {
				Intent.ACTION_SCREEN_OFF, Intent.ACTION_DREAMING_STARTED -> {
					this@LockAccessibilityService.recents = false
					this@LockAccessibilityService.shortcuts = false
					this@LockAccessibilityService.picker = false
					this@LockAccessibilityService.panel = emptySet()
					this@LockAccessibilityService.verrou.relockAll()
					this@LockAccessibilityService.evaluate()
				}
				Intent.ACTION_USER_PRESENT -> {
					this@LockAccessibilityService.verrou.heartbeat(this@LockAccessibilityService)
					this@LockAccessibilityService.onServicesChanged()
					this@LockAccessibilityService.verrou.checkScreenLock(context)
					this@LockAccessibilityService.verrou.checkAlerts()
					this@LockAccessibilityService.verrou.checkNotificationAccess()
					this@LockAccessibilityService.verrou.checkSuspended(context)
					this@LockAccessibilityService.verrou.checkAutoTime(context)
					this@LockAccessibilityService.verrou.relockAll()
					this@LockAccessibilityService.evaluate()
				}
				Intent.ACTION_SCREEN_ON -> {
					this@LockAccessibilityService.verrou.heartbeat(this@LockAccessibilityService)
					this@LockAccessibilityService.evaluate()
				}
				Intent.ACTION_SHUTDOWN -> this@LockAccessibilityService.verrou.freezeLockouts(context)
				Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> this@LockAccessibilityService.verrou.clockChanged(context, intent.action == Intent.ACTION_TIMEZONE_CHANGED)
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
		val recentsId = Resources.getSystem().getIdentifier("config_recentsComponentName", "string", "android")
		val provider = if (recentsId == 0) null else ComponentName.unflattenFromString(Resources.getSystem().getString(recentsId))?.packageName
		this.recentsOwners = setOfNotNull(this.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName, provider, "com.android.systemui")
		this.recentsLabels = this.findRecentsLabels()
		this.onServicesChanged()
		this.verrou.checkClockAtStart(this)
		this.verrou.checkSuspended(this)
		this.verrou.checkAutoTime(this)
		this.verrou.checkAlerts()
		this.verrou.checkNotificationAccess()
		this.contentResolver.registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, this.servicesObserver)
		this.contentResolver.registerContentObserver(Settings.Secure.getUriFor("enabled_notification_listeners"), false, this.servicesObserver)
		this.verrou.sessions.onAuthorize(this.reopenRecents)
		this.verrou.store.now()
		ContextCompat.registerReceiver(this, this.screenReceiver, IntentFilter().apply {
			this.addAction(Intent.ACTION_SCREEN_OFF)
			this.addAction(Intent.ACTION_DREAMING_STARTED)
			this.addAction(Intent.ACTION_SCREEN_ON)
			this.addAction(Intent.ACTION_SHUTDOWN)
			this.addAction(Intent.ACTION_USER_PRESENT)
			this.addAction(Intent.ACTION_TIME_CHANGED)
			this.addAction(Intent.ACTION_TIMEZONE_CHANGED)
		}, ContextCompat.RECEIVER_NOT_EXPORTED)
		ContextCompat.registerReceiver(this, this.packageReceiver, IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { this.addDataScheme("package") }, ContextCompat.RECEIVER_NOT_EXPORTED)
		val boot = Settings.Global.getInt(this.contentResolver, Settings.Global.BOOT_COUNT, 0)
		val update = this.packageManager.getPackageInfo(this.packageName, 0).lastUpdateTime
		val previous = this.verrou.store.now()
		val active = previous.journal.lastOrNull { it.type == JournalType.ACCESSIBILITY_OFF || it.type == JournalType.ACCESSIBILITY_ON || it.type == JournalType.PROTECTION_INTERRUPTED }?.type == JournalType.ACCESSIBILITY_ON
		val skipped = active && previous.savedBoot != null && boot > previous.savedBoot + 1
		val interrupted = skipped || previous.guardBoot != null && (previous.guardBoot != boot || previous.guardUpdate == update)
		val admin = this.verrou.permissions.hasAdmin()
		val adminLost = previous.adminActive && !admin
		val reset = previous.pin == null && previous.journal.none { it.type == JournalType.DATA_RESET }
		if (reset) {
			Notifications(this).alertReset()
		}
		if (interrupted) {
			Notifications(this).alertInterrupted()
		}
		if (adminLost) {
			Notifications(this).alertAdmin()
		}
		this.verrou.store.launchUpdate { state ->
			var journal = state.journal
			if (interrupted) {
				journal = this.verrou.journal.append(journal, JournalType.PROTECTION_INTERRUPTED, null, state.guardSeen ?: System.currentTimeMillis())
			}
			if (adminLost) {
				journal = this.verrou.journal.append(journal, JournalType.ADMIN_OFF, null)
			}
			if (reset) {
				journal = this.verrou.journal.append(journal, JournalType.DATA_RESET, null)
			}
			if (journal.lastOrNull { it.type == JournalType.ACCESSIBILITY_OFF || it.type == JournalType.ACCESSIBILITY_ON || it.type == JournalType.PROTECTION_INTERRUPTED }?.type != JournalType.ACCESSIBILITY_ON) {
				journal = this.verrou.journal.append(journal, JournalType.ACCESSIBILITY_ON, null)
			}
			this.verrou.beat(state.copy(guardBoot = boot, guardUpdate = update, adminActive = admin, journal = journal), boot)
		}
		this.scope.launch { this@LockAccessibilityService.verrou.store.current.filterNotNull().collect { this@LockAccessibilityService.evaluate() } }
		this.scope.launch { this@LockAccessibilityService.verrou.lockWindow.collect { this@LockAccessibilityService.evaluate() } }
		this.scope.launch {
			while (true) {
				delay(60_000L - System.currentTimeMillis() % 60_000L + 500L)
				if (System.currentTimeMillis() / 60_000L % 5L == 0L) {
					this@LockAccessibilityService.verrou.heartbeat(this@LockAccessibilityService)
					this@LockAccessibilityService.onServicesChanged()
				}
				if (this@LockAccessibilityService.verrou.store.current.value?.let { this@LockAccessibilityService.verrou.scheduled(it) } == true) {
					this@LockAccessibilityService.verrou.checkAutoTime(this@LockAccessibilityService)
					this@LockAccessibilityService.evaluate()
				}
			}
		}
	}

	override fun onAccessibilityEvent(event: AccessibilityEvent) {
		if (this.flooding(event.packageName?.toString())) {
			if (this.deferred?.isActive != true) {
				this.deferred = this.scope.launch {
					delay(100L)
					this@LockAccessibilityService.evaluate()
				}
			}
			return
		}
		if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && event.windowId != -1) {
			event.packageName?.toString()?.let { this.owners[event.windowId] = it }
		}
		if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
			val name = event.className?.toString().orEmpty()
			val source = event.packageName?.toString()
			if (source != null && source != this.packageName && this.isActivity(source, name)) {
				this.opened = source
			}
			if (event.packageName?.toString() in this.recentsOwners && (name.contains("Recents") || name.contains("Overview") || event.text.any { it.toString() in this.recentsLabels })) {
				this.recents = true
			} else if (name.isNotEmpty() && !name.startsWith("android.widget") && !name.startsWith("android.app.Dialog")) {
				this.recents = false
			}
			if (source == "com.android.systemui" && name.endsWith(".wallet.ui.WalletActivity")) {
				this.panel = setOf("android.service.quickaccesswallet.QuickAccessWalletService")
				this.panelWindow = event.windowId
				this.panelDialog = false
			} else if (source == "com.android.systemui" && name.endsWith(".controls.ui.ControlsActivity")) {
				this.panel = setOf("android.service.controls.ControlsProviderService")
				this.panelWindow = event.windowId
				this.panelDialog = false
			} else if (source == "com.android.systemui" && Build.VERSION.SDK_INT == Build.VERSION_CODES.R && name.contains("GlobalActions")) {
				this.panel = setOf("android.service.quickaccesswallet.QuickAccessWalletService", "android.service.controls.ControlsProviderService")
				this.panelWindow = event.windowId
				this.panelDialog = true
			} else if (source != null && this.isActivity(source, name)) {
				this.panel = emptySet()
			}
			if (name.endsWith("AccessibilityShortcutChooserActivity") || name.endsWith("AccessibilityButtonChooserActivity")) {
				this.shortcuts = true
			} else if (name.isNotEmpty() && !name.startsWith("android.widget") && !name.startsWith("android.app.Dialog")) {
				this.shortcuts = false
			}
			if (source == "com.android.systemui" && name.endsWith("MediaProjectionAppSelectorActivity")) {
				this.picker = true
			} else if (name.isNotEmpty() && !name.startsWith("android.widget") && !name.startsWith("android.app.Dialog")) {
				this.picker = false
			}
		}
		val source = event.packageName?.toString()
		val opening = if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && source != null && this.isActivity(source, event.className?.toString())) source else null
		this.evaluate(opening)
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
		this.verrou.sessions.closeAll()
		this.verrou.sessions.removeOnAuthorize(this.reopenRecents)
		this.cover.hide()
		this.scope.cancel()
		this.contentResolver.unregisterContentObserver(this.servicesObserver)
		this.unregisterReceiver(this.screenReceiver)
		this.unregisterReceiver(this.packageReceiver)
		if (this.verrou.permissions.hasAccessibility()) {
			this.verrou.store.launchUpdate { state -> state.copy(guardBoot = null) }
			return
		}
		this.verrou.store.launchUpdate { state -> state.copy(guardBoot = null, journal = this.verrou.journal.append(state.journal, JournalType.ACCESSIBILITY_OFF, null)) }
		Notifications(this).alertAccessibilityOff()
		FallbackService.start(this)
	}

	override fun onConfigurationChanged(newConfig: Configuration) {
		super.onConfigurationChanged(newConfig)
		if (this::verrou.isInitialized) {
			this.recentsLabels = this.findRecentsLabels()
		}
	}

	private fun evaluate(opening: String? = null) {
		if (!this::verrou.isInitialized) {
			return
		}
		val state = this.verrou.store.current.value ?: return
		if (!this.verrou.guard.isActive(state)) {
			this.cover.hide()
			return
		}
		val screen = this.getSystemService(WindowManager::class.java).currentWindowMetrics.bounds
		val started = SystemClock.elapsedRealtime()
		if (opening != null && opening != this.packageName && opening !in Guard.PERMISSION_CONTROLLERS && this.verrou.lockWindow.value == null && !this.isPinned() && this.verrou.guard.needsLock(opening, state) && (opening != this.lastTarget || started - this.lastLaunch >= 700L)) {
			this.cover.show(listOf(Guard.Cover(screen, true)))
			this.lastTarget = opening
			this.lastLaunch = started
			this.pendingUntil = started + 2_000L
			this.startActivity(LockActivity.intent(this, opening))
		}
		val visible = ArrayList<Guard.VisibleWindow>()
		val own = ArrayList<Guard.VisibleWindow>()
		val windows = this.windows
		val resumed by lazy { this.resumed() }
		if (this.owners.size > 64) {
			this.owners.keys.retainAll(windows.mapTo(HashSet()) { it.id })
		}
		for (window in windows) {
			val application = window.type == AccessibilityWindowInfo.TYPE_APPLICATION
			if (!application && window.type != AccessibilityWindowInfo.TYPE_SYSTEM) {
				continue
			}
			val known = this.owners[window.id].takeIf { application } ?: window.root?.packageName?.toString()
			val guessed = if (window.isFocused || window.isActive) resumed.firstOrNull() ?: this.opened else resumed.getOrNull(1)
			val packageName = known ?: guessed.takeIf { application } ?: continue
			if (!application && packageName !in state.locked) {
				continue
			}
			val bounds = Rect()
			window.getBoundsInScreen(bounds)
			val present = application && !window.isInPictureInPictureMode
			if (packageName == this.packageName) {
				own += Guard.VisibleWindow(packageName, bounds, window.layer, window.isFocused, present)
			} else {
				visible += Guard.VisibleWindow(packageName, bounds, window.layer, window.isFocused, present)
			}
		}
		val trusted = this.verrou.system.packages + Guard.SHEETS
		if (visible.any { it.application && it.focused && it.packageName !in trusted }) {
			this.verrou.elsewhere.value = SystemClock.elapsedRealtime()
		}
		this.verrou.lockWindow.value?.let { own += Guard.VisibleWindow(this.packageName, it, Int.MAX_VALUE, true) }
		if (opening != null && opening != this.packageName && opening !in Guard.PERMISSION_CONTROLLERS && visible.none { it.packageName == opening }) {
			visible += Guard.VisibleWindow(opening, screen, Int.MIN_VALUE, true)
		}
		if (this.recents) {
			visible += Guard.VisibleWindow(Guard.RECENTS, screen, Int.MIN_VALUE, true)
		}
		if (this.shortcuts) {
			visible += Guard.VisibleWindow(Guard.SHORTCUTS, screen, Int.MIN_VALUE, true)
		}
		if (this.picker) {
			visible += Guard.VisibleWindow(Guard.PICKER, screen, Int.MIN_VALUE, true)
		}
		if (this.panel.isNotEmpty() && windows.none { it.id == this.panelWindow }) {
			this.panel = emptySet()
		}
		val provider = this.panel.flatMap { this.providers(it) }.firstOrNull { it in state.locked }
		if (provider != null) {
			visible += Guard.VisibleWindow(provider, screen, Int.MIN_VALUE, true)
		}
		val focusedWindow = windows.firstOrNull { it.isFocused }
		val focused = focusedWindow?.let { this.owners[it.id] ?: it.root?.packageName?.toString() }
		val hold = focusedWindow == null || focused in Guard.SHEETS || (focused == null && focusedWindow.type != AccessibilityWindowInfo.TYPE_APPLICATION)
		val verdict = this.verrou.guard.evaluate(state, visible, own, screen, hold)
		if (this.verrou.guard.hasPending() && this.recheck?.isActive != true) {
			this.recheck = this.scope.launch {
				delay(1_600L)
				this@LockAccessibilityService.evaluate()
			}
		}
		val now = SystemClock.elapsedRealtime()
		if (own.isNotEmpty()) {
			this.pendingUntil = 0L
		}
		val waiting = verdict.target == null && now < this.pendingUntil && this.getSystemService(PowerManager::class.java).isInteractive && !this.getSystemService(KeyguardManager::class.java).isKeyguardLocked && this.lastTarget?.let { !this.verrou.sessions.isOpen(it, this.verrou.guard.relock(it, state)) } == true
		val covers = if (waiting) listOf(Guard.Cover(screen, true)) else verdict.covers
		if (this.isPinned()) {
			this.cover.show(covers.flatMap { cover -> Guard.subtract(cover.bounds, this.navigationBar(screen)).map { Guard.Cover(it, cover.touchable) } })
			return
		}
		this.cover.show(covers)
		val target = verdict.target ?: return
		if (verdict.shielded && target == this.lastTarget) {
			return
		}
		if (target == this.lastTarget && now - this.lastLaunch < 700L) {
			return
		}
		this.lastTarget = target
		this.lastLaunch = now
		this.pendingUntil = now + 2_000L
		this.scope.launch {
			delay(2_100L)
			this@LockAccessibilityService.evaluate()
		}
		val split = verdict.split && target !in this.verrou.system.packages && target !in Guard.PERMISSION_CONTROLLERS
		if (split && this.verrou.lockWindow.value != null && target == this.lastTarget) {
			return
		}
		if (target != Guard.RECENTS && !split && !(this.panelDialog && target == provider)) {
			this.startActivity(LockActivity.intent(this, target))
			return
		}
		this.recents = false
		this.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
		this.scope.launch {
			delay(400L)
			this@LockAccessibilityService.startActivity(LockActivity.intent(this@LockAccessibilityService, target, split))
		}
	}

	private fun flooding(packageName: String?): Boolean {
		if (packageName == null || packageName == "com.android.systemui" || packageName in this.recentsOwners || !this::verrou.isInitialized) {
			return false
		}
		val second = SystemClock.uptimeMillis() / 1_000L
		if (second != this.burstSecond) {
			this.burstSecond = second
			this.bursts.clear()
		}
		val count = (this.bursts[packageName] ?: 0) + 1
		this.bursts[packageName] = count
		val state = this.verrou.store.current.value ?: return false
		return count > 30 && !this.verrou.guard.needsLock(packageName, state)
	}

	private fun isActivity(packageName: String, className: String?): Boolean {
		if (className == null) {
			return false
		}
		if (this.activities.size > 512) {
			this.activities.clear()
		}
		return this.activities.getOrPut("$packageName/$className") {
			try {
				this.packageManager.getActivityInfo(ComponentName(packageName, className), 0)
				true
			} catch (_: PackageManager.NameNotFoundException) {
				false
			}
		}
	}

	private fun providers(action: String): Set<String> {
		val intent = Intent(action)
		val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
			this.packageManager.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0))
		} else {
			@Suppress("DEPRECATION")
			this.packageManager.queryIntentServices(intent, 0)
		}
		return services.mapTo(HashSet()) { it.serviceInfo.packageName }
	}

	private fun isPinned(): Boolean = this.getSystemService(ActivityManager::class.java).lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE

	private fun navigationBar(screen: Rect): Rect {
		val insets = this.getSystemService(WindowManager::class.java).currentWindowMetrics.windowInsets.getInsets(WindowInsets.Type.tappableElement())
		return when {
			insets.bottom > 0 -> Rect(screen.left, screen.bottom - insets.bottom, screen.right, screen.bottom)
			insets.left > 0 -> Rect(screen.left, screen.top, screen.left + insets.left, screen.bottom)
			else -> Rect(screen.right - insets.right, screen.top, screen.right, screen.bottom)
		}
	}

	private fun otherServices(): Set<ComponentName> = Settings.Secure.getString(this.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty().split(':').mapNotNull { ComponentName.unflattenFromString(it) }.filterTo(HashSet()) { it.packageName != this.packageName }

	private fun onServicesChanged() {
		val services = this.otherServices().mapTo(HashSet()) { it.flattenToString() }
		val listeners = Settings.Secure.getString(this.contentResolver, "enabled_notification_listeners").orEmpty().split(':').mapNotNull { ComponentName.unflattenFromString(it) }.filter { it.packageName != this.packageName }.mapTo(HashSet()) { it.flattenToString() }
		val keyboards = this.getSystemService(InputMethodManager::class.java).enabledInputMethodList.mapTo(HashSet()) { it.id }
		val state = this.verrou.store.now()
		if (state.knownServices == services && state.knownListeners == listeners && state.knownKeyboards == keyboards) {
			return
		}
		val active = this.verrou.guard.isActive(state)
		val newService = active && state.knownServices?.let { (services - it).isNotEmpty() } == true
		val newListener = active && state.knownListeners?.let { (listeners - it).isNotEmpty() } == true
		val newKeyboard = active && state.knownKeyboards?.let { (keyboards - it).isNotEmpty() } == true
		if (newService) {
			Notifications(this).alertService()
		}
		if (newListener) {
			Notifications(this).alertListener()
		}
		if (newKeyboard) {
			Notifications(this).alertKeyboard()
		}
		this.verrou.store.launchUpdate { current ->
			var journal = current.journal
			if (newService) {
				journal = this.verrou.journal.append(journal, JournalType.SERVICE_ADDED, null)
			}
			if (newListener) {
				journal = this.verrou.journal.append(journal, JournalType.LISTENER_ADDED, null)
			}
			if (newKeyboard) {
				journal = this.verrou.journal.append(journal, JournalType.KEYBOARD_ADDED, null)
			}
			current.copy(knownServices = services, knownListeners = listeners, knownKeyboards = keyboards, journal = journal)
		}
	}

	private fun resumed(): List<String> {
		if (!this.verrou.permissions.hasUsageAccess()) {
			return emptyList()
		}
		val now = System.currentTimeMillis()
		val events = this.getSystemService(UsageStatsManager::class.java).queryEvents(this.resumedSince, now)
		this.resumedSince = now
		val event = UsageEvents.Event()
		val activities = this.activitiesResumed
		while (events.hasNextEvent()) {
			events.getNextEvent(event)
			val activity = event.packageName + "/" + event.className
			when (event.eventType) {
				UsageEvents.Event.ACTIVITY_RESUMED -> {
					activities.remove(activity)
					activities[activity] = event.packageName
				}
				UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> activities.remove(activity)
			}
		}
		return activities.values.reversed().distinct().filter { it != this.packageName }
	}

	private fun findRecentsLabels(): Set<String> {
		val system = Configuration(this.resources.configuration).apply { this.setLocales(Resources.getSystem().configuration.locales) }
		return this.recentsOwners.flatMapTo(HashSet()) { packageName ->
			try {
				val context = this.createPackageContext(packageName, 0)
				listOf(context.resources, context.createConfigurationContext(system).resources).flatMap { resources ->
					listOf("accessibility_recent_apps", "accessibility_recent").mapNotNull { name ->
						val id = resources.getIdentifier(name, "string", packageName)
						if (id == 0) null else resources.getString(id)
					}
				}
			} catch (_: PackageManager.NameNotFoundException) {
				emptyList()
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