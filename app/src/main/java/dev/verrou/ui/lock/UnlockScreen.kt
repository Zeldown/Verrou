package dev.verrou.ui.lock

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.verrou.R
import dev.verrou.lock.Unlocker
import dev.verrou.ui.Icons
import dev.verrou.ui.ScreenColumn
import java.util.function.Consumer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun UnlockScreen(
	title: String,
	icon: Bitmap?,
	pinLength: Int,
	shuffle: Boolean,
	unlocker: Unlocker,
	packageName: String?,
	onBiometric: (() -> Unit)?,
	onForgot: (() -> Unit)?,
	onUnlocked: () -> Unit,
	onBack: (() -> Unit)? = null,
) {
	val entered = remember { mutableStateListOf<Char>() }
	var error by remember { mutableStateOf(false) }
	var busy by remember { mutableStateOf(false) }
	var remaining by remember { mutableLongStateOf(0L) }
	val recording = rememberScreenRecording()
	val scope = rememberCoroutineScope()
	val view = LocalView.current
	val context = LocalContext.current
	LaunchedEffect(Unit) {
		remaining = unlocker.remaining()
	}
	LaunchedEffect(remaining > 0L) {
		while (remaining > 0L) {
			delay(1_000L)
			remaining = maxOf(0L, remaining - 1_000L)
		}
	}
	val blocked = remaining > 0L
	val submit: () -> Unit = {
		busy = true
		val pin = entered.toCharArray()
		scope.launch {
			val result = unlocker.submit(pin, packageName)
			busy = false
			entered.clear()
			when (result) {
				Unlocker.Result.Success -> {
					view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
					onUnlocked()
				}
				Unlocker.Result.Wrong -> {
					error = true
					view.performHapticFeedback(HapticFeedbackConstants.REJECT)
				}
				is Unlocker.Result.LockedOut -> {
					remaining = result.remaining
					view.performHapticFeedback(HapticFeedbackConstants.REJECT)
				}
			}
		}
	}
	ScreenColumn(
		padding = PaddingValues(start = 24.dp, end = 24.dp, top = if (onBack != null) 8.dp else 56.dp, bottom = 16.dp),
		modifier = Modifier.background(MaterialTheme.colorScheme.surface),
		horizontalAlignment = Alignment.CenterHorizontally,
	) {
		if (onBack != null) {
			Row(modifier = Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
				IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
					Icon(Icons.Back, contentDescription = stringResource(R.string.action_back))
				}
			}
		}
		if (icon != null) {
			Image(icon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(64.dp))
		} else {
			Box(
				modifier = Modifier
					.size(64.dp)
					.clip(RoundedCornerShape(20.dp))
					.background(MaterialTheme.colorScheme.primary),
				contentAlignment = Alignment.Center,
			) {
				Icon(Icons.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(32.dp))
			}
		}
		Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 16.dp))
		val subtitle = when {
			remaining > 0L -> stringResource(R.string.lock_wait)
			error -> stringResource(R.string.lock_wrong)
			onBiometric != null && !blocked -> stringResource(if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_FACE) || context.packageManager.hasSystemFeature(PackageManager.FEATURE_IRIS)) R.string.lock_subtitle_face else R.string.lock_subtitle_biometric)
			else -> stringResource(R.string.lock_subtitle)
		}
		Text(
			subtitle,
			style = MaterialTheme.typography.bodyLarge,
			color = if (error && !blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
			textAlign = TextAlign.Center,
			modifier = Modifier
				.padding(top = 4.dp)
				.semantics { this.liveRegion = LiveRegionMode.Polite },
		)
		if (remaining > 0L) {
			Row(
				modifier = Modifier
					.padding(top = 32.dp)
					.widthIn(max = 360.dp)
					.fillMaxWidth()
					.clip(RoundedCornerShape(16.dp))
					.background(MaterialTheme.colorScheme.errorContainer)
					.padding(16.dp)
					.semantics { this.liveRegion = LiveRegionMode.Polite },
				horizontalArrangement = Arrangement.spacedBy(12.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				Icon(Icons.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
				Column {
					Text(stringResource(R.string.lock_too_many), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
					Text(stringResource(R.string.lock_retry_in, formatDuration(remaining)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
				}
			}
		} else {
			PinDots(entered.size, pinLength, error, Modifier.padding(top = 48.dp))
		}
		Spacer(Modifier.weight(1F))
		Spacer(Modifier.height(32.dp))
		PinPad(
			onDigit = { digit ->
				if (!busy && entered.size < pinLength) {
					error = false
					entered += digit
					if (entered.size == pinLength) {
						submit()
					}
				}
			},
			onDelete = {
				if (!busy && entered.isNotEmpty()) {
					entered.removeAt(entered.size - 1)
				}
			},
			enabled = !blocked && !busy,
			biometricEnabled = !busy,
			shuffle = shuffle || recording,
			onBiometric = onBiometric,
		)
		if (onForgot != null) {
			TextButton(onClick = onForgot, modifier = Modifier.padding(top = 12.dp).heightIn(min = 48.dp)) {
				Text(
					if (blocked) stringResource(R.string.lock_recover) else stringResource(R.string.lock_forgot),
					fontSize = 15.sp,
					fontWeight = if (blocked) FontWeight.SemiBold else FontWeight.Medium,
				textAlign = TextAlign.Center,
				)
			}
		}
	}
}

@Composable
internal fun rememberScreenRecording(): Boolean {
	var recording by remember { mutableStateOf(false) }
	val context = LocalContext.current
	if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
		DisposableEffect(context) {
			val manager = context.getSystemService(WindowManager::class.java)
			val callback = Consumer<Int> { recording = it == WindowManager.SCREEN_RECORDING_STATE_VISIBLE }
			recording = manager.addScreenRecordingCallback(context.mainExecutor, callback) == WindowManager.SCREEN_RECORDING_STATE_VISIBLE
			this.onDispose { manager.removeScreenRecordingCallback(callback) }
		}
	}
	return recording
}

@Composable
internal fun formatDuration(milliseconds: Long): String {
	val seconds = (milliseconds + 999L) / 1_000L
	val hours = seconds / 3_600L
	val minutes = seconds % 3_600L / 60L
	val rest = seconds % 60L
	return when {
		hours > 0L -> stringResource(R.string.duration_hours, hours, minutes)
		minutes > 0L -> stringResource(R.string.duration_minutes, minutes, rest)
		else -> stringResource(R.string.duration_seconds, rest)
	}
}