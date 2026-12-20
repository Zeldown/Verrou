package dev.verrou.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

public class KeystoreKeys {

	private val store: KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { this.load(null) }

	public fun stateKey(): SecretKey = this.key("verrou.state", KeyProperties.KEY_ALGORITHM_AES, false) { alias ->
		KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
			.setBlockModes(KeyProperties.BLOCK_MODE_GCM)
			.setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
			.setKeySize(256)
	}

	public fun pepperKey(): SecretKey = this.key("verrou.pepper", KeyProperties.KEY_ALGORITHM_HMAC_SHA256, true) { alias ->
		KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
			.setDigests(KeyProperties.DIGEST_SHA256)
	}

	public fun createBiometricKey() {
		this.deleteBiometricKey()
		this.key("verrou.biometric", KeyProperties.KEY_ALGORITHM_AES, false) { alias ->
			KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT)
				.setBlockModes(KeyProperties.BLOCK_MODE_GCM)
				.setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
				.setKeySize(256)
				.setUserAuthenticationRequired(true)
				.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
				.setInvalidatedByBiometricEnrollment(true)
		}
	}

	public fun deleteBiometricKey() {
		if (this.store.containsAlias("verrou.biometric")) {
			this.store.deleteEntry("verrou.biometric")
		}
	}

	public fun biometricCipher(): Cipher? {
		val key = this.store.getKey("verrou.biometric", null) as? SecretKey ?: return null
		val cipher = Cipher.getInstance("AES/GCM/NoPadding")
		return try {
			cipher.init(Cipher.ENCRYPT_MODE, key)
			cipher
		} catch (_: KeyPermanentlyInvalidatedException) {
			this.deleteBiometricKey()
			null
		}
	}

	private fun key(alias: String, algorithm: String, strongBox: Boolean, spec: (String) -> KeyGenParameterSpec.Builder): SecretKey {
		val existing = this.store.getKey(alias, null) as? SecretKey
		if (existing != null) {
			return existing
		}
		if (strongBox) {
			try {
				return this.generate(algorithm, spec(alias).setIsStrongBoxBacked(true).build())
			} catch (_: StrongBoxUnavailableException) {
			}
		}
		return this.generate(algorithm, spec(alias).build())
	}

	private fun generate(algorithm: String, spec: KeyGenParameterSpec): SecretKey {
		val generator = KeyGenerator.getInstance(algorithm, "AndroidKeyStore")
		generator.init(spec)
		return generator.generateKey()
	}
}