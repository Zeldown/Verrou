package dev.verrou.ui.lock

import android.app.KeyguardManager
import android.content.pm.PackageManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import dev.verrou.R
import dev.verrou.Verrou
import dev.verrou.data.JournalType
import dev.verrou.ui.recovery.methods
import dev.verrou.util.Notifications
import java.security.GeneralSecurityException

public class Biometrics(private val activity: FragmentActivity, private val verrou: Verrou) {

	public fun isAvailable(): Boolean = BiometricManager.from(this.activity).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

	public fun isReady(): Boolean {
		if (!this.isAvailable()) {
			return false
		}
		if (this.verrou.keys.biometricCipher() != null) {
			return true
		}
		this.invalidate()
		return false
	}

	public fun check() {
		if (this.verrou.keys.biometricCipher() == null) {
			this.invalidate()
		}
		this.verrou.checkScreenLock(this.activity)
		if (this.hasFace() && this.verrou.store.now().recovery?.biometric == true) {
			this.verrou.store.launchUpdate { current ->
				val recovery = current.recovery?.copy(biometric = false)
				current.copy(recovery = recovery?.takeIf { it.methods().isNotEmpty() }, journal = this.verrou.journal.append(current.journal, JournalType.RECOVERY_CHANGED, null))
			}
		}
	}

	public fun hasFace(): Boolean = this.activity.packageManager.hasSystemFeature(PackageManager.FEATURE_FACE) || this.activity.packageManager.hasSystemFeature(PackageManager.FEATURE_IRIS)

	public fun canRecover(): Boolean = this.isAvailable() && !this.hasFace()

	public fun isDeviceSecure(): Boolean = this.activity.getSystemService(KeyguardManager::class.java).isDeviceSecure

	public fun authenticate(title: String, negative: Int = R.string.lock_use_code, onSuccess: () -> Unit) {
		val cipher = this.verrou.keys.biometricCipher()
		if (cipher == null) {
			this.invalidate()
			return
		}
		val prompt = BiometricPrompt(this.activity, this.activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
			override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
				val proof = result.cryptoObject?.cipher ?: return
				try {
					proof.doFinal(ByteArray(16))
				} catch (_: GeneralSecurityException) {
					return
				}
				onSuccess()
			}
		})
		val info = BiometricPrompt.PromptInfo.Builder()
			.setTitle(title)
			.setNegativeButtonText(this.activity.getString(negative))
			.setAllowedAuthenticators(BIOMETRIC_STRONG)
			.setConfirmationRequired(true)
			.build()
		prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
	}

	public fun enroll(title: String, onSuccess: () -> Unit) {
		this.verrou.keys.createBiometricKey()
		this.authenticate(title, R.string.action_cancel, onSuccess)
	}

	private fun invalidate() {
		if (this.verrou.keys.hasBiometricKey()) {
			return
		}
		val state = this.verrou.store.now()
		if (!state.biometric && state.recovery?.biometric != true) {
			return
		}
		val enrolled = this.isAvailable()
		if (enrolled) {
			Notifications(this.activity).alertFingerprint()
		}
		this.verrou.store.launchUpdate { current ->
			val recovery = current.recovery?.copy(biometric = false)
			val journal = if (enrolled) this.verrou.journal.append(current.journal, JournalType.FINGERPRINT_ADDED, null) else current.journal
			current.copy(biometric = false, recovery = recovery?.takeIf { it.methods().isNotEmpty() }, journal = journal)
		}
	}

	public fun deviceCredential(title: String, onSuccess: () -> Unit) {
		val prompt = BiometricPrompt(this.activity, this.activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
			override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
				onSuccess()
			}
		})
		val info = BiometricPrompt.PromptInfo.Builder()
			.setTitle(title)
			.setSubtitle(this.activity.getString(R.string.lock_device_credential_subtitle))
			.setAllowedAuthenticators(DEVICE_CREDENTIAL)
			.build()
		prompt.authenticate(info)
	}
}