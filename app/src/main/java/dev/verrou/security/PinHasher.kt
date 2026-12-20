package dev.verrou.security

import dev.verrou.data.PinRecord
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters

public class PinHasher(private val keys: KeystoreKeys) {

	private val random: SecureRandom = SecureRandom()

	public fun create(pin: CharArray): PinRecord {
		val salt = ByteArray(16)
		this.random.nextBytes(salt)
		val encoder = Base64.getEncoder()
		return PinRecord(encoder.encodeToString(salt), pin.size, encoder.encodeToString(this.digest(pin, salt)))
	}

	public fun verify(pin: CharArray, record: PinRecord): Boolean {
		if (pin.size != record.length) {
			return false
		}
		val decoder = Base64.getDecoder()
		return MessageDigest.isEqual(this.digest(pin, decoder.decode(record.salt)), decoder.decode(record.digest))
	}

	private fun digest(pin: CharArray, salt: ByteArray): ByteArray {
		val parameters = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
			.withVersion(Argon2Parameters.ARGON2_VERSION_13)
			.withSalt(salt)
			.withMemoryAsKB(19456)
			.withIterations(2)
			.withParallelism(1)
			.build()
		val generator = Argon2BytesGenerator()
		generator.init(parameters)
		val stretched = ByteArray(32)
		generator.generateBytes(pin, stretched)
		val mac = Mac.getInstance("HmacSHA256")
		mac.init(this.keys.pepperKey())
		return mac.doFinal(stretched)
	}
}