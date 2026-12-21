package dev.verrou.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.verrou.R
import dev.verrou.ui.Icons
import dev.verrou.ui.ScreenColumn
import dev.verrou.ui.lock.PinDots
import dev.verrou.ui.lock.PinPad
import dev.verrou.ui.lock.rememberScreenRecording
import dev.verrou.ui.theme.success

@Composable
internal fun WelcomeScreen(onStart: () -> Unit, onLimits: () -> Unit) {
	ScreenColumn(PaddingValues(start = 24.dp, end = 24.dp, top = 56.dp, bottom = 16.dp)) {
		Box(
			modifier = Modifier
				.size(72.dp)
				.clip(RoundedCornerShape(24.dp))
				.background(MaterialTheme.colorScheme.primary),
			contentAlignment = Alignment.Center,
		) {
			Icon(Icons.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(36.dp))
		}
		Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 32.dp).semantics { this.heading() })
		Text(stringResource(R.string.welcome_tagline), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
		Column(modifier = Modifier.padding(top = 40.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
			Promise(Icons.NoAds, stringResource(R.string.welcome_ads_title), stringResource(R.string.welcome_ads_text))
			Promise(Icons.Phone, stringResource(R.string.welcome_offline_title), stringResource(R.string.welcome_offline_text))
			Promise(Icons.Code, stringResource(R.string.welcome_open_title), stringResource(R.string.welcome_open_text))
		}
		Spacer(Modifier.weight(1F))
		Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(56.dp)) {
			Text(stringResource(R.string.welcome_start), style = MaterialTheme.typography.titleMedium)
		}
		TextButton(onClick = onLimits, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp)) {
			Text(stringResource(R.string.welcome_limits))
		}
	}
}

@Composable
private fun Promise(icon: ImageVector, title: String, text: String) {
	Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
		Box(
			modifier = Modifier
				.size(40.dp)
				.clip(RoundedCornerShape(12.dp))
				.background(MaterialTheme.colorScheme.primaryContainer),
			contentAlignment = Alignment.Center,
		) {
			Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
		}
		Column {
			Text(title, style = MaterialTheme.typography.titleSmall)
			Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
		}
	}
}

@Composable
internal fun CodeScreen(step: String?, title: String, subtitle: String, onBack: (() -> Unit)?, expected: Int?, error: String?, onDone: (CharArray) -> Unit) {
	val entered = remember { mutableStateListOf<Char>() }
	var trivial by remember { mutableStateOf(false) }
	var busy by remember { mutableStateOf(false) }
	val shown = if (trivial) stringResource(R.string.code_trivial) else error
	val recording = rememberScreenRecording()
	ScreenColumn(PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp)) {
		Row(modifier = Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
			if (onBack != null) {
				IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
					Icon(Icons.Back, contentDescription = stringResource(R.string.action_back))
				}
			}
			Spacer(Modifier.weight(1F))
			if (step != null) {
				Text(step, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
			}
		}
		Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 24.dp).semantics { this.heading() })
		Text(shown ?: subtitle, style = MaterialTheme.typography.bodyLarge, color = if (shown != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
		PinDots(if (busy) expected ?: entered.size else entered.size, expected, false, Modifier.padding(top = 56.dp).align(Alignment.CenterHorizontally))
		val hint = when {
			expected != null -> ""
			entered.size < 4 -> stringResource(R.string.code_hint_min)
			entered.size < 8 -> pluralStringResource(R.plurals.code_hint_ready, entered.size, entered.size)
			else -> stringResource(R.string.code_hint_max)
		}
		Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 20.dp))
		Spacer(Modifier.weight(1F))
		Spacer(Modifier.height(32.dp))
		val finish = {
			val pin = entered.toCharArray()
			entered.clear()
			if (expected == null && isTrivial(pin)) {
				pin.fill(' ')
				trivial = true
			} else {
				trivial = false
				busy = expected != null
				onDone(pin)
			}
		}
		PinPad(
			modifier = Modifier.align(Alignment.CenterHorizontally),
			onDigit = { digit ->
				if (!busy && entered.size < (expected ?: 8)) {
					entered += digit
					trivial = false
					if (expected != null && entered.size == expected) {
						finish()
					}
				}
			},
			onDelete = {
				if (!busy && entered.isNotEmpty()) {
					entered.removeAt(entered.size - 1)
				}
			},
			enabled = !busy,
			onConfirm = if (expected == null) ({ if (entered.size >= 4) finish() }) else null,
			confirmEnabled = entered.size >= 4,
			shuffle = recording,
		)
	}
}

private fun isTrivial(pin: CharArray): Boolean {
	val digits = pin.map { it - '0' }
	val steps = digits.zipWithNext { a, b -> b - a }.toSet()
	return digits.toSet().size == 1 || steps == setOf(1) || steps == setOf(-1) || String(pin) in setOf("1212", "1122", "2580", "0852", "6969", "1004", "2000", "1010", "4321", "123123", "112233")
}

@Composable
internal fun BiometricScreen(step: String, face: Boolean, onEnable: () -> Unit, onSkip: () -> Unit) {
	ScreenColumn(PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp)) {
		Row(modifier = Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
			Spacer(Modifier.weight(1F))
			Text(step, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
		}
		Box(
			modifier = Modifier
				.padding(top = 24.dp)
				.size(72.dp)
				.clip(CircleShape)
				.background(MaterialTheme.colorScheme.primaryContainer),
			contentAlignment = Alignment.Center,
		) {
			Icon(Icons.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(36.dp))
		}
		Text(stringResource(if (face) R.string.biometric_title_face else R.string.biometric_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 32.dp).semantics { this.heading() })
		Text(stringResource(if (face) R.string.biometric_text_face else R.string.biometric_text), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
		Spacer(Modifier.weight(1F))
		Button(onClick = onEnable, modifier = Modifier.fillMaxWidth().height(56.dp)) {
			Text(stringResource(R.string.biometric_enable), style = MaterialTheme.typography.titleMedium)
		}
		TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp)) {
			Text(stringResource(R.string.action_later))
		}
	}
}

internal class PermissionState(
	val accessibility: Boolean,
	val overlay: Boolean,
	val battery: Boolean,
	val admin: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PermissionsScreen(
	state: PermissionState,
	steps: Int,
	onBack: () -> Unit,
	onAccessibility: () -> Unit,
	onOverlay: () -> Unit,
	onBattery: () -> Unit,
	onAdmin: () -> Unit,
	onAppDetails: () -> Unit,
	onFinish: () -> Unit,
) {
	var restricted by remember { mutableStateOf(false) }
	var disclosure by remember { mutableStateOf(false) }
	val missing = listOf(state.accessibility, state.overlay, state.battery).count { !it }
	Column(
		modifier = Modifier
			.fillMaxSize()
			.safeDrawingPadding()
			.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp),
	) {
		Row(modifier = Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
			IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
				Icon(Icons.Back, contentDescription = stringResource(R.string.action_back))
			}
			Spacer(Modifier.weight(1F))
			Text(stringResource(R.string.onboarding_step, steps, steps), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
		}
		Column(modifier = Modifier.weight(1F).verticalScroll(rememberScrollState())) {
			Text(stringResource(R.string.permissions_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 24.dp).semantics { this.heading() })
			Text(stringResource(R.string.permissions_subtitle), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
			Column(modifier = Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
				PermissionCard(Icons.Accessibility, stringResource(R.string.permission_accessibility), stringResource(R.string.permission_accessibility_text), state.accessibility) { disclosure = true }
				PermissionCard(Icons.Layers, stringResource(R.string.permission_overlay), stringResource(R.string.permission_overlay_text), state.overlay, onOverlay)
				PermissionCard(Icons.Battery, stringResource(R.string.permission_battery), stringResource(R.string.permission_battery_text), state.battery, onBattery)
				PermissionCard(Icons.Shield, stringResource(R.string.permission_admin), stringResource(R.string.permission_admin_text), state.admin, onAdmin)
			}
			Column(
				modifier = Modifier
					.padding(top = 20.dp)
					.fillMaxWidth()
					.clip(RoundedCornerShape(16.dp))
					.background(MaterialTheme.colorScheme.surfaceContainer)
					.padding(16.dp),
				verticalArrangement = Arrangement.spacedBy(8.dp),
			) {
				Text(stringResource(R.string.accessibility_disclosure_title), style = MaterialTheme.typography.titleSmall)
				Text(stringResource(R.string.accessibility_disclosure_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
			}
			Column(
				modifier = Modifier
					.padding(top = 12.dp)
					.fillMaxWidth()
					.clip(RoundedCornerShape(16.dp))
					.background(MaterialTheme.colorScheme.surfaceContainer)
					.padding(16.dp),
				verticalArrangement = Arrangement.spacedBy(8.dp),
			) {
				Text(stringResource(R.string.reinforced_onboarding_title), style = MaterialTheme.typography.titleSmall)
				Text(stringResource(R.string.reinforced_onboarding_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
			}
			if (!state.accessibility) {
				TextButton(onClick = { restricted = true }, modifier = Modifier.padding(top = 8.dp)) {
					Text(stringResource(R.string.restricted_link))
				}
			}
		}
		Text(
			if (missing == 0) "" else pluralStringResource(R.plurals.permissions_missing, missing, missing),
			style = MaterialTheme.typography.bodySmall,
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			textAlign = TextAlign.Center,
			modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
		)
		Button(onClick = onFinish, enabled = missing == 0, modifier = Modifier.fillMaxWidth().height(56.dp)) {
			Text(stringResource(R.string.permissions_finish), style = MaterialTheme.typography.titleMedium)
		}
	}
	if (disclosure) {
		ModalBottomSheet(onDismissRequest = { disclosure = false }) {
			Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
				Text(stringResource(R.string.accessibility_consent_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
				Text(stringResource(R.string.accessibility_consent_text), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
				Button(onClick = { disclosure = false; onAccessibility() }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(56.dp)) {
					Text(stringResource(R.string.accessibility_consent_accept), style = MaterialTheme.typography.titleMedium)
				}
				TextButton(onClick = { disclosure = false }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
					Text(stringResource(R.string.action_cancel))
				}
			}
		}
	}
	if (restricted) {
		RestrictedSheet(onOpen = { restricted = false; onAppDetails() }, onDismiss = { restricted = false })
	}
}

@Composable
private fun PermissionCard(icon: ImageVector, title: String, text: String, granted: Boolean, onGrant: () -> Unit) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.clip(RoundedCornerShape(16.dp))
			.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
			.padding(16.dp),
		horizontalArrangement = Arrangement.spacedBy(16.dp),
	) {
		Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
		Column(modifier = Modifier.weight(1F)) {
			Text(title, style = MaterialTheme.typography.titleSmall)
			Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
			if (granted) {
				Row(modifier = Modifier.padding(top = 12.dp).height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					Icon(Icons.Check, contentDescription = null, tint = MaterialTheme.success, modifier = Modifier.size(20.dp))
					Text(stringResource(R.string.permission_granted), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.success)
				}
			} else {
				FilledTonalButton(onClick = onGrant, modifier = Modifier.padding(top = 12.dp)) {
					Text(stringResource(R.string.permission_grant))
				}
			}
		}
	}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RestrictedSheet(onOpen: () -> Unit, onDismiss: () -> Unit) {
	ModalBottomSheet(onDismissRequest = onDismiss) {
		Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp)) {
			Text(stringResource(R.string.restricted_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
			Text(stringResource(R.string.restricted_text), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
			Column(modifier = Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
				Step(1, stringResource(R.string.restricted_step_1))
				Step(2, stringResource(R.string.restricted_step_2))
				Step(3, stringResource(R.string.restricted_step_3))
				Step(4, stringResource(R.string.restricted_step_4))
			}
			Text(stringResource(R.string.restricted_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 24.dp))
			Button(onClick = onOpen, modifier = Modifier.fillMaxWidth().padding(top = 24.dp).height(56.dp)) {
				Text(stringResource(R.string.restricted_open), style = MaterialTheme.typography.titleMedium)
			}
			TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp)) {
				Text(stringResource(R.string.action_later))
			}
		}
	}
}

@Composable
private fun Step(number: Int, text: String) {
	Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
		Box(
			modifier = Modifier
				.size(32.dp)
				.clip(CircleShape)
				.background(MaterialTheme.colorScheme.primaryContainer),
			contentAlignment = Alignment.Center,
		) {
			Text(number.toString(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
		}
		Text(text, style = MaterialTheme.typography.bodyLarge)
	}
}