package dev.verrou.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.verrou.R
import dev.verrou.data.Palette
import dev.verrou.data.RelockMode
import dev.verrou.data.ThemeMode
import dev.verrou.data.VerrouState
import dev.verrou.ui.Icons
import dev.verrou.ui.NavRow
import dev.verrou.ui.SectionHeader
import dev.verrou.ui.SwitchRow
import dev.verrou.ui.TopBar
import dev.verrou.ui.theme.Palettes
import dev.verrou.ui.theme.success

@Composable
internal fun SettingsScreen(
	state: VerrouState,
	biometricAvailable: Boolean,
	face: Boolean,
	fallbackReady: Boolean,
	version: String,
	onBack: () -> Unit,
	onUpdate: ((VerrouState) -> VerrouState) -> Unit,
	onBiometric: (Boolean) -> Unit,
	admin: Boolean,
	onAdmin: (Boolean) -> Unit,
	onReinforced: (Boolean) -> Unit,
	onChangeCode: () -> Unit,
	onRecovery: () -> Unit,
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
				SwitchRow(stringResource(if (face) R.string.settings_biometric_face else R.string.settings_biometric), state.biometric, onBiometric, stringResource(R.string.settings_biometric_text))
			}
			SwitchRow(stringResource(R.string.settings_shuffle), state.shuffle, { value -> onUpdate { it.copy(shuffle = value) } }, stringResource(R.string.settings_shuffle_text))
			NavRow(stringResource(R.string.settings_change_code), onChangeCode)
			SectionHeader(stringResource(R.string.settings_recovery))
			val recovery = state.recovery
			val names = buildList {
				if (recovery?.deviceCredential == true) this.add(stringResource(R.string.recovery_device))
				if (recovery?.key != null) this.add(stringResource(R.string.recovery_key))
				if (!recovery?.questions.isNullOrEmpty()) this.add(stringResource(R.string.recovery_questions))
				if (recovery?.biometric == true) this.add(stringResource(R.string.recovery_biometric))
			}
			NavRow(
				stringResource(R.string.settings_recovery_methods),
				onRecovery,
				if (names.isEmpty()) stringResource(R.string.settings_recovery_none) else names.joinToString(", "),
			)
			SectionHeader(stringResource(R.string.settings_protection))
			SwitchRow(stringResource(R.string.settings_reinforced), state.reinforced, onReinforced, stringResource(R.string.settings_reinforced_text))
			SwitchRow(stringResource(R.string.settings_admin), admin, onAdmin, stringResource(R.string.settings_admin_text))
			SwitchRow(stringResource(R.string.settings_new_apps), state.proposeNewApps, { value -> onUpdate { it.copy(proposeNewApps = value) } }, stringResource(R.string.settings_new_apps_text))
			SwitchRow(stringResource(R.string.settings_recents), state.lockRecents, { value -> onUpdate { it.copy(lockRecents = value) } }, stringResource(R.string.settings_recents_text))
			NavRow(stringResource(R.string.settings_fallback), onFallback, stringResource(R.string.settings_fallback_text)) {
				Text(
					if (fallbackReady) stringResource(R.string.settings_fallback_ready) else stringResource(R.string.settings_fallback_off),
					style = MaterialTheme.typography.labelLarge,
					color = if (fallbackReady) MaterialTheme.success else MaterialTheme.colorScheme.onSurfaceVariant,
				)
			}
			SectionHeader(stringResource(R.string.settings_appearance))
			SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
				val modes = listOf(ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.DARK to R.string.theme_dark)
				modes.forEachIndexed { index, (mode, label) ->
					SegmentedButton(
						selected = state.themeMode == mode,
						onClick = { onUpdate { it.copy(themeMode = mode) } },
						shape = SegmentedButtonDefaults.itemShape(index, modes.size),
						icon = {},
					) {
						Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis)
					}
				}
			}
			Text(
				stringResource(R.string.settings_palette),
				style = MaterialTheme.typography.bodyLarge,
				modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 12.dp),
			)
			Row(
				modifier = Modifier
					.fillMaxWidth()
					.padding(horizontal = 16.dp)
					.selectableGroup(),
				horizontalArrangement = Arrangement.SpaceEvenly,
			) {
				val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5F
				val context = LocalContext.current
				val palettes = Palette.entries.filter { it != Palette.DYNAMIC || Palettes.hasDynamic() }
				palettes.forEach { palette ->
					val selected = state.palette == palette || (palette == Palette.BLUE && state.palette == Palette.DYNAMIC && !Palettes.hasDynamic())
					val color = if (palette == Palette.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
						(if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary
					} else {
						Color(Palettes.accent(palette, dark).primary)
					}
					Swatch(stringResource(palette.label()), color, selected, Modifier.weight(1F)) { onUpdate { it.copy(palette = palette) } }
				}
			}
			SectionHeader(stringResource(R.string.settings_about))
			NavRow(stringResource(R.string.limits_title), onLimits)
			NavRow(stringResource(R.string.settings_source), onSource, stringResource(R.string.settings_version, version))
		}
	}
}

@Composable
private fun Swatch(label: String, color: Color, selected: Boolean, modifier: Modifier, onSelect: () -> Unit) {
	Column(
		modifier = modifier
			.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
			.padding(vertical = 4.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.spacedBy(8.dp),
	) {
		Box(
			modifier = Modifier
				.size(48.dp)
				.border(2.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
				.padding(4.dp)
				.clip(CircleShape)
				.background(color),
			contentAlignment = Alignment.Center,
		) {
			if (selected) {
				Icon(Icons.Check, contentDescription = null, tint = if (color.luminance() > 0.5F) Color.Black else Color.White, modifier = Modifier.size(20.dp))
			}
		}
		Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
	}
}

private fun Palette.label(): Int = when (this) {
	Palette.DYNAMIC -> R.string.palette_dynamic
	Palette.BLUE -> R.string.palette_blue
	Palette.GREEN -> R.string.palette_green
	Palette.TERRACOTTA -> R.string.palette_terracotta
	Palette.GRAPHITE -> R.string.palette_graphite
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