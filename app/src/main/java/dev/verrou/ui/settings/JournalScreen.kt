package dev.verrou.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.verrou.R
import dev.verrou.data.JournalEntry
import dev.verrou.data.JournalType
import dev.verrou.ui.Icons
import dev.verrou.ui.TopBar
import dev.verrou.ui.apps.AppCatalog
import dev.verrou.ui.home.timeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date

@Composable
internal fun JournalScreen(journal: List<JournalEntry>, catalog: AppCatalog, onBack: () -> Unit) {
	val zone = ZoneId.systemDefault()
	val today = LocalDate.now(zone)
	val time = timeFormat()
	val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
	val groups = journal.asReversed().fold(listOf<Pair<LocalDate, List<JournalEntry>>>()) { runs, entry ->
		val day = Instant.ofEpochMilli(entry.time).atZone(zone).toLocalDate()
		if (runs.lastOrNull()?.first == day) runs.dropLast(1) + (day to runs.last().second + entry) else runs + (day to listOf(entry))
	}
	val alert = journal.lastOrNull { it.type == JournalType.ACCESSIBILITY_OFF || it.type == JournalType.ACCESSIBILITY_ON }?.takeIf { it.type == JournalType.ACCESSIBILITY_OFF && System.currentTimeMillis() - it.time < 7L * 86_400_000L }
		?: journal.lastOrNull { it.type == JournalType.PROTECTION_INTERRUPTED }?.takeIf { System.currentTimeMillis() - it.time < 7L * 86_400_000L }
	Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
		TopBar(stringResource(R.string.journal_title), onBack)
		LazyColumn(modifier = Modifier.fillMaxSize()) {
			if (alert != null) {
				item {
					Row(
						modifier = Modifier
							.padding(start = 16.dp, end = 16.dp, top = 8.dp)
							.fillMaxWidth()
							.clip(RoundedCornerShape(20.dp))
							.background(MaterialTheme.colorScheme.errorContainer)
							.padding(16.dp),
						horizontalArrangement = Arrangement.spacedBy(16.dp),
					) {
						Icon(Icons.ShieldOff, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
						Column {
							val moment = Instant.ofEpochMilli(alert.time).atZone(zone)
							val interrupted = alert.type == JournalType.PROTECTION_INTERRUPTED
							val clock = time.format(Date(alert.time))
							val heading = if (moment.toLocalDate() == today) {
								stringResource(if (interrupted) R.string.journal_interrupted_alert else R.string.journal_alert_title, clock)
							} else {
								stringResource(if (interrupted) R.string.journal_interrupted_alert_day else R.string.journal_alert_title_day, moment.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)), clock)
							}
							Text(heading, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
							Text(stringResource(R.string.journal_alert_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(top = 4.dp))
						}
					}
				}
			}
			if (journal.isEmpty()) {
				item {
					Text(stringResource(R.string.journal_empty), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
				}
			}
			groups.forEach { (day, entries) ->
				item {
					Text(
						when (day) {
							today -> stringResource(R.string.journal_today)
							today.minusDays(1) -> stringResource(R.string.journal_yesterday)
							else -> day.format(date)
						},
						style = MaterialTheme.typography.titleSmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant,
						modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 4.dp),
					)
				}
				items(entries) { entry ->
					val moment = time.format(Date(entry.time))
					EntryRow(entry, catalog, if (entry.count > 1 && entry.type != JournalType.FAILED_ATTEMPTS && entry.type != JournalType.RECOVERY_FAILED) "$moment · ×${entry.count}" else moment)
				}
			}
			item {
				Text(stringResource(R.string.journal_footer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
			}
		}
	}
}

@Composable
private fun EntryRow(entry: JournalEntry, catalog: AppCatalog, time: String) {
	val label = entry.packageName?.let { catalog.label(it) }.orEmpty()
	val bad = entry.type == JournalType.ACCESSIBILITY_OFF || entry.type == JournalType.FAILED_ATTEMPTS || entry.type == JournalType.CLOCK_CHANGED || entry.type == JournalType.PROTECTION_INTERRUPTED || entry.type == JournalType.FINGERPRINT_ADDED || entry.type == JournalType.SERVICE_ADDED || entry.type == JournalType.REINFORCED_OFF || entry.type == JournalType.SCREEN_LOCK_REMOVED || entry.type == JournalType.RECENTS_OFF || entry.type == JournalType.ADMIN_OFF || entry.type == JournalType.NOTIFICATIONS_OFF || entry.type == JournalType.HIDING_OFF || entry.type == JournalType.LISTENER_ADDED || entry.type == JournalType.LOCK_SUSPENDED || entry.type == JournalType.KEYBOARD_ADDED || entry.type == JournalType.DATA_RESET || entry.type == JournalType.RECOVERY_FAILED
	val good = entry.type == JournalType.ACCESSIBILITY_ON || entry.type == JournalType.APP_LOCKED || entry.type == JournalType.PIN_CHANGED
	val (container, content) = when {
		bad -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
		good -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
		else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface
	}
	val icon: ImageVector = when (entry.type) {
		JournalType.ACCESSIBILITY_OFF, JournalType.FAILED_ATTEMPTS, JournalType.PROTECTION_INTERRUPTED, JournalType.FINGERPRINT_ADDED, JournalType.SERVICE_ADDED, JournalType.REINFORCED_OFF, JournalType.SCREEN_LOCK_REMOVED, JournalType.RECENTS_OFF, JournalType.ADMIN_OFF, JournalType.NOTIFICATIONS_OFF, JournalType.HIDING_OFF, JournalType.LISTENER_ADDED, JournalType.LOCK_SUSPENDED, JournalType.KEYBOARD_ADDED, JournalType.DATA_RESET, JournalType.RECOVERY_FAILED -> Icons.Close
		JournalType.RELOCK_CHANGED, JournalType.SCHEDULE_CHANGED, JournalType.RECOVERY_CHANGED, JournalType.NOTIFICATIONS_SHOWN -> Icons.Info
		JournalType.ACCESSIBILITY_ON -> Icons.Shield
		JournalType.APP_LOCKED, JournalType.PIN_CHANGED -> Icons.Lock
		JournalType.NEW_APP -> Icons.Plus
		JournalType.CLOCK_CHANGED -> Icons.Timer
		JournalType.APP_UNLOCKED, JournalType.BIOMETRIC_ON, JournalType.DEVICE_CREDENTIAL, JournalType.RECOVERY_DEVICE, JournalType.RECOVERY_KEY, JournalType.RECOVERY_QUESTIONS, JournalType.RECOVERY_BIOMETRIC -> Icons.Info
	}
	val title = when (entry.type) {
		JournalType.ACCESSIBILITY_OFF -> stringResource(R.string.journal_off)
		JournalType.PROTECTION_INTERRUPTED -> stringResource(R.string.journal_interrupted)
		JournalType.FINGERPRINT_ADDED -> stringResource(R.string.journal_fingerprint)
		JournalType.SERVICE_ADDED -> stringResource(R.string.journal_service)
		JournalType.BIOMETRIC_ON -> stringResource(R.string.journal_biometric_on)
		JournalType.REINFORCED_OFF -> stringResource(R.string.journal_reinforced_off)
		JournalType.SCREEN_LOCK_REMOVED -> stringResource(R.string.journal_screen_lock)
		JournalType.RELOCK_CHANGED -> stringResource(R.string.journal_relock)
		JournalType.RECENTS_OFF -> stringResource(R.string.journal_recents_off)
		JournalType.SCHEDULE_CHANGED -> stringResource(R.string.journal_schedule, label)
		JournalType.RECOVERY_CHANGED -> stringResource(R.string.journal_recovery_changed)
		JournalType.ADMIN_OFF -> stringResource(R.string.journal_admin_off)
		JournalType.NOTIFICATIONS_OFF -> stringResource(R.string.journal_notifications_off)
		JournalType.NOTIFICATIONS_SHOWN -> stringResource(R.string.journal_notifications_shown, label)
		JournalType.HIDING_OFF -> stringResource(R.string.journal_hiding_off)
		JournalType.LISTENER_ADDED -> stringResource(R.string.journal_listener)
		JournalType.KEYBOARD_ADDED -> stringResource(R.string.journal_keyboard)
		JournalType.DATA_RESET -> stringResource(R.string.journal_reset)
		JournalType.LOCK_SUSPENDED -> stringResource(R.string.journal_suspended, label)
		JournalType.ACCESSIBILITY_ON -> stringResource(R.string.journal_on)
		JournalType.FAILED_ATTEMPTS -> if (label.isEmpty()) pluralStringResource(R.plurals.journal_failed_app, entry.count, entry.count) else pluralStringResource(R.plurals.journal_failed, entry.count, entry.count, label)
		JournalType.RECOVERY_FAILED -> pluralStringResource(R.plurals.journal_recovery_failed, entry.count, entry.count)
		JournalType.APP_LOCKED -> stringResource(R.string.journal_locked, label)
		JournalType.APP_UNLOCKED -> stringResource(R.string.journal_unlocked, label)
		JournalType.NEW_APP -> stringResource(R.string.journal_new_app, label)
		JournalType.CLOCK_CHANGED -> stringResource(R.string.journal_clock)
		JournalType.PIN_CHANGED -> stringResource(R.string.journal_pin)
		JournalType.DEVICE_CREDENTIAL -> if (label.isEmpty()) stringResource(R.string.journal_device_app) else stringResource(R.string.journal_device, label)
		JournalType.RECOVERY_DEVICE -> stringResource(R.string.journal_recovery_device)
		JournalType.RECOVERY_KEY -> stringResource(R.string.journal_recovery_key)
		JournalType.RECOVERY_QUESTIONS -> stringResource(R.string.journal_recovery_questions)
		JournalType.RECOVERY_BIOMETRIC -> stringResource(R.string.journal_recovery_biometric)
	}
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.heightIn(min = 64.dp)
			.padding(horizontal = 24.dp, vertical = 8.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(16.dp),
	) {
		Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
			Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
		}
		Column(modifier = Modifier.weight(1F)) {
			Text(title, style = MaterialTheme.typography.bodyLarge)
			Text(time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
		}
	}
}