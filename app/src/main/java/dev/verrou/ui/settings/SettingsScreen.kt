package dev.verrou.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.verrou.R
import dev.verrou.data.RelockMode
import dev.verrou.data.VerrouState
import dev.verrou.ui.NavRow
import dev.verrou.ui.SectionHeader
import dev.verrou.ui.SwitchRow
import dev.verrou.ui.TopBar
import dev.verrou.ui.theme.success

@Composable
internal fun SettingsScreen(
	state: VerrouState,
	biometricAvailable: Boolean,
	fallbackReady: Boolean,
	version: String,
	onBack: () -> Unit,
	onUpdate: ((VerrouState) -> VerrouState) -> Unit,
	onBiometric: (Boolean) -> Unit,
	onChangeCode: () -> Unit,
	onFallback: () -> Unit,
	onLimits: () -> Unit,
	onSource: () -> Unit,
) {
	Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
		TopBar(stringResource(R.string.settings_title), onBack)
		Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
			SectionHeader(stringResource(R.string.settings_relock))
			Column(modifier = Modifier.selectableGroup()) {
				RelockOption(stringResource(R.string.relock_leave), state.relock == RelockMode.LEAVE) { onUpdate { it.copy(relock = RelockMode.LEAVE) } }
				RelockOption(stringResource(R.string.relock_screen), state.relock == RelockMode.SCREEN_OFF) { onUpdate { it.copy(relock = RelockMode.SCREEN_OFF) } }
				RelockOption(stringResource(R.string.relock_one), state.relock == RelockMode.ONE_MINUTE) { onUpdate { it.copy(relock = RelockMode.ONE_MINUTE) } }
				RelockOption(stringResource(R.string.relock_five), state.relock == RelockMode.FIVE_MINUTES) { onUpdate { it.copy(relock = RelockMode.FIVE_MINUTES) } }
			}
			SectionHeader(stringResource(R.string.settings_unlock))
			if (biometricAvailable) {
				SwitchRow(stringResource(R.string.settings_biometric), state.biometric, onBiometric, stringResource(R.string.settings_biometric_text))
			}
			SwitchRow(stringResource(R.string.settings_shuffle), state.shuffle, { value -> onUpdate { it.copy(shuffle = value) } }, stringResource(R.string.settings_shuffle_text))
			NavRow(stringResource(R.string.settings_change_code), onChangeCode)
			SectionHeader(stringResource(R.string.settings_protection))
			SwitchRow(stringResource(R.string.settings_new_apps), state.proposeNewApps, { value -> onUpdate { it.copy(proposeNewApps = value) } }, stringResource(R.string.settings_new_apps_text))
			SwitchRow(stringResource(R.string.settings_recents), state.lockRecents, { value -> onUpdate { it.copy(lockRecents = value) } }, stringResource(R.string.settings_recents_text))
			NavRow(stringResource(R.string.settings_fallback), onFallback, stringResource(R.string.settings_fallback_text)) {
				Text(
					if (fallbackReady) stringResource(R.string.settings_fallback_ready) else stringResource(R.string.settings_fallback_off),
					style = MaterialTheme.typography.labelLarge,
					color = if (fallbackReady) MaterialTheme.success else MaterialTheme.colorScheme.onSurfaceVariant,
				)
			}
			SectionHeader(stringResource(R.string.settings_about))
			NavRow(stringResource(R.string.limits_title), onLimits)
			NavRow(stringResource(R.string.settings_source), onSource, stringResource(R.string.settings_version, version))
		}
	}
}

@Composable
private fun RelockOption(label: String, selected: Boolean, onSelect: () -> Unit) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.heightIn(min = 52.dp)
			.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
			.padding(horizontal = 12.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(4.dp),
	) {
		RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(12.dp))
		Text(label, style = MaterialTheme.typography.bodyLarge)
	}
}