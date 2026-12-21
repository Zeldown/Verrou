package dev.verrou.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.verrou.R
import dev.verrou.ui.Icons

@Composable
internal fun PinDots(entered: Int, length: Int?, error: Boolean, modifier: Modifier = Modifier) {
	val slots = length ?: minOf(8, maxOf(4, entered + 1))
	val description = if (length == null) {
		pluralStringResource(R.plurals.pin_entered, entered, entered)
	} else {
		pluralStringResource(R.plurals.pin_entered_of, entered, entered, length)
	}
	val filled = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
	Row(
		modifier = modifier
			.height(16.dp)
			.clearAndSetSemantics {
				this.contentDescription = description
				this.liveRegion = LiveRegionMode.Polite
			},
		horizontalArrangement = Arrangement.spacedBy(16.dp),
	) {
		repeat(slots) { index ->
			val dot = Modifier.size(16.dp)
			if (index < entered) {
				Box(dot.background(filled, CircleShape))
			} else {
				Box(dot.border(2.dp, if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline, CircleShape))
			}
		}
	}
}

@Composable
internal fun PinPad(
	onDigit: (Char) -> Unit,
	onDelete: () -> Unit,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	biometricEnabled: Boolean = enabled,
	shuffle: Boolean = false,
	onBiometric: (() -> Unit)? = null,
	onConfirm: (() -> Unit)? = null,
	confirmEnabled: Boolean = enabled,
) {
	val digits = remember(shuffle) { if (shuffle) ('0'..'9').shuffled() else listOf('1', '2', '3', '4', '5', '6', '7', '8', '9', '0') }
	Column(modifier = modifier.widthIn(max = 360.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
		for (row in 0 until 3) {
			Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
				for (column in 0 until 3) {
					DigitKey(digits[row * 3 + column], enabled, onDigit, Modifier.weight(1F))
				}
			}
		}
		Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
			if (onBiometric != null) {
				IconKey(Icons.Fingerprint, stringResource(R.string.pin_biometric), biometricEnabled, MaterialTheme.colorScheme.primary, Color.Transparent, onBiometric, Modifier.weight(1F))
			} else if (onConfirm != null) {
				IconKey(Icons.Backspace, stringResource(R.string.pin_delete), true, MaterialTheme.colorScheme.onSurface, Color.Transparent, onDelete, Modifier.weight(1F))
			} else {
				Box(Modifier.weight(1F))
			}
			DigitKey(digits[9], enabled, onDigit, Modifier.weight(1F))
			if (onConfirm != null) {
				IconKey(Icons.Check, stringResource(R.string.pin_confirm), confirmEnabled, MaterialTheme.colorScheme.onPrimary, MaterialTheme.colorScheme.primary, onConfirm, Modifier.weight(1F))
			} else {
				IconKey(Icons.Backspace, stringResource(R.string.pin_delete), true, MaterialTheme.colorScheme.onSurface, Color.Transparent, onDelete, Modifier.weight(1F))
			}
		}
	}
}

@Composable
private fun DigitKey(digit: Char, enabled: Boolean, onDigit: (Char) -> Unit, modifier: Modifier) {
	Surface(
		onClick = { onDigit(digit) },
		enabled = enabled,
		shape = CircleShape,
		color = MaterialTheme.colorScheme.surfaceContainerHigh,
		contentColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38F),
		modifier = modifier.height(64.dp),
	) {
		Box(contentAlignment = Alignment.Center) {
			Text(digit.toString(), fontSize = 26.sp, fontWeight = FontWeight.Medium)
		}
	}
}

@Composable
private fun IconKey(icon: ImageVector, label: String, enabled: Boolean, tint: Color, background: Color, onClick: () -> Unit, modifier: Modifier) {
	Surface(
		onClick = onClick,
		enabled = enabled,
		shape = CircleShape,
		color = if (enabled || background == Color.Transparent) background else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12F),
		contentColor = if (enabled) tint else if (background == Color.Transparent) tint.copy(alpha = 0.38F) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38F),
		modifier = modifier.height(64.dp),
	) {
		Box(contentAlignment = Alignment.Center) {
			Icon(icon, contentDescription = label, modifier = Modifier.size(28.dp))
		}
	}
}