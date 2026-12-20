package dev.verrou.ui.lock

import android.app.KeyguardManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import dev.verrou.R
import dev.verrou.Verrou
import dev.verrou.ui.recovery.methods
import java.security.GeneralSecurityException

public class Biometrics(private val activity: FragmentActivity, private val verrou: Verrou) {

	public fun isAvailable(): Boolean = BiometricManager.from(this.activity).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

	public fun isReady(): Boolean = this.isAvailable() && this.verrou.keys.biometricCipher() != null

	public fun isDeviceSecure(): Boolean = this.activity.getSystemService(KeyguardManager::class.java).isDeviceSecure

	public fun authenticate(title: String, onSuccess: () -> Unit) {
		val cipher = this.verrou.keys.biometricCipher()
		if (cipher == null) {
			this.verrou.store.launchUpdate { state ->
				val recovery = state.recovery?.copy(biometric = false)
				state.copy(biometric = false, recovery = recovery?.takeIf { it.methods().isNotEmpty() })
			}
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
			.setNegativeButtonText(this.activity.getString(R.string.lock_use_code))
			.setAllowedAuthenticators(BIOMETRIC_STRONG)
			.setConfirmationRequired(false)
			.build()
		prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
	}

	public fun enroll(title: String, onSuccess: () -> Unit) {
		this.verrou.keys.createBiometricKey()
		this.authenticate(title, onSuccess)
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