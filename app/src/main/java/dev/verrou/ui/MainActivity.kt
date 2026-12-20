package dev.verrou.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.verrou.R
import dev.verrou.Verrou
import dev.verrou.data.JournalType
import dev.verrou.data.Palette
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
import dev.verrou.ui.settings.JournalScreen
import dev.verrou.ui.settings.LimitsScreen
import dev.verrou.ui.settings.ScheduleScreen
import dev.verrou.ui.settings.SettingsScreen
import dev.verrou.ui.theme.VerrouTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

public class MainActivity : FragmentActivity() {

	private lateinit var verrou: Verrou

	private lateinit var unlocker: Unlocker

	private lateinit var biometrics: Biometrics

	private var unlocked: Boolean by mutableStateOf(false)

	private var external: Boolean = false

	private var prompted: Boolean = false

	private var permissions: PermissionState by mutableStateOf(PermissionState(false, false, false))

	private var health: Health by mutableStateOf(Health.ACTIVE)

	private var notificationAccess: Boolean by mutableStateOf(false)

	private var fallbackReady: Boolean by mutableStateOf(false)

	private var recovering: Boolean by mutableStateOf(false)

	private val notificationRequest = this.registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

	override fun onCreate(savedInstanceState: Bundle?) {
		this.enableEdgeToEdge()
		super.onCreate(savedInstanceState)
		this.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
			this.window.setHideOverlayWindows(true)
		}
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
			this.setRecentsScreenshotEnabled(false)
		}
		this.window.decorView.filterTouchesWhenObscured = true
		this.verrou = Verrou.of(this)
		this.unlocker = Unlocker(this, this.verrou)
		this.biometrics = Biometrics(this, this.verrou)
		this.setContent {
			val state by this.verrou.store.current.collectAsStateWithLifecycle()
			VerrouTheme(state?.themeMode ?: ThemeMode.SYSTEM, state?.palette ?: Palette.DYNAMIC) {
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
	}

	override fun onResume() {
		super.onResume()
		this.refresh()
		val state = this.verrou.store.current.value ?: return
		if (state.onboarded) {
			FallbackService.start(this)
			if (!this.unlocked && !this.prompted && state.biometric && state.failures < 20 && this.biometrics.isAvailable()) {
				this.prompted = true
				this.biometrics.authenticate(this.getString(R.string.app_name)) { this.unlockGate() }
			}
		}
	}

	override fun onStop() {
		super.onStop()
		if (!this.external && !this.isChangingConfigurations) {
			this.unlocked = false
			this.prompted = false
		}
		this.external = false
	}

	private fun refresh() {
		val permissions = this.verrou.permissions
		this.permissions = PermissionState(permissions.hasAccessibility(), permissions.hasOverlay(), permissions.hasBattery())
		this.notificationAccess = permissions.hasNotificationAccess()
		this.fallbackReady = permissions.hasUsageAccess()
		this.health = when {
			!this.permissions.accessibility && !this.fallbackReady -> Health.OFF
			!this.permissions.accessibility -> Health.FALLBACK
			permissions.isDebuggingEnabled() -> Health.DEBUGGING
			else -> Health.ACTIVE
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

	private fun unlockGate() {
		this.lifecycleScope.launch {
			this@MainActivity.unlocker.succeed(null)
			this@MainActivity.unlocked = true
		}
	}

	private fun update(transform: (VerrouState) -> VerrouState) {
		this.verrou.store.launchUpdate(transform)
	}

	private fun savePin(pin: CharArray, onSaved: () -> Unit) {
		this.lifecycleScope.launch {
			val record = withContext(Dispatchers.Default) { this@MainActivity.verrou.hasher.create(pin) }
			pin.fill(' ')
			this@MainActivity.verrou.store.update { it.copy(pin = record, failures = 0, lockout = null, journal = this@MainActivity.verrou.journal.append(it.journal, JournalType.PIN_CHANGED, null)) }
			onSaved()
		}
	}

	@Composable
	private fun Onboarding() {
		var step by remember { mutableStateOf(Step.WELCOME) }
		var first by remember { mutableStateOf<CharArray?>(null) }
		var error by remember { mutableStateOf<String?>(null) }
		val mismatch = stringResource(R.string.code_mismatch)
		val steps = if (this.biometrics.isAvailable()) 3 else 2
		when (step) {
			Step.WELCOME -> WelcomeScreen(onStart = { step = Step.CODE }, onLimits = { step = Step.LIMITS })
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
						this.savePin(pin) { step = if (this.biometrics.isAvailable()) Step.BIOMETRIC else Step.PERMISSIONS }
					} else {
						error = mismatch
						step = Step.CODE
					}
				}
			}
			Step.BIOMETRIC -> BiometricScreen(
				onEnable = {
					this.biometrics.enroll(this.getString(R.string.app_name)) {
						this.update { it.copy(biometric = true) }
						step = Step.PERMISSIONS
					}
				},
				onSkip = { step = Step.PERMISSIONS },
			)
			Step.PERMISSIONS -> {
				BackHandler { }
				PermissionsScreen(
					state = this.permissions,
					steps = steps,
					onBack = { step = if (this.biometrics.isAvailable()) Step.BIOMETRIC else Step.CODE },
					onAccessibility = { this.openExternal(this.verrou.permissions.accessibilityIntent()) },
					onOverlay = { this.openExternal(this.verrou.permissions.overlayIntent()) },
					onBattery = { this.openExternal(this.verrou.permissions.batteryIntent()) },
					onAppDetails = { this.openExternal(this.verrou.permissions.appDetailsIntent()) },
					onFinish = {
						if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
							this.notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
						}
						this.unlocked = true
						this.update { it.copy(onboarded = true) }
					},
				)
			}
		}
	}

	@Composable
	private fun Gate(state: VerrouState) {
		val pin = state.pin ?: return
		UnlockScreen(
			title = stringResource(R.string.app_name),
			icon = null,
			pinLength = pin.length,
			shuffle = state.shuffle,
			failures = state.failures,
			unlocker = this.unlocker,
			packageName = null,
			onBiometric = if (state.biometric && this.biometrics.isAvailable()) ({ this.biometrics.authenticate(this.getString(R.string.app_name)) { this.unlockGate() } }) else null,
			onDeviceCredential = {
				if (this.biometrics.isDeviceSecure()) {
					this.biometrics.deviceCredential(this.getString(R.string.app_name)) {
						this.lifecycleScope.launch {
							this@MainActivity.unlocker.succeed(null, true)
							this@MainActivity.recovering = true
							this@MainActivity.unlocked = true
						}
					}
				}
			},
			onUnlocked = { this.unlocked = true },
		)
	}

	@Composable
	private fun App(state: VerrouState) {
		val stack = remember { mutableStateListOf<Route>(Route.Home) }
		var sheet by remember { mutableStateOf<AppCatalog.App?>(null) }
		LaunchedEffect(this.recovering) {
			if (this@MainActivity.recovering) {
				this@MainActivity.recovering = false
				stack += Route.ChangeCode
			}
		}
		val route = stack.last()
		if (stack.size > 1) {
			BackHandler { stack.removeAt(stack.size - 1) }
		}
		val back = { if (stack.size > 1) stack.removeAt(stack.size - 1) }
		when (route) {
			Route.Home -> HomeScreen(
				state = state,
				catalog = this.verrou.catalog,
				health = this.health,
				onToggle = { packageName, locked -> this.setLocked(packageName, locked) },
				onOpenApp = { sheet = it },
				onFix = { this.openExternal(this.verrou.permissions.accessibilityIntent()) },
				onJournal = { stack += Route.Journal },
				onSettings = { stack += Route.Settings },
			)
			Route.Settings -> SettingsScreen(
				state = state,
				biometricAvailable = this.biometrics.isAvailable(),
				fallbackReady = this.fallbackReady,
				version = this.packageManager.getPackageInfo(this.packageName, 0).versionName.orEmpty(),
				onBack = { back() },
				onUpdate = { this.update(it) },
				onBiometric = { enabled ->
					if (enabled) {
						this.biometrics.enroll(this.getString(R.string.app_name)) { this.update { it.copy(biometric = true) } }
					} else {
						this.verrou.keys.deleteBiometricKey()
						this.update { it.copy(biometric = false) }
					}
				},
				onChangeCode = { stack += Route.ChangeCode },
				onFallback = { this.openExternal(this.verrou.permissions.usageAccessIntent()) },
				onLimits = { stack += Route.Limits },
				onSource = { this.openExternal(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Zeldown/Verrou"))) },
			)
			Route.Journal -> JournalScreen(state.journal, this.verrou.catalog) { back() }
			Route.Limits -> LimitsScreen(Build.VERSION.SDK_INT >= 35, onBack = { back() }, onPrivateSpace = { this.openExternal(Intent(Settings.ACTION_SECURITY_SETTINGS)) })
			Route.ChangeCode -> this.ChangeCode { back() }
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
					this.update { it.copy(hiddenNotifications = if (hide) it.hiddenNotifications + selected.packageName else it.hiddenNotifications - selected.packageName) }
					if (hide && !this.notificationAccess) {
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
		PERMISSIONS,
	}

	private sealed interface Route {
		data object Home : Route
		data object Settings : Route
		data object Journal : Route
		data object Limits : Route
		data object ChangeCode : Route
		data class Schedule(val packageName: String) : Route
	}
}