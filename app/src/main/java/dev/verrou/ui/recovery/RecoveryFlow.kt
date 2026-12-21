package dev.verrou.ui.recovery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.verrou.R
import dev.verrou.data.JournalType
import dev.verrou.data.Recovery
import dev.verrou.lock.Unlocker
import dev.verrou.ui.Icons
import dev.verrou.ui.lock.formatDuration
import dev.verrou.ui.onboarding.CodeScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun RecoveryFlow(
	recovery: Recovery,
	unlocker: Unlocker,
	biometricReady: Boolean,
	deviceSecure: Boolean,
	onBiometric: (() -> Unit) -> Unit,
	onDeviceCredential: (() -> Unit) -> Unit,
	onCancel: () -> Unit,
	onRecovered: (CharArray, JournalType?) -> Unit,
) {
	var stage by remember { mutableStateOf(Step.PICK) }
	var method by remember { mutableStateOf<JournalType?>(null) }
	var first by remember { mutableStateOf<CharArray?>(null) }
	var mismatch by remember { mutableStateOf(false) }
	val methods = recovery.methods().filter {
		when (it) {
			RecoveryMethod.BIOMETRIC -> biometricReady
			RecoveryMethod.DEVICE -> deviceSecure
			else -> true
		}
	}
	BackHandler {
		when (stage) {
			Step.KEY, Step.QUESTIONS -> stage = Step.PICK
			Step.CONFIRM -> stage = Step.NEW
			else -> onCancel()
		}
	}
	when (stage) {
		Step.PICK -> {
			SetupScaffold(null, stringResource(R.string.recovery_flow_title), stringResource(if (methods.isEmpty()) R.string.recovery_flow_none else R.string.recovery_flow_subtitle), onCancel, "", false, null, {}) {
				Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
					if (RecoveryMethod.KEY in methods) {
						Choice(stringResource(R.string.recovery_key)) { stage = Step.KEY }
					}
					if (RecoveryMethod.QUESTIONS in methods) {
						Choice(stringResource(R.string.recovery_questions)) { stage = Step.QUESTIONS }
					}
					if (RecoveryMethod.BIOMETRIC in methods) {
						Choice(stringResource(R.string.recovery_biometric)) {
							onBiometric {
								method = JournalType.RECOVERY_BIOMETRIC
								stage = Step.NEW
							}
						}
					}
					if (RecoveryMethod.DEVICE in methods) {
						Choice(stringResource(R.string.recovery_device)) {
							onDeviceCredential {
								method = JournalType.DEVICE_CREDENTIAL
								stage = Step.NEW
							}
						}
					}
				}
			}
		}
		Step.KEY -> SecretEntry(
			title = stringResource(R.string.recovery_key),
			subtitle = stringResource(R.string.recovery_key_enter),
			prompts = listOf(stringResource(R.string.recovery_key_label)),
			key = true,
			onBack = { stage = Step.PICK },
			wait = { 0L },
			verify = { unlocker.recoverWithKey(it.first()) },
		) {
			method = JournalType.RECOVERY_KEY
			stage = Step.NEW
		}
		Step.QUESTIONS -> SecretEntry(
			title = stringResource(R.string.recovery_questions),
			subtitle = stringResource(R.string.recovery_questions_enter),
			prompts = recovery.questions.map { it.question },
			key = false,
			onBack = { stage = Step.PICK },
			wait = { unlocker.recoveryRemaining() },
			verify = { unlocker.recoverWithAnswers(it) },
		) {
			method = JournalType.RECOVERY_QUESTIONS
			stage = Step.NEW
		}
		Step.NEW -> CodeScreen(null, stringResource(R.string.code_new_title), stringResource(R.string.code_subtitle), onCancel, null, if (mismatch) stringResource(R.string.code_mismatch) else null) { pin ->
			first = pin
			mismatch = false
			stage = Step.CONFIRM
		}
		Step.CONFIRM -> {
			val expected = first ?: return
			CodeScreen(null, stringResource(R.string.code_confirm_title), stringResource(R.string.code_confirm_subtitle), { stage = Step.NEW }, expected.size, null) { pin ->
				if (expected.contentEquals(pin)) {
					expected.fill(' ')
					onRecovered(pin, method)
				} else {
					mismatch = true
					stage = Step.NEW
				}
			}
		}
	}
}

private enum class Step {
	PICK,
	KEY,
	QUESTIONS,
	NEW,
	CONFIRM,
}

@Composable
private fun Choice(label: String, onClick: () -> Unit) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.heightIn(min = 64.dp)
			.clip(RoundedCornerShape(16.dp))
			.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
			.clickable(onClick = onClick)
			.padding(horizontal = 20.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1F))
		Icon(Icons.Chevron, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
	}
}

@Composable
private fun SecretEntry(title: String, subtitle: String, prompts: List<String>, key: Boolean, onBack: () -> Unit, wait: suspend () -> Long, verify: suspend (List<String>) -> Unlocker.Result, onSuccess: () -> Unit) {
	val values = remember { mutableStateListOf<String>().apply { repeat(prompts.size) { this.add("") } } }
	var error by remember { mutableStateOf<String?>(null) }
	var remaining by remember { mutableStateOf(0L) }
	var busy by remember { mutableStateOf(false) }
	var visible by remember { mutableStateOf(false) }
	val scope = rememberCoroutineScope()
	val wrong = stringResource(if (key) R.string.recovery_key_wrong else R.string.recovery_questions_wrong)
	LaunchedEffect(Unit) {
		remaining = wait()
	}
	LaunchedEffect(remaining > 0L) {
		while (remaining > 0L) {
			delay(1_000L)
			remaining = maxOf(0L, remaining - 1_000L)
		}
	}
	val waiting = if (remaining > 0L) stringResource(R.string.lock_retry_in, formatDuration(remaining)) else null
	val check: () -> Unit = {
		busy = true
		scope.launch {
			val result = verify(values.toList())
			busy = false
			when (result) {
				Unlocker.Result.Success -> onSuccess()
				is Unlocker.Result.LockedOut -> remaining = result.remaining
				else -> error = wrong
			}
		}
	}
	SetupScaffold(null, title, subtitle, onBack, stringResource(R.string.recovery_verify), !busy && remaining == 0L && values.all { it.isNotBlank() }, null, check) {
		prompts.forEachIndexed { index, prompt ->
			if (!key) {
				Text(prompt, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = if (index == 0) 0.dp else 16.dp, bottom = 8.dp))
			}
			OutlinedTextField(
				value = values[index],
				onValueChange = {
					values[index] = it.take(if (key) 40 else 80)
					error = null
				},
				label = { Text(if (key) prompt else stringResource(R.string.recovery_answer_label)) },
				singleLine = true,
				isError = error != null,
				visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
				trailingIcon = { VisibilityButton(visible) { visible = !visible } },
				keyboardOptions = KeyboardOptions(
					keyboardType = KeyboardType.Password,
					capitalization = if (key) KeyboardCapitalization.Characters else KeyboardCapitalization.None,
					autoCorrectEnabled = false,
				),
				modifier = Modifier.fillMaxWidth(),
			)
		}
		val message = waiting ?: error
		if (message != null) {
			Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp))
		}
	}
}