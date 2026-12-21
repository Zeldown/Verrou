package dev.verrou.ui.recovery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.verrou.R
import dev.verrou.Verrou
import dev.verrou.data.PinRecord
import dev.verrou.data.Recovery
import dev.verrou.data.SecurityQuestion
import dev.verrou.ui.Icons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class RecoveryMethod {
	KEY,
	QUESTIONS,
	BIOMETRIC,
	DEVICE,
}

internal fun Recovery.methods(): Set<RecoveryMethod> = buildSet {
	if (this@methods.key != null) this.add(RecoveryMethod.KEY)
	if (this@methods.questions.isNotEmpty()) this.add(RecoveryMethod.QUESTIONS)
	if (this@methods.biometric) this.add(RecoveryMethod.BIOMETRIC)
	if (this@methods.deviceCredential) this.add(RecoveryMethod.DEVICE)
}

@Composable
internal fun RecoverySetupFlow(
	verrou: Verrou,
	current: Recovery?,
	step: String?,
	biometricAvailable: Boolean,
	deviceSecure: Boolean,
	onBack: (() -> Unit)?,
	onEnrollBiometric: (() -> Unit) -> Unit,
	onDone: (Recovery) -> Unit,
) {
	val existing = current ?: Recovery()
	var stage by remember { mutableStateOf(Stage.CHOOSE) }
	val selected = remember { mutableStateListOf<RecoveryMethod>().apply { this.addAll(if (current == null) listOf(RecoveryMethod.KEY) else existing.methods().filter { (it != RecoveryMethod.DEVICE || deviceSecure) && (it != RecoveryMethod.BIOMETRIC || biometricAvailable) }) } }
	var key by remember { mutableStateOf<PinRecord?>(existing.key) }
	var questions by remember { mutableStateOf(existing.questions) }
	val finish = {
		onDone(
			Recovery(
				key = if (RecoveryMethod.KEY in selected) key else null,
				questions = if (RecoveryMethod.QUESTIONS in selected) questions else emptyList(),
				biometric = RecoveryMethod.BIOMETRIC in selected,
				deviceCredential = RecoveryMethod.DEVICE in selected,
			),
		)
	}
	val afterKey = {
		stage = if (RecoveryMethod.QUESTIONS in selected) Stage.QUESTIONS else Stage.DONE
		if (stage == Stage.DONE) finish()
	}
	BackHandler {
		if (stage == Stage.CHOOSE) onBack?.invoke() else stage = Stage.CHOOSE
	}
	when (stage) {
		Stage.CHOOSE -> ChooseScreen(step, selected, biometricAvailable, deviceSecure, onBack) {
			val next = {
				stage = if (RecoveryMethod.KEY in selected) Stage.KEY else if (RecoveryMethod.QUESTIONS in selected) Stage.QUESTIONS else Stage.DONE
				if (stage == Stage.DONE) finish()
			}
			if (RecoveryMethod.BIOMETRIC in selected && verrou.keys.biometricCipher() == null) {
				onEnrollBiometric(next)
			} else {
				next()
			}
		}
		Stage.KEY -> KeyScreen(verrou, step, key, { stage = Stage.CHOOSE }) { record ->
			key = record
			verrou.store.launchUpdate { before ->
				val after = before.copy(recovery = (before.recovery ?: Recovery()).copy(key = record))
				after.copy(journal = verrou.journal.audit(before, after))
			}
			afterKey()
		}
		Stage.QUESTIONS -> QuestionsScreen(verrou, step, questions, { stage = Stage.CHOOSE }) { list ->
			questions = list
			stage = Stage.DONE
			finish()
		}
		Stage.DONE -> Unit
	}
}

private enum class Stage {
	CHOOSE,
	KEY,
	QUESTIONS,
	DONE,
}

@Composable
private fun ChooseScreen(step: String?, selected: MutableList<RecoveryMethod>, biometricAvailable: Boolean, deviceSecure: Boolean, onBack: (() -> Unit)?, onContinue: () -> Unit) {
	val note = when {
		selected.isEmpty() -> stringResource(R.string.recovery_choose_none)
		selected.toList() == listOf(RecoveryMethod.BIOMETRIC) -> stringResource(R.string.recovery_biometric_only)
		selected.toList() == listOf(RecoveryMethod.DEVICE) -> stringResource(R.string.recovery_device_only)
		else -> null
	}
	SetupScaffold(step, stringResource(R.string.recovery_choose_title), stringResource(R.string.recovery_choose_subtitle), onBack, stringResource(R.string.action_continue), selected.isNotEmpty(), note, onContinue) {
		Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
			MethodCard(stringResource(R.string.recovery_key), stringResource(R.string.recovery_key_text), stringResource(R.string.recovery_recommended), RecoveryMethod.KEY in selected, true) { selected.toggle(RecoveryMethod.KEY, it) }
			MethodCard(stringResource(R.string.recovery_questions), stringResource(R.string.recovery_questions_text), null, RecoveryMethod.QUESTIONS in selected, true) { selected.toggle(RecoveryMethod.QUESTIONS, it) }
			MethodCard(stringResource(R.string.recovery_biometric), stringResource(if (biometricAvailable) R.string.recovery_biometric_text else R.string.recovery_biometric_missing), null, RecoveryMethod.BIOMETRIC in selected, biometricAvailable) { selected.toggle(RecoveryMethod.BIOMETRIC, it) }
			MethodCard(stringResource(R.string.recovery_device), stringResource(if (deviceSecure) R.string.recovery_device_text else R.string.recovery_device_missing), null, RecoveryMethod.DEVICE in selected, deviceSecure) { selected.toggle(RecoveryMethod.DEVICE, it) }
		}
		Text(stringResource(R.string.recovery_reset_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 20.dp))
	}
}

private fun MutableList<RecoveryMethod>.toggle(method: RecoveryMethod, on: Boolean) {
	if (on) {
		if (method !in this) this.add(method)
	} else {
		this.remove(method)
	}
}

@Composable
private fun MethodCard(title: String, text: String, badge: String?, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.clip(RoundedCornerShape(16.dp))
			.border(1.dp, if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
			.toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
			.padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(4.dp),
	) {
		Checkbox(checked = checked, onCheckedChange = null, enabled = enabled, modifier = Modifier.padding(12.dp))
		Column(modifier = Modifier.weight(1F)) {
			Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				Text(title, style = MaterialTheme.typography.titleSmall, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1F, fill = false))
				if (badge != null) {
					Text(
						badge,
						softWrap = false,
						style = MaterialTheme.typography.labelMedium,
						color = MaterialTheme.colorScheme.onPrimaryContainer,
						modifier = Modifier
							.clip(RoundedCornerShape(6.dp))
							.background(MaterialTheme.colorScheme.primaryContainer)
							.padding(horizontal = 8.dp, vertical = 2.dp),
					)
				}
			}
			Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
		}
	}
}

@Composable
private fun KeyScreen(verrou: Verrou, step: String?, current: PinRecord?, onBack: () -> Unit, onDone: (PinRecord) -> Unit) {
	var generated by remember { mutableStateOf<CharArray?>(null) }
	var keep by remember { mutableStateOf(current != null) }
	var noted by remember { mutableStateOf(false) }
	var busy by remember { mutableStateOf(false) }
	val scope = rememberCoroutineScope()
	if (keep && current != null) {
		SetupScaffold(step, stringResource(R.string.recovery_key_existing_title), stringResource(R.string.recovery_key_existing_text), onBack, stringResource(R.string.recovery_key_keep), true, null, { onDone(current) }) {
			OutlinedButton(onClick = { keep = false }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
				Text(stringResource(R.string.recovery_key_new))
			}
		}
		return
	}
	val key = generated ?: verrou.secrets.newKey().also { generated = it }
	val save: () -> Unit = {
		busy = true
		scope.launch {
			val record = withContext(Dispatchers.Default) { verrou.hasher.create(key) }
			key.fill(' ')
			onDone(record)
		}
	}
	SetupScaffold(step, stringResource(R.string.recovery_key_title), stringResource(R.string.recovery_key_subtitle), onBack, stringResource(R.string.action_continue), noted && !busy, null, save) {
		Text(
			verrou.secrets.format(key),
			fontFamily = FontFamily.Monospace,
			fontSize = 20.sp,
			letterSpacing = 0.sp,
			fontWeight = FontWeight.SemiBold,
			textAlign = TextAlign.Center,
			lineHeight = 34.sp,
			modifier = Modifier
				.fillMaxWidth()
				.clip(RoundedCornerShape(16.dp))
				.background(MaterialTheme.colorScheme.surfaceContainerHigh)
				.padding(vertical = 24.dp, horizontal = 16.dp),
		)
		Text(stringResource(R.string.recovery_key_warning), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp))
		Row(
			modifier = Modifier
				.padding(top = 16.dp)
				.fillMaxWidth()
				.toggleable(value = noted, role = Role.Checkbox, onValueChange = { noted = it }),
			verticalAlignment = Alignment.CenterVertically,
		) {
			Checkbox(checked = noted, onCheckedChange = null, modifier = Modifier.padding(12.dp))
			Text(stringResource(R.string.recovery_key_noted), style = MaterialTheme.typography.bodyLarge)
		}
	}
}

@Composable
private fun QuestionsScreen(verrou: Verrou, step: String?, current: List<SecurityQuestion>, onBack: () -> Unit, onDone: (List<SecurityQuestion>) -> Unit) {
	var keep by remember { mutableStateOf(current.isNotEmpty()) }
	if (keep && current.isNotEmpty()) {
		SetupScaffold(step, stringResource(R.string.recovery_questions_existing_title), current.joinToString("\n") { "• " + it.question }, onBack, stringResource(R.string.recovery_questions_keep), true, null, { onDone(current) }) {
			OutlinedButton(onClick = { keep = false }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
				Text(stringResource(R.string.recovery_questions_change))
			}
		}
		return
	}
	val texts = remember { mutableStateListOf("", "", "", "") }
	var busy by remember { mutableStateOf(false) }
	var visible by remember { mutableStateOf(false) }
	val scope = rememberCoroutineScope()
	val valid = (0 until 2).all { texts[it * 2].trim().length >= 5 && verrou.secrets.normalizeAnswer(texts[it * 2 + 1]).size >= 3 } && texts[0].trim().lowercase() != texts[2].trim().lowercase()
	val save: () -> Unit = {
		busy = true
		scope.launch {
			val list = withContext(Dispatchers.Default) {
				(0 until 2).map { index ->
					val answer = verrou.secrets.normalizeAnswer(texts[index * 2 + 1])
					val record = verrou.hasher.create(answer)
					answer.fill(' ')
					SecurityQuestion(texts[index * 2].trim(), record)
				}
			}
			onDone(list)
		}
	}
	SetupScaffold(step, stringResource(R.string.recovery_questions_title), stringResource(R.string.recovery_questions_subtitle), onBack, stringResource(R.string.action_continue), valid && !busy, null, save) {
		for (index in 0 until 2) {
			Text(stringResource(if (index == 0) R.string.recovery_question_first else R.string.recovery_question_second), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = if (index == 0) 0.dp else 20.dp, bottom = 8.dp))
			val question = texts[index * 2].trim()
			val questionError = when {
				question.isNotEmpty() && question.length < 5 -> stringResource(R.string.recovery_question_short)
				index == 1 && question.isNotEmpty() && question.lowercase() == texts[0].trim().lowercase() -> stringResource(R.string.recovery_question_same)
				else -> null
			}
			val answerError = if (texts[index * 2 + 1].isNotBlank() && verrou.secrets.normalizeAnswer(texts[index * 2 + 1]).size < 3) stringResource(R.string.recovery_answer_short) else null
			OutlinedTextField(
				value = texts[index * 2],
				onValueChange = { texts[index * 2] = it.take(120) },
				label = { Text(stringResource(R.string.recovery_question_label)) },
				isError = questionError != null,
				supportingText = questionError?.let { { Text(it) } },
				keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
				modifier = Modifier.fillMaxWidth(),
			)
			OutlinedTextField(
				value = texts[index * 2 + 1],
				onValueChange = { texts[index * 2 + 1] = it.take(80) },
				label = { Text(stringResource(R.string.recovery_answer_label)) },
				isError = answerError != null,
				supportingText = answerError?.let { { Text(it) } },
				singleLine = true,
				visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
				trailingIcon = { VisibilityButton(visible) { visible = !visible } },
				keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
				modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
			)
		}
		Text(stringResource(R.string.recovery_questions_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp))
	}
}

@Composable
internal fun VisibilityButton(visible: Boolean, onClick: () -> Unit) {
	IconButton(onClick = onClick) {
		Icon(if (visible) Icons.EyeOff else Icons.Eye, contentDescription = stringResource(if (visible) R.string.action_hide else R.string.action_show))
	}
}

@Composable
internal fun SetupScaffold(step: String?, title: String, subtitle: String, onBack: (() -> Unit)?, action: String, enabled: Boolean, note: String? = null, onAction: () -> Unit, content: @Composable () -> Unit) {
	Column(
		modifier = Modifier
			.fillMaxSize()
			.safeDrawingPadding()
			.imePadding()
			.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp),
	) {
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
		Column(modifier = Modifier.weight(1F).verticalScroll(rememberScrollState())) {
			Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 24.dp).semantics { this.heading() })
			Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 24.dp))
			content()
		}
		if (note != null) {
			Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
		}
		if (action.isNotEmpty()) {
			Button(onClick = onAction, enabled = enabled, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(56.dp)) {
				Text(action, style = MaterialTheme.typography.titleMedium)
			}
		}
	}
}