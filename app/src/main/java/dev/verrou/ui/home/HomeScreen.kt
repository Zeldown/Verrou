package dev.verrou.ui.home

import android.icu.text.DateFormat as IcuDateFormat
import android.icu.util.TimeZone
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.verrou.R
import dev.verrou.data.RelockMode
import dev.verrou.data.VerrouState
import dev.verrou.ui.Icons
import dev.verrou.ui.SectionHeader
import dev.verrou.ui.TopBar
import dev.verrou.ui.apps.AppCatalog
import java.text.Normalizer
import java.util.Date

internal enum class Health {
	ACTIVE,
	FALLBACK,
	OFF,
	INTERRUPTED,
	SILENCED,
	SHORTCUT,
	HIDING,
	DEBUGGING,
}

@Composable
internal fun HomeScreen(
	state: VerrouState,
	catalog: AppCatalog,
	health: Health,
	notificationAccess: Boolean,
	onToggle: (String, Boolean) -> Unit,
	onOpenApp: (AppCatalog.App) -> Unit,
	onFix: () -> Unit,
	onJournal: () -> Unit,
	onSettings: () -> Unit,
	search: TextFieldState,
	list: LazyListState,
) {
	val apps by produceState(catalog.loaded) { this.value = catalog.load() }
	val query = search.text.toString()
	Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
		TopBar(stringResource(R.string.app_name), onBack = null) {
			IconButton(onClick = onJournal) {
				Icon(Icons.History, contentDescription = stringResource(R.string.journal_title))
			}
			IconButton(onClick = onSettings) {
				Icon(Icons.Settings, contentDescription = stringResource(R.string.settings_title))
			}
		}
		LazyColumn(modifier = Modifier.fillMaxSize(), state = list) {
			item {
				StatusCard(state, apps?.count { it.packageName in state.locked } ?: state.locked.size, health, onFix)
			}
			item {
				SearchField(search)
			}
			val all = apps
			if (all == null) {
				return@LazyColumn
			}
			val needle = normalize(query)
			val filtered = all.filter { needle.isEmpty() || normalize(it.label).contains(needle) }
			val locked = filtered.filter { it.packageName in state.locked }
			val others = filtered.filter { it.packageName !in state.locked }
			if (filtered.isEmpty()) {
				item {
					Text(
						stringResource(R.string.home_no_result, query),
						style = MaterialTheme.typography.bodyLarge,
						color = MaterialTheme.colorScheme.onSurfaceVariant,
						modifier = Modifier.padding(24.dp),
					)
				}
			}
			if (locked.isNotEmpty()) {
				item {
					SectionHeader(stringResource(R.string.home_locked, locked.size))
				}
				items(locked, key = { "locked/" + it.packageName }) { app ->
					AppRow(app, catalog, true, subtitleOf(app, state, notificationAccess), onToggle, onOpenApp)
				}
			}
			if (others.isNotEmpty()) {
				item {
					SectionHeader(stringResource(R.string.home_others))
				}
				items(others, key = { "other/" + it.packageName }) { app ->
					AppRow(app, catalog, false, null, onToggle, onOpenApp)
				}
			}
		}
	}
}

private fun subtitleOf(app: AppCatalog.App, state: VerrouState, notificationAccess: Boolean): Subtitle {
	val schedules = state.schedules[app.packageName].orEmpty()
	return when {
		schedules.isNotEmpty() -> Subtitle.Scheduled(schedules.first().start, schedules.first().end, schedules.size)
		notificationAccess && app.packageName in state.hiddenNotifications -> Subtitle.Hidden
		else -> Subtitle.Locked
	}
}

internal sealed interface Subtitle {
	data object Locked : Subtitle
	data object Hidden : Subtitle
	data class Scheduled(val start: Int, val end: Int, val count: Int) : Subtitle
}

@Composable
private fun StatusCard(state: VerrouState, count: Int, health: Health, onFix: () -> Unit) {
	val ok = health == Health.ACTIVE
	val container = if (ok) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
	val content = if (ok) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
	val title = when (health) {
		Health.ACTIVE -> stringResource(R.string.status_active)
		Health.FALLBACK -> stringResource(R.string.status_fallback)
		Health.OFF -> stringResource(R.string.status_off)
		Health.INTERRUPTED -> stringResource(R.string.status_interrupted)
		Health.SILENCED -> stringResource(R.string.status_silenced)
		Health.SHORTCUT -> stringResource(R.string.status_shortcut)
		Health.HIDING -> stringResource(R.string.status_hiding)
		Health.DEBUGGING -> stringResource(R.string.status_debugging)
	}
	val relock = when (state.relock) {
		RelockMode.LEAVE -> stringResource(R.string.relock_leave_short)
		RelockMode.SCREEN_OFF -> stringResource(R.string.relock_screen_short)
		RelockMode.ONE_MINUTE -> stringResource(R.string.relock_one_short)
		RelockMode.FIVE_MINUTES -> stringResource(R.string.relock_five_short)
	}
	val text = when (health) {
		Health.ACTIVE -> pluralStringResource(R.plurals.status_apps, count, count, relock)
		Health.FALLBACK -> stringResource(R.string.status_fallback_text)
		Health.OFF -> stringResource(R.string.status_off_text)
		Health.INTERRUPTED -> stringResource(R.string.status_interrupted_text)
		Health.SILENCED -> stringResource(R.string.status_silenced_text)
		Health.SHORTCUT -> stringResource(R.string.status_shortcut_text)
		Health.HIDING -> stringResource(R.string.status_hiding_text)
		Health.DEBUGGING -> stringResource(R.string.status_debugging_text)
	}
	Row(
		modifier = Modifier
			.padding(start = 16.dp, end = 16.dp, top = 8.dp)
			.fillMaxWidth()
			.clip(RoundedCornerShape(20.dp))
			.background(container)
			.padding(16.dp),
		horizontalArrangement = Arrangement.spacedBy(16.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Icon(if (ok) Icons.Shield else Icons.ShieldOff, contentDescription = null, tint = content, modifier = Modifier.size(28.dp))
		Column(modifier = Modifier.weight(1F)) {
			Text(title, style = MaterialTheme.typography.titleMedium, color = content)
			Text(text, style = MaterialTheme.typography.bodyMedium, color = content)
		}
		if (health == Health.OFF || health == Health.FALLBACK || health == Health.INTERRUPTED || health == Health.SILENCED || health == Health.SHORTCUT || health == Health.HIDING) {
			TextButton(onClick = onFix) {
				Text(stringResource(R.string.status_fix), color = content)
			}
		}
	}
}

@Composable
private fun SearchField(search: TextFieldState) {
	val label = stringResource(R.string.home_search)
	Row(
		modifier = Modifier
			.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
			.fillMaxWidth()
			.heightIn(min = 56.dp)
			.clip(RoundedCornerShape(28.dp))
			.background(MaterialTheme.colorScheme.surfaceContainer)
			.padding(horizontal = 20.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(12.dp),
	) {
		Icon(Icons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
		Box(modifier = Modifier.weight(1F)) {
			if (search.text.isEmpty()) {
				Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics {})
			}
			BasicTextField(
				state = search,
				lineLimits = TextFieldLineLimits.SingleLine,
				textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
				cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
				modifier = Modifier.fillMaxWidth().semantics { this.contentDescription = label },
			)
		}
		if (search.text.isNotEmpty()) {
			IconButton(onClick = { search.clearText() }) {
				Icon(Icons.Close, contentDescription = stringResource(R.string.action_clear))
			}
		}
	}
}

@Composable
private fun AppRow(app: AppCatalog.App, catalog: AppCatalog, locked: Boolean, subtitle: Subtitle?, onToggle: (String, Boolean) -> Unit, onOpen: (AppCatalog.App) -> Unit) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.heightIn(min = 64.dp)
			.clickable { onOpen(app) }
			.padding(horizontal = 24.dp, vertical = 8.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(16.dp),
	) {
		val icon = remember(app.packageName) { catalog.icon(app.packageName) }
		if (icon != null) {
			Image(icon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(40.dp))
		} else {
			Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh))
		}
		Column(modifier = Modifier.weight(1F)) {
			Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
			if (subtitle != null) {
				Text(
					when (subtitle) {
						Subtitle.Locked -> stringResource(R.string.app_locked)
						Subtitle.Hidden -> stringResource(R.string.app_hidden)
						is Subtitle.Scheduled -> if (subtitle.count > 1) pluralStringResource(R.plurals.app_schedules, subtitle.count, subtitle.count) else stringResource(R.string.app_scheduled, formatMinute(subtitle.start), formatMinute(subtitle.end))
					},
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}
		}
		Switch(
			checked = locked,
			onCheckedChange = { onToggle(app.packageName, it) },
			thumbContent = if (locked) ({ Icon(Icons.Check, contentDescription = null, modifier = Modifier.padding(4.dp)) }) else null,
			modifier = Modifier.semantics { this.contentDescription = app.label },
		)
	}
}

@Composable
internal fun formatMinute(minute: Int): String = timeFormat().apply { this.timeZone = TimeZone.GMT_ZONE }.format(Date(minute * 60_000L))

@Composable
internal fun timeFormat(): IcuDateFormat = IcuDateFormat.getInstanceForSkeleton(if (DateFormat.is24HourFormat(LocalContext.current)) "Hm" else "hm", LocalConfiguration.current.locales[0])

private fun normalize(text: String): String = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").trim()