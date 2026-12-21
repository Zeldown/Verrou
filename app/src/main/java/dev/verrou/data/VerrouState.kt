package dev.verrou.data

import kotlinx.serialization.Serializable

@Serializable
public data class VerrouState(
	public val pin: PinRecord? = null,
	public val recovery: Recovery? = null,
	public val biometric: Boolean = false,
	public val onboarded: Boolean = false,
	public val locked: Set<String> = emptySet(),
	public val hiddenNotifications: Set<String> = emptySet(),
	public val schedules: Map<String, List<Schedule>> = emptyMap(),
	public val relock: RelockMode = RelockMode.LEAVE,
	public val shuffle: Boolean = false,
	public val proposeNewApps: Boolean = true,
	public val lockRecents: Boolean = true,
	public val reinforced: Boolean = true,
	public val themeMode: ThemeMode = ThemeMode.SYSTEM,
	public val palette: Palette = Palette.DYNAMIC,
	public val failures: Int = 0,
	public val lockout: Lockout? = null,
	public val recoveryFailures: Int = 0,
	public val recoveryLockout: Lockout? = null,
	public val clockTampered: Boolean = false,
	public val guardBoot: Int? = null,
	public val guardUpdate: Long? = null,
	public val guardSeen: Long? = null,
	public val savedOffset: Long? = null,
	public val savedBoot: Int? = null,
	public val suspended: Set<String> = emptySet(),
	public val adminActive: Boolean = false,
	public val alertsOff: Boolean = false,
	public val hidingOff: Boolean = false,
	public val listenerGranted: Boolean = false,
	public val knownServices: Set<String>? = null,
	public val knownListeners: Set<String>? = null,
	public val knownKeyboards: Set<String>? = null,
	public val journal: List<JournalEntry> = emptyList(),
)

@Serializable
public data class PinRecord(
	public val salt: String,
	public val length: Int,
	public val digest: String,
)

@Serializable
public data class Recovery(
	public val key: PinRecord? = null,
	public val questions: List<SecurityQuestion> = emptyList(),
	public val biometric: Boolean = false,
	public val deviceCredential: Boolean = false,
)

@Serializable
public data class SecurityQuestion(
	public val question: String,
	public val answer: PinRecord,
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
	RECOVERY_KEY,
	RECOVERY_QUESTIONS,
	RECOVERY_BIOMETRIC,
	PROTECTION_INTERRUPTED,
	FINGERPRINT_ADDED,
	SERVICE_ADDED,
	BIOMETRIC_ON,
	REINFORCED_OFF,
	SCREEN_LOCK_REMOVED,
	RELOCK_CHANGED,
	RECENTS_OFF,
	SCHEDULE_CHANGED,
	RECOVERY_CHANGED,
	ADMIN_OFF,
	NOTIFICATIONS_OFF,
	NOTIFICATIONS_SHOWN,
	HIDING_OFF,
	LISTENER_ADDED,
	LOCK_SUSPENDED,
	KEYBOARD_ADDED,
	DATA_RESET,
	RECOVERY_FAILED,
	RECOVERY_DEVICE,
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