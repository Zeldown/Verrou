package dev.verrou.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.verrou.R
import dev.verrou.data.VerrouState
import dev.verrou.ui.NavRow
import dev.verrou.ui.SwitchRow
import dev.verrou.ui.apps.AppCatalog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppSheet(
	app: AppCatalog.App,
	catalog: AppCatalog,
	state: VerrouState,
	notificationAccess: Boolean,
	onDismiss: () -> Unit,
	onToggle: (Boolean) -> Unit,
	onHideNotifications: (Boolean) -> Unit,
	onSchedule: () -> Unit,
) {
	val locked = app.packageName in state.locked
	val hidden = app.packageName in state.hiddenNotifications
	val schedules = state.schedules[app.packageName].orEmpty()
	ModalBottomSheet(onDismissRequest = onDismiss) {
		Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
			Row(
				modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(16.dp),
			) {
				val icon = remember(app.packageName) { catalog.icon(app.packageName) }
				if (icon != null) {
					Image(icon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(48.dp))
				}
				Text(app.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
			}
			val browsers = remember(app.packageName) { catalog.hosts(app.packageName).joinToString { catalog.label(it) } }
			SwitchRow(stringResource(R.string.app_sheet_locked), locked, onToggle, if (browsers.isEmpty()) stringResource(R.string.app_sheet_locked_text) else stringResource(R.string.app_sheet_locked_web, browsers))
			HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
			SwitchRow(
				stringResource(R.string.app_sheet_hide),
				hidden && notificationAccess,
				onHideNotifications,
				if (notificationAccess) stringResource(R.string.app_sheet_hide_text) else stringResource(R.string.app_sheet_hide_access),
				enabled = locked,
			)
			HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
			NavRow(
				stringResource(R.string.app_sheet_when),
				onSchedule,
				if (schedules.isEmpty()) stringResource(R.string.schedule_always) else pluralStringResource(R.plurals.app_schedules, schedules.size, schedules.size),
				enabled = locked,
			)
		}
	}
}