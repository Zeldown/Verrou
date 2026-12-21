package dev.verrou.security

import java.security.SecureRandom
import java.text.Normalizer

public class RecoverySecrets {

	private val alphabet: String = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

	private val random: SecureRandom = SecureRandom()

	public fun newKey(): CharArray = CharArray(24) { this.alphabet[this.random.nextInt(this.alphabet.length)] }

	public fun format(key: CharArray): String = key.toList().chunked(4).map { it.joinToString("") }.chunked(3).joinToString("\n") { it.joinToString("-") }

	public fun normalizeKey(input: String): CharArray = Normalizer.normalize(input, Normalizer.Form.NFKC).uppercase()
		.filter { it.isLetterOrDigit() }
		.map {
			when (it) {
				'O' -> '0'
				'I', 'L' -> '1'
				'U' -> 'V'
				else -> it
			}
		}
		.toCharArray()

	public fun normalizeAnswer(input: String): CharArray = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFKD)
		.replace(Regex("\\p{Mn}+"), "")
		.replace(Regex("[^\\p{L}\\p{N}]+"), " ")
		.trim()
		.toCharArray()
}