package dev.verrou.data

import kotlinx.serialization.Serializable

@Serializable
public data class VerrouState(
	public val pin: PinRecord? = null,
	public val biometric: Boolean = false,
	public val onboarded: Boolean = false,
	public val locked: Set<String> = emptySet(),
	public val hiddenNotifications: Set<String> = emptySet(),
	public val schedules: Map<String, List<Schedule>> = emptyMap(),
	public val relock: RelockMode = RelockMode.LEAVE,
	public val shuffle: Boolean = false,
	public val proposeNewApps: Boolean = true,
	public val lockRecents: Boolean = false,
	public val themeMode: ThemeMode = ThemeMode.SYSTEM,
	public val palette: Palette = Palette.DYNAMIC,
	public val failures: Int = 0,
	public val lockout: Lockout? = null,
	public val clockTampered: Boolean = false,
	public val journal: List<JournalEntry> = emptyList(),
)

@Serializable
public data class PinRecord(
	public val salt: String,
	public val length: Int,
	public val digest: String,
)

@Serializable
public data class Lockout(
	public val until: Long,
	public val bootCount: Int,
	public val duration: Long,
)

@Serializable
public data class Schedule(
	public val start: Int,
	public val end: Int,
	public val days: Int,
)

@Serializable
public data class JournalEntry(
	public val time: Long,
	public val type: JournalType,
	public val packageName: String? = null,
	public val count: Int = 1,
)

@Serializable
public enum class JournalType {
	ACCESSIBILITY_OFF,
	ACCESSIBILITY_ON,
	FAILED_ATTEMPTS,
	APP_LOCKED,
	APP_UNLOCKED,
	NEW_APP,
	CLOCK_CHANGED,
	PIN_CHANGED,
	DEVICE_CREDENTIAL,
}

@Serializable
public enum class RelockMode(public val delay: Long?) {
	LEAVE(0L),
	SCREEN_OFF(null),
	ONE_MINUTE(60_000L),
	FIVE_MINUTES(300_000L),
}

@Serializable
public enum class ThemeMode {
	SYSTEM,
	LIGHT,
	DARK,
}

@Serializable
public enum class Palette {
	DYNAMIC,
	BLUE,
	GREEN,
	TERRACOTTA,
	GRAPHITE,
}