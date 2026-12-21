package dev.verrou.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.verrou.R

@Composable
internal fun TopBar(title: String, onBack: (() -> Unit)?, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.heightIn(min = 64.dp)
			.padding(start = if (onBack == null) 24.dp else 12.dp, end = 8.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		if (onBack != null) {
			IconButton(onClick = onBack) {
				Icon(Icons.Back, contentDescription = stringResource(R.string.action_back))
			}
		}
		Column(modifier = Modifier.weight(1F).padding(start = if (onBack == null) 0.dp else 4.dp)) {
			Text(
				title,
				style = if (onBack == null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
				fontWeight = if (onBack == null) FontWeight.Bold else FontWeight.SemiBold,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
				modifier = Modifier.semantics { this.heading() },
			)
			if (subtitle != null) {
				Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
			}
		}
		this.actions()
	}
}

@Composable
internal fun ScreenColumn(padding: PaddingValues, modifier: Modifier = Modifier, horizontalAlignment: Alignment.Horizontal = Alignment.Start, content: @Composable ColumnScope.() -> Unit) {
	BoxWithConstraints(modifier = modifier.fillMaxSize().safeDrawingPadding()) {
		Column(
			modifier = Modifier
				.fillMaxWidth()
				.verticalScroll(rememberScrollState())
				.heightIn(min = this.maxHeight)
				.padding(padding),
			horizontalAlignment = horizontalAlignment,
			content = content,
		)
	}
}

@Composable
internal fun SectionHeader(text: String, modifier: Modifier = Modifier) {
	Text(
		text,
		style = MaterialTheme.typography.titleSmall,
		color = MaterialTheme.colorScheme.primary,
		modifier = modifier
			.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 4.dp)
			.semantics { this.heading() },
	)
}

@Composable
internal fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, subtitle: String? = null, enabled: Boolean = true) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.heightIn(min = 56.dp)
			.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
			.padding(horizontal = 24.dp, vertical = 8.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(16.dp),
	) {
		RowText(title, subtitle, enabled)
		Switch(
			checked = checked,
			onCheckedChange = null,
			enabled = enabled,
			thumbContent = if (checked) ({ Icon(Icons.Check, contentDescription = null, modifier = Modifier.padding(4.dp)) }) else null,
			colors = SwitchDefaults.colors(),
		)
	}
}

@Composable
internal fun NavRow(title: String, onClick: () -> Unit, subtitle: String? = null, enabled: Boolean = true, trailing: @Composable () -> Unit = {}) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.heightIn(min = 56.dp)
			.clickable(enabled = enabled, onClick = onClick)
			.alpha(if (enabled) 1F else 0.38F)
			.padding(horizontal = 24.dp, vertical = 8.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(12.dp),
	) {
		RowText(title, subtitle)
		trailing()
		Icon(Icons.Chevron, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
	}
}

@Composable
private fun RowScope.RowText(title: String, subtitle: String?, enabled: Boolean = true) {
	Column(modifier = Modifier.weight(1F).alpha(if (enabled) 1F else 0.38F)) {
		Text(title, style = MaterialTheme.typography.bodyLarge)
		if (subtitle != null) {
			Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
		}
	}
}