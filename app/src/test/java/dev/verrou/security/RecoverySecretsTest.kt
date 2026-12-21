package dev.verrou.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

public class RecoverySecretsTest {

	private val secrets: RecoverySecrets = RecoverySecrets()

	@Test
	public fun keysUseUnambiguousCharacters() {
		val key = String(this.secrets.newKey())
		assertEquals(24, key.length)
		assertTrue(key.none { it in "ILOU" })
	}

	@Test
	public fun keyInputIgnoresCaseSeparatorsAndLookAlikes() {
		val key = "AB0C-1DEF-GH2J"
		assertEquals("AB0C1DEFGH2J", String(this.secrets.normalizeKey("ab o c 1def gh2j")))
		assertEquals(key.replace("-", ""), String(this.secrets.normalizeKey("abOc-IDEF gh2J")))
		assertEquals("AB12", String(this.secrets.normalizeKey("ＡＢ１２")))
	}

	@Test
	public fun answersIgnoreCaseAccentsAndSpacing() {
		assertEquals("ecole jules ferry", String(this.secrets.normalizeAnswer("  École   Jules-Ferry ")))
	}
}