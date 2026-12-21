package dev.verrou.ui.settings

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.verrou.R
import dev.verrou.data.Schedule
import dev.verrou.ui.Icons
import dev.verrou.ui.TopBar
import dev.verrou.ui.home.formatMinute

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleScreen(label: String, schedules: List<Schedule>, onBack: () -> Unit, onSave: (List<Schedule>) -> Unit) {
	var editing by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }
	var previous by remember { mutableStateOf(schedules) }
	val days = stringArrayResource(R.array.days_short)
	val dayNames = stringArrayResource(R.array.days_long)
	Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
		TopBar(stringResource(R.string.schedule_title), onBack, subtitle = label)
		Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
			SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
				SegmentedButton(
					selected = schedules.isEmpty(),
					onClick = {
						if (schedules.isNotEmpty()) {
							previous = schedules
						}
						onSave(emptyList())
					},
					shape = SegmentedButtonDefaults.itemShape(0, 2),
					icon = {},
				) {
					Text(stringResource(R.string.schedule_always), maxLines = 1, overflow = TextOverflow.Ellipsis)
				}
				SegmentedButton(
					selected = schedules.isNotEmpty(),
					onClick = { if (schedules.isEmpty()) onSave(previous.ifEmpty { listOf(Schedule(8 * 60, 18 * 60, 0b0011111)) }) },
					shape = SegmentedButtonDefaults.itemShape(1, 2),
					icon = {},
				) {
					Text(stringResource(R.string.schedule_ranges), maxLines = 1, overflow = TextOverflow.Ellipsis)
				}
			}
			schedules.forEachIndexed { index, schedule ->
				Column(
					modifier = Modifier
						.padding(top = if (index == 0) 24.dp else 12.dp)
						.fillMaxWidth()
						.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
						.padding(16.dp),
					verticalArrangement = Arrangement.spacedBy(16.dp),
				) {
					Row(modifier = Modifier.height(32.dp), verticalAlignment = Alignment.CenterVertically) {
						Text(stringResource(R.string.schedule_range, index + 1), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1F))
						IconButton(onClick = { onSave(schedules.filterIndexed { other, _ -> other != index }) }, modifier = Modifier.offset(x = 12.dp)) {
							Icon(Icons.Close, contentDescription = stringResource(R.string.schedule_remove))
						}
					}
					Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
						TimeButton(formatMinute(schedule.start), Modifier.weight(1F)) { editing = index to true }
						Text(stringResource(R.string.schedule_to), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
						TimeButton(formatMinute(schedule.end), Modifier.weight(1F)) { editing = index to false }
					}
					Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
						days.forEachIndexed { day, letter ->
							val on = schedule.days and (1 shl day) != 0
							Box(modifier = Modifier.weight(1F), contentAlignment = Alignment.Center) {
								Surface(
									shape = CircleShape,
									color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
									contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
									modifier = Modifier
										.widthIn(max = 40.dp)
										.fillMaxWidth()
										.aspectRatio(1F)
										.clip(CircleShape)
										.toggleable(value = on, role = Role.Checkbox) {
											if (schedule.days xor (1 shl day) != 0) {
												onSave(schedules.mapIndexed { other, it -> if (other == index) it.copy(days = it.days xor (1 shl day)) else it })
											}
										}
										.semantics { this.contentDescription = dayNames[day] },
								) {
									Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
										Text(letter, style = MaterialTheme.typography.labelLarge)
									}
								}
							}
						}
					}
				}
			}
			if (schedules.isNotEmpty()) {
				OutlinedButton(
					onClick = { onSave(schedules + Schedule(21 * 60, 7 * 60, 0b1111111)) },
					modifier = Modifier.padding(top = 12.dp).fillMaxWidth().height(48.dp),
				) {
					Icon(Icons.Plus, contentDescription = null, modifier = Modifier.size(20.dp))
					Text(stringResource(R.string.schedule_add), modifier = Modifier.padding(start = 8.dp))
				}
			}
			Row(modifier = Modifier.padding(top = 24.dp, start = 8.dp, end = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
				Icon(Icons.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
				Text(
					if (schedules.isEmpty()) stringResource(R.string.schedule_always_text) else stringResource(R.string.schedule_note),
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
				)
			}
		}
	}
	val edit = editing ?: return
	val schedule = schedules.getOrNull(edit.first) ?: return
	val initial = if (edit.second) schedule.start else schedule.end
	val context = LocalContext.current
	val title = stringResource(if (edit.second) R.string.schedule_start else R.string.schedule_end)
	val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5F
	DisposableEffect(edit) {
		val dialog = TimePickerDialog(context, if (dark) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert, { _, hour, minute ->
			onSave(schedules.mapIndexed { index, it -> if (index == edit.first) (if (edit.second) it.copy(start = hour * 60 + minute) else it.copy(end = hour * 60 + minute)) else it })
		}, initial / 60, initial % 60, DateFormat.is24HourFormat(context))
		dialog.setTitle(title)
		dialog.setOnDismissListener { editing = null }
		dialog.show()
		this.onDispose {
			dialog.setOnDismissListener(null)
			dialog.dismiss()
		}
	}
}

@Composable
private fun TimeButton(text: String, modifier: Modifier, onClick: () -> Unit) {
	FilledTonalButton(onClick = onClick, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp), modifier = modifier.heightIn(min = 56.dp)) {
		Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
	}
}