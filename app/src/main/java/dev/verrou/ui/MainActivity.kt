package dev.verrou.ui

import android.Manifest
import android.app.UiModeManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.verrou.R
import dev.verrou.Verrou
import dev.verrou.data.JournalType
import dev.verrou.data.Palette
import dev.verrou.data.Recovery
import dev.verrou.data.ThemeMode
import dev.verrou.data.VerrouState
import dev.verrou.lock.Unlocker
import dev.verrou.service.FallbackService
import dev.verrou.ui.apps.AppCatalog
import dev.verrou.ui.home.AppSheet
import dev.verrou.ui.home.Health
import dev.verrou.ui.home.HomeScreen
import dev.verrou.ui.lock.Biometrics
import dev.verrou.ui.lock.UnlockScreen
import dev.verrou.ui.onboarding.BiometricScreen
import dev.verrou.ui.onboarding.CodeScreen
import dev.verrou.ui.onboarding.PermissionState
import dev.verrou.ui.onboarding.PermissionsScreen
import dev.verrou.ui.onboarding.WelcomeScreen
import dev.verrou.ui.recovery.RecoveryFlow
import dev.verrou.ui.recovery.RecoverySetupFlow
import dev.verrou.ui.settings.JournalScreen
import dev.verrou.ui.settings.LimitsScreen
import dev.verrou.ui.settings.ScheduleScreen
import dev.verrou.ui.settings.SettingsScreen
import dev.verrou.ui.theme.VerrouTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

public class MainActivity : FragmentActivity() {

	private lateinit var verrou: Verrou

	private lateinit var unlocker: Unlocker

	private lateinit var biometrics: Biometrics

	private var unlocked: Boolean by mutableStateOf(false)

	private var external: Boolean = false

	private var unlockedAt: Long = 0L

	private var codeAt: Long = -30_000L

	private var prompted: Boolean = false

	private var permissions: PermissionState by mutableStateOf(PermissionState(false, false, false, false))

	private var debugging: Boolean by mutableStateOf(false)

	private var alerts: Boolean by mutableStateOf(true)

	private var shortcut: Boolean by mutableStateOf(false)

	private var editing: Boolean = false

	private var notificationAccess: Boolean by mutableStateOf(false)

	private var fallbackReady: Boolean by mutableStateOf(false)

	private var recovering: Boolean by mutableStateOf(false)

	private val screenReceiver: BroadcastReceiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context, intent: Intent) {
			this@MainActivity.verrou.screenOff.value = SystemClock.elapsedRealtime()
		}
	}

	private val notificationRequest = this.registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

	override fun onCreate(savedInstanceState: Bundle?) {
		this.enableEdgeToEdge()
		super.onCreate(savedInstanceState)
		this.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
			this.window.setHideOverlayWindows(true)
		} else {
			this.window.decorView.filterTouchesWhenObscured = true
		}
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
			this.setRecentsScreenshotEnabled(false)
		}
		this.verrou = Verrou.of(this)
		ContextCompat.registerReceiver(this, this.screenReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
		this.lifecycleScope.launch {
			this@MainActivity.repeatOnLifecycle(Lifecycle.State.RESUMED) {
				this.launch { this@MainActivity.verrou.screenOff.collect { this@MainActivity.relockIfStale() } }
				this.launch { this@MainActivity.verrou.elsewhere.collect { this@MainActivity.relockIfStale() } }
				while (true) {
					delay(5_000L)
					this@MainActivity.relockIfStale()
				}
			}
		}
		this.unlocker = Unlocker(this, this.verrou)
		this.biometrics = Biometrics(this, this.verrou)
		this.setContent {
			val state by this.verrou.store.current.collectAsStateWithLifecycle()
			val mode = state?.themeMode ?: ThemeMode.SYSTEM
			LaunchedEffect(mode) {
				if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
					this@MainActivity.getSystemService(UiModeManager::class.java).setApplicationNightMode(
						when (mode) {
							ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
							ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
							ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
						},
					)
				}
			}
			VerrouTheme(mode, state?.palette ?: Palette.DYNAMIC) {
				Surface(color = MaterialTheme.colorScheme.surface) {
					val current = state ?: return@Surface
					when {
						!current.onboarded -> this.Onboarding()
						!this.unlocked -> this.Gate(current)
						else -> this.App(current)
					}
				}
			}
		}
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
			this.findViewById<View>(android.R.id.content).setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES)
		}
	}

	override fun onResume() {
		super.onResume()
		this.external = false
		this.relockIfStale()
		this.refresh()
		val state = this.verrou.store.current.value ?: return
		if (state.onboarded) {
			this.verrou.noteAccessibilityOff(this)
			this.biometrics.check()
			FallbackService.start(this)
			if (!this.unlocked && !this.prompted && state.biometric && this.biometrics.isAvailable()) {
				this.prompted = true
				this.biometrics.authenticate(this.getString(R.string.app_name)) { this.unlockGate() }
			}
		}
	}

	override fun onDestroy() {
		this.unregisterReceiver(this.screenReceiver)
		super.onDestroy()
	}

	override fun dispatchTouchEvent(event: MotionEvent): Boolean {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && event.actionMasked == MotionEvent.ACTION_DOWN && event.flags and MotionEvent.FLAG_WINDOW_IS_OBSCURED != 0) {
			Toast.makeText(this, R.string.obscured_touch, Toast.LENGTH_LONG).show()
		}
		return super.dispatchTouchEvent(event)
	}

	override fun onStop() {
		super.onStop()
		if (!this.external && !this.isChangingConfigurations) {
			this.unlocked = false
			this.prompted = false
		}
		this.recovering = false
		this.external = false
	}

	private fun relockIfStale() {
		val now = SystemClock.elapsedRealtime()
		if (this.unlocked && (this.verrou.screenOff.value > this.unlockedAt || this.verrou.elsewhere.value > this.unlockedAt || (!this.editing && now - this.unlockedAt > 180_000L))) {
			this.unlocked = false
			this.prompted = false
		}
	}

	private fun refresh() {
		val permissions = this.verrou.permissions
		this.permissions = PermissionState(permissions.hasAccessibility(), permissions.hasOverlay(), permissions.hasBattery(), permissions.hasAdmin())
		this.notificationAccess = permissions.hasNotificationAccess()
		this.fallbackReady = permissions.hasUsageAccess()
		this.debugging = permissions.isDebuggingEnabled()
		this.alerts = permissions.hasAlerts()
		this.shortcut = permissions.hasShortcut()
		this.verrou.checkAlerts()
		this.verrou.checkNotificationAccess()
		this.verrou.checkSuspended(this)
		this.verrou.checkAutoTime(this)
	}

	private fun health(active: Boolean, state: VerrouState): Health = when {
		this.permissions.accessibility && !active -> Health.INTERRUPTED
		!this.permissions.accessibility && (!this.fallbackReady || !this.permissions.overlay) -> Health.OFF
		!this.permissions.accessibility -> Health.FALLBACK
		!this.alerts -> Health.SILENCED
		this.shortcut -> Health.SHORTCUT
		state.listenerGranted && !this.notificationAccess && state.locked.any { it in state.hiddenNotifications } -> Health.HIDING
		this.debugging -> Health.DEBUGGING
		else -> Health.ACTIVE
	}

	private fun openLink(uri: Uri) {
		try {
			this.startActivity(Intent(Intent.ACTION_VIEW, uri))
		} catch (_: ActivityNotFoundException) {
			return
		}
	}

	private fun openExternal(intent: Intent) {
		this.external = true
		try {
			this.startActivity(intent)
		} catch (_: ActivityNotFoundException) {
			this.startActivity(Intent(Settings.ACTION_SETTINGS))
		}
	}

	private fun markUnlocked(code: Boolean = true) {
		this.unlockedAt = SystemClock.elapsedRealtime()
		if (code) {
			this.codeAt = this.unlockedAt
		}
		this.unlocked = true
	}

	private fun unlockGate() {
		this.lifecycleScope.launch {
			this@MainActivity.unlocker.succeed(null)
			this@MainActivity.markUnlocked(false)
		}
	}

	private fun update(transform: (VerrouState) -> VerrouState) {
		this.verrou.store.launchUpdate { before ->
			val after = transform(before)
			after.copy(journal = this.verrou.journal.audit(before, after))
		}
	}

	private fun savePin(pin: CharArray, onSaved: () -> Unit) {
		this.lifecycleScope.launch {
			this@MainActivity.unlocker.replacePin(pin)
			onSaved()
		}
	}

	@Composable
	private fun Onboarding() {
		var step by rememberSaveable { mutableStateOf(Step.WELCOME) }
		var first by remember { mutableStateOf<CharArray?>(null) }
		var error by remember { mutableStateOf<String?>(null) }
		val mismatch = stringResource(R.string.code_mismatch)
		val biometric = this.biometrics.isAvailable()
		val steps = if (biometric) 4 else 3
		when (if (step == Step.CONFIRM && first == null) Step.CODE else step) {
			Step.WELCOME -> WelcomeScreen(onStart = {
				error = null
				step = Step.CODE
			}, onLimits = { step = Step.LIMITS })
			Step.LIMITS -> {
				BackHandler { step = Step.WELCOME }
				LimitsScreen(Build.VERSION.SDK_INT >= 35, onBack = { step = Step.WELCOME }, onPrivateSpace = { this.openExternal(Intent(Settings.ACTION_SECURITY_SETTINGS)) })
			}
			Step.CODE -> {
				BackHandler { step = Step.WELCOME }
				CodeScreen(stringResource(R.string.onboarding_step, 1, steps), stringResource(R.string.code_title), stringResource(R.string.code_subtitle), { step = Step.WELCOME }, null, error) { pin ->
					first = pin
					error = null
					step = Step.CONFIRM
				}
			}
			Step.CONFIRM -> {
				BackHandler { step = Step.CODE }
				CodeScreen(stringResource(R.string.onboarding_step, 1, steps), stringResource(R.string.code_confirm_title), stringResource(R.string.code_confirm_subtitle), { step = Step.CODE }, first?.size, null) { pin ->
					val expected = first
					if (expected != null && expected.contentEquals(pin)) {
						expected.fill(' ')
						this.savePin(pin) { step = if (biometric) Step.BIOMETRIC else Step.RECOVERY }
					} else {
						error = mismatch
						step = Step.CODE
					}
				}
			}
			Step.BIOMETRIC -> {
				BackHandler { }
				BiometricScreen(
					step = stringResource(R.string.onboarding_step, 2, steps),
					face = this.biometrics.hasFace(),
					onEnable = {
						this.biometrics.enroll(this.getString(R.string.app_name)) {
							this.update { it.copy(biometric = true) }
							step = Step.RECOVERY
						}
					},
					onSkip = { step = Step.RECOVERY },
				)
			}
			Step.RECOVERY -> {
				RecoverySetupFlow(
					verrou = this.verrou,
					current = this.verrou.store.current.collectAsStateWithLifecycle().value?.recovery,
					step = stringResource(R.string.onboarding_step, steps - 1, steps),
					biometricAvailable = biometric && !this.biometrics.hasFace(),
					deviceSecure = this.biometrics.isDeviceSecure(),
					onBack = { step = if (biometric) Step.BIOMETRIC else Step.CODE },
					onEnrollBiometric = { next -> this.biometrics.enroll(this.getString(R.string.app_name)) { next() } },
				) { recovery ->
					this.update { it.copy(recovery = recovery) }
					step = Step.PERMISSIONS
				}
			}
			Step.PERMISSIONS -> {
				BackHandler { step = Step.RECOVERY }
				PermissionsScreen(
					state = this.permissions,
					steps = steps,
					onBack = { step = Step.RECOVERY },
					onAccessibility = { this.openExternal(this.verrou.permissions.accessibilityIntent()) },
					onOverlay = { this.openExternal(this.verrou.permissions.overlayIntent()) },
					onAdmin = { this.openExternal(this.verrou.permissions.adminIntent()) },
					onBattery = { this.openExternal(this.verrou.permissions.batteryIntent()) },
					onAppDetails = { this.openExternal(this.verrou.permissions.appDetailsIntent()) },
					onFinish = {
						if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
							this.notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
						}
						this.markUnlocked()
						this.update { it.copy(onboarded = true) }
					},
				)
			}
		}
	}

	@Composable
	private fun Gate(state: VerrouState) {
		val pin = state.pin ?: return
		if (this.recovering) {
			RecoveryFlow(
				recovery = state.recovery ?: Recovery(),
				unlocker = this.unlocker,
				biometricReady = this.biometrics.isReady() && !this.biometrics.hasFace(),
				deviceSecure = this.biometrics.isDeviceSecure(),
				onBiometric = { ok -> this.biometrics.authenticate(this.getString(R.string.app_name), R.string.action_cancel) { ok() } },
				onDeviceCredential = { ok -> this.biometrics.deviceCredential(this.getString(R.string.app_name)) { ok() } },
				onCancel = { this.recovering = false },
			) { newPin, method ->
				this.lifecycleScope.launch {
					this@MainActivity.unlocker.replacePin(newPin, false)
					this@MainActivity.unlocker.succeed(null, method)
					this@MainActivity.recovering = false
					this@MainActivity.markUnlocked()
				}
			}
			return
		}
		UnlockScreen(
			title = stringResource(R.string.app_name),
			icon = null,
			pinLength = pin.length,
			shuffle = state.shuffle,
			unlocker = this.unlocker,
			packageName = null,
			onBiometric = if (state.biometric && this.biometrics.isAvailable()) ({ this.biometrics.authenticate(this.getString(R.string.app_name)) { this.unlockGate() } }) else null,
			onForgot = { this.recovering = true },
			onUnlocked = { this.markUnlocked() },
		)
	}

	@Composable
	private fun App(state: VerrouState) {
		val active by this.verrou.accessibilityActive.collectAsStateWithLifecycle()
		val stack = remember { mutableStateListOf<Route>(Route.Home) }
		val search = rememberTextFieldState()
		val list = rememberLazyListState()
		var sheet by remember { mutableStateOf<AppCatalog.App?>(null) }
		val route = stack.last()
		if (stack.size > 1) {
			BackHandler { stack.removeAt(stack.size - 1) }
		}
		val back = { if (stack.size > 1) stack.removeAt(stack.size - 1) }
		var forced by remember { mutableStateOf(false) }
		var confirmed by remember { mutableStateOf(false) }
		LaunchedEffect(state.recovery == null) {
			if (state.recovery == null && !forced) {
				confirmed = SystemClock.elapsedRealtime() - this@MainActivity.codeAt < 30_000L
				forced = true
			}
		}
		SideEffect {
			this@MainActivity.editing = forced || route == Route.Recovery || route == Route.ChangeCode
		}
		if (forced && !confirmed) {
			val pin = state.pin ?: return
			UnlockScreen(
				title = stringResource(R.string.confirm_code_title),
				icon = null,
				pinLength = pin.length,
				shuffle = state.shuffle,
				unlocker = this.unlocker,
				packageName = null,
				onBiometric = null,
				onForgot = null,
				onUnlocked = {
					this.markUnlocked()
					confirmed = true
				},
			)
			return
		}
		if (forced) {
			RecoverySetupFlow(
				verrou = this.verrou,
				current = null,
				step = null,
				biometricAvailable = this.biometrics.canRecover(),
				deviceSecure = this.biometrics.isDeviceSecure(),
				onBack = null,
				onEnrollBiometric = { next -> this.biometrics.enroll(this.getString(R.string.app_name)) { next() } },
			) { recovery ->
				this.update { it.copy(recovery = recovery) }
				forced = false
			}
			return
		}
		when (route) {
			Route.Home -> HomeScreen(
				state = state,
				catalog = this.verrou.catalog,
				health = this.health(active, state),
				notificationAccess = this.notificationAccess,
				onToggle = { packageName, locked -> this.setLocked(packageName, locked) },
				onOpenApp = { sheet = it },
				onFix = {
					val intent = when (this.health(active, state)) {
						Health.SILENCED -> this.verrou.permissions.alertsIntent()
						Health.HIDING -> this.verrou.permissions.notificationAccessIntent()
						else -> this.verrou.permissions.accessibilityIntent()
					}
					this.openExternal(intent)
				},
				onJournal = { stack += Route.Journal },
				onSettings = { stack += Route.Settings },
				search = search,
				list = list,
			)
			Route.Settings -> SettingsScreen(
				state = state,
				biometricAvailable = this.biometrics.isAvailable(),
				face = this.biometrics.hasFace(),
				fallbackReady = this.fallbackReady,
				version = this.packageManager.getPackageInfo(this.packageName, 0).versionName.orEmpty(),
				onBack = { back() },
				onUpdate = { this.update(it) },
				onBiometric = { enabled ->
					if (enabled) {
						stack += Route.Confirm(Route.EnableBiometric)
					} else {
						if (state.recovery?.biometric != true) {
							this.verrou.keys.deleteBiometricKey()
						}
						this.update { it.copy(biometric = false) }
					}
				},
				admin = this.permissions.admin,
				onAdmin = { enabled ->
					if (enabled) {
						this.openExternal(this.verrou.permissions.adminIntent())
					} else {
						stack += Route.Confirm(Route.DisableAdmin)
					}
				},
				onReinforced = { enabled ->
					if (enabled) {
						this.update { it.copy(reinforced = true) }
					} else {
						stack += Route.Confirm(Route.DisableReinforced)
					}
				},
				onChangeCode = { stack += Route.Confirm(Route.ChangeCode) },
				onRecovery = { stack += Route.Confirm(Route.Recovery) },
				onFallback = { this.openExternal(this.verrou.permissions.usageAccessIntent()) },
				onLimits = { stack += Route.Limits },
				onSource = { this.openLink(Uri.parse("https://github.com/Zeldown/Verrou")) },
			)
			Route.Journal -> JournalScreen(state.journal, this.verrou.catalog) { back() }
			Route.Limits -> LimitsScreen(Build.VERSION.SDK_INT >= 35, onBack = { back() }, onPrivateSpace = { this.openExternal(Intent(Settings.ACTION_SECURITY_SETTINGS)) })
			Route.ChangeCode -> this.ChangeCode { back() }
			Route.EnableBiometric -> LaunchedEffect(Unit) {
				back()
				this@MainActivity.biometrics.enroll(this@MainActivity.getString(R.string.app_name)) {
					this@MainActivity.update { it.copy(biometric = true, journal = this@MainActivity.verrou.journal.append(it.journal, JournalType.BIOMETRIC_ON, null)) }
				}
			}
			Route.DisableAdmin -> LaunchedEffect(Unit) {
				back()
				this@MainActivity.verrou.adminRemovedAt = SystemClock.elapsedRealtime()
				this@MainActivity.verrou.permissions.removeAdmin()
				this@MainActivity.lifecycleScope.launch {
					delay(500L)
					this@MainActivity.refresh()
				}
			}
			Route.DisableReinforced -> LaunchedEffect(Unit) {
				back()
				this@MainActivity.update { it.copy(reinforced = false, journal = this@MainActivity.verrou.journal.append(it.journal, JournalType.REINFORCED_OFF, null)) }
			}
			is Route.Confirm -> {
				val pin = state.pin ?: return
				UnlockScreen(
					title = stringResource(R.string.confirm_code_title),
					icon = null,
					pinLength = pin.length,
					shuffle = state.shuffle,
					unlocker = this.unlocker,
					packageName = null,
					onBiometric = null,
					onForgot = null,
					onUnlocked = {
						this.markUnlocked()
						stack[stack.size - 1] = route.next
					},
					onBack = { back() },
				)
			}
			Route.Recovery -> RecoverySetupFlow(
				verrou = this.verrou,
				current = state.recovery,
				step = null,
				biometricAvailable = this.biometrics.canRecover(),
				deviceSecure = this.biometrics.isDeviceSecure(),
				onBack = { back() },
				onEnrollBiometric = { next -> this.biometrics.enroll(this.getString(R.string.app_name)) { next() } },
			) { recovery ->
				this.update { it.copy(recovery = recovery) }
				back()
			}
			is Route.Schedule -> ScheduleScreen(this.verrou.catalog.label(route.packageName), state.schedules[route.packageName].orEmpty(), onBack = { back() }) { schedules ->
				this.update { current ->
					val all = if (schedules.isEmpty()) current.schedules - route.packageName else current.schedules + (route.packageName to schedules)
					current.copy(schedules = all)
				}
			}
		}
		val selected = sheet
		if (selected != null && route == Route.Home) {
			AppSheet(
				app = selected,
				catalog = this.verrou.catalog,
				state = state,
				notificationAccess = this.notificationAccess,
				onDismiss = { sheet = null },
				onToggle = { this.setLocked(selected.packageName, it) },
				onHideNotifications = { hide ->
					if (this.notificationAccess) {
						this.update { it.copy(hiddenNotifications = if (hide) it.hiddenNotifications + selected.packageName else it.hiddenNotifications - selected.packageName) }
					} else {
						this.update { it.copy(hiddenNotifications = it.hiddenNotifications + selected.packageName) }
						this.openExternal(this.verrou.permissions.notificationAccessIntent())
					}
				},
				onSchedule = {
					sheet = null
					stack += Route.Schedule(selected.packageName)
				},
			)
		}
	}

	@Composable
	private fun ChangeCode(onDone: () -> Unit) {
		var first by remember { mutableStateOf<CharArray?>(null) }
		var error by remember { mutableStateOf<String?>(null) }
		val mismatch = stringResource(R.string.code_mismatch)
		val expected = first
		if (expected == null) {
			CodeScreen(null, stringResource(R.string.code_new_title), stringResource(R.string.code_subtitle), onDone, null, error) { pin ->
				first = pin
				error = null
			}
		} else {
			BackHandler { first = null }
			CodeScreen(null, stringResource(R.string.code_confirm_title), stringResource(R.string.code_confirm_subtitle), { first = null }, expected.size, null) { pin ->
				if (expected.contentEquals(pin)) {
					expected.fill(' ')
					this.savePin(pin, onDone)
				} else {
					error = mismatch
					first = null
				}
			}
		}
	}

	private fun setLocked(packageName: String, locked: Boolean) {
		this.update { state ->
			state.copy(
				locked = if (locked) state.locked + packageName else state.locked - packageName,
				hiddenNotifications = if (locked) state.hiddenNotifications + packageName else state.hiddenNotifications,
				journal = this.verrou.journal.append(state.journal, if (locked) JournalType.APP_LOCKED else JournalType.APP_UNLOCKED, packageName),
			)
		}
	}

	private enum class Step {
		WELCOME,
		LIMITS,
		CODE,
		CONFIRM,
		BIOMETRIC,
		RECOVERY,
		PERMISSIONS,
	}

	private sealed interface Route {
		data object Home : Route
		data object Settings : Route
		data object Journal : Route
		data object Limits : Route
		data object ChangeCode : Route
		data object Recovery : Route
		data object EnableBiometric : Route
		data object DisableReinforced : Route
		data object DisableAdmin : Route
		data class Confirm(val next: Route) : Route
		data class Schedule(val packageName: String) : Route
	}
}