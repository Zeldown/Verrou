package dev.verrou.ui.lock

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.verrou.R
import dev.verrou.Verrou
import dev.verrou.data.Palette
import dev.verrou.data.Recovery
import dev.verrou.data.ThemeMode
import dev.verrou.lock.Guard
import dev.verrou.lock.Unlocker
import dev.verrou.ui.recovery.RecoveryFlow
import dev.verrou.ui.theme.VerrouTheme
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

public class LockActivity : FragmentActivity() {

	private lateinit var verrou: Verrou

	private lateinit var unlocker: Unlocker

	private lateinit var biometrics: Biometrics

	private var target: String? by mutableStateOf(null)

	private var prompted: String? = null

	private var succeeded: Boolean = false

	private var recovering: Boolean by mutableStateOf(false)

	override fun onCreate(savedInstanceState: Bundle?) {
		this.enableEdgeToEdge()
		super.onCreate(savedInstanceState)
		this.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
		this.setShowWhenLocked(this.getSystemService(PowerManager::class.java).isInteractive)
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
			this.window.setHideOverlayWindows(true)
		} else {
			this.window.decorView.filterTouchesWhenObscured = true
		}
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
			this.setRecentsScreenshotEnabled(false)
		}
		this.verrou = Verrou.of(this)
		this.unlocker = Unlocker(this, this.verrou)
		this.biometrics = Biometrics(this, this.verrou)
		this.target = this.intent.getStringExtra(LockActivity.EXTRA_TARGET)
		this.onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
			override fun handleOnBackPressed() {
				this@LockActivity.leave()
			}
		})
		this.setContent {
			val state by this.verrou.store.current.collectAsStateWithLifecycle()
			VerrouTheme(state?.themeMode ?: ThemeMode.SYSTEM, state?.palette ?: Palette.DYNAMIC) {
				val current = state ?: return@VerrouTheme
				val target = this.target ?: return@VerrouTheme
				val pin = current.pin ?: return@VerrouTheme
				val biometric = current.biometric && this.biometrics.isAvailable() && !this.isSensitive(target)
				Surface(color = MaterialTheme.colorScheme.surface) {
					if (this.recovering) {
						RecoveryFlow(
							recovery = current.recovery ?: Recovery(),
							unlocker = this.unlocker,
							biometricReady = this.biometrics.isReady() && !this.biometrics.hasFace(),
							deviceSecure = this.biometrics.isDeviceSecure(),
							onBiometric = { ok -> this.biometrics.authenticate(this.title(target), R.string.action_cancel) { ok() } },
							onDeviceCredential = { ok -> this.biometrics.deviceCredential(this.title(target)) { ok() } },
							onCancel = { this.recovering = false },
						) { newPin, method ->
							this.lifecycleScope.launch {
								withContext(NonCancellable) {
									this@LockActivity.unlocker.replacePin(newPin, false)
									this@LockActivity.unlocker.succeed(target, method)
								}
								this@LockActivity.recovering = false
								this@LockActivity.unlocked()
							}
						}
						return@Surface
					}
					key(target) {
						UnlockScreen(
							title = this.title(target),
							icon = if (target == Guard.RECENTS || target == Guard.SHORTCUTS || target == Guard.PICKER) null else this.verrou.catalog.icon(target),
							pinLength = pin.length,
							shuffle = current.shuffle,
							unlocker = this.unlocker,
							packageName = target,
							onBiometric = if (biometric) ({ this.promptBiometric(target) }) else null,
							onForgot = { this.recovering = true },
							onUnlocked = { this.unlocked() },
						)
					}
				}
			}
		}
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
			this.findViewById<View>(android.R.id.content).setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES)
		}
	}

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		this.setIntent(intent)
		this.succeeded = false
		this.setShowWhenLocked(this.getSystemService(PowerManager::class.java).isInteractive)
		this.target = intent.getStringExtra(LockActivity.EXTRA_TARGET)
	}

	override fun onResume() {
		super.onResume()
		this.setShowWhenLocked(true)
		this.verrou.checkScreenLock(this)
		val target = this.target ?: return
		val state = this.verrou.store.current.value ?: return
		if (!this.recovering && state.biometric && this.prompted != target && this.biometrics.isAvailable() && !this.isSensitive(target)) {
			this.prompted = target
			this.promptBiometric(target)
		}
	}

	override fun onWindowFocusChanged(hasFocus: Boolean) {
		super.onWindowFocusChanged(hasFocus)
		this.verrou.lockWindow.value = if (hasFocus) this.windowManager.currentWindowMetrics.bounds else null
	}

	override fun dispatchTouchEvent(event: MotionEvent): Boolean {
		if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && event.actionMasked == MotionEvent.ACTION_DOWN && event.flags and MotionEvent.FLAG_WINDOW_IS_OBSCURED != 0) {
			Toast.makeText(this, R.string.obscured_touch, Toast.LENGTH_LONG).show()
		}
		return super.dispatchTouchEvent(event)
	}

	override fun onStop() {
		super.onStop()
		this.verrou.lockWindow.value = null
		if (!this.getSystemService(PowerManager::class.java).isInteractive) {
			this.setShowWhenLocked(false)
			this.prompted = null
			this.recovering = false
		} else if (!this.isChangingConfigurations) {
			if (!this.succeeded) {
				this.verrou.elsewhere.value = SystemClock.elapsedRealtime()
			}
			this.prompted = null
			this.recovering = false
			this.finish()
		}
	}

	private fun isSensitive(target: String): Boolean = target == Guard.SHORTCUTS || target in Guard.PERMISSION_CONTROLLERS || target in this.verrou.system.packages

	private fun title(target: String): String = this.verrou.catalog.label(target)

	private fun promptBiometric(target: String) {
		this.biometrics.authenticate(this.title(target)) {
			this.lifecycleScope.launch {
				this@LockActivity.unlocker.succeed(target)
				this@LockActivity.unlocked()
			}
		}
	}

	private fun unlocked() {
		this.succeeded = true
		val target = this.target
		if (target != null && this.intent.getBooleanExtra(LockActivity.EXTRA_REOPEN, false)) {
			this.packageManager.getLaunchIntentForPackage(target)?.let { this.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
		}
		this.finish()
	}

	private fun leave() {
		this.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
		this.finish()
	}

	public companion object {
		private const val EXTRA_TARGET: String = "dev.verrou.extra.TARGET"

		private const val EXTRA_REOPEN: String = "dev.verrou.extra.REOPEN"

		public fun intent(context: Context, target: String, reopen: Boolean = false): Intent = Intent(context, LockActivity::class.java)
			.putExtra(LockActivity.EXTRA_TARGET, target)
			.putExtra(LockActivity.EXTRA_REOPEN, reopen)
			.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
	}
}