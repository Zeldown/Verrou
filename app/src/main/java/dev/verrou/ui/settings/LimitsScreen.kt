package dev.verrou.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.verrou.R
import dev.verrou.ui.Icons
import dev.verrou.ui.SectionHeader
import dev.verrou.ui.TopBar

@Composable
internal fun LimitsScreen(privateSpace: Boolean, onBack: () -> Unit, onPrivateSpace: () -> Unit) {
	Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
		TopBar(stringResource(R.string.limits_title), onBack)
		Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
			Text(stringResource(R.string.limits_intro), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp))
			SectionHeader(stringResource(R.string.limits_cannot), Modifier.padding(top = 8.dp))
			Limit(stringResource(R.string.limits_settings))
			Limit(stringResource(R.string.limits_safe_mode))
			Limit(stringResource(R.string.limits_adb))
			Limit(stringResource(R.string.limits_recents))
			Limit(stringResource(R.string.limits_elsewhere))
			Limit(stringResource(R.string.limits_ongoing))
			Limit(stringResource(R.string.limits_hidden))
			Limit(stringResource(R.string.limits_readers))
			Limit(stringResource(R.string.limits_features))
			Limit(stringResource(R.string.limits_indirect))
			Limit(stringResource(R.string.limits_heads_up))
			Limit(stringResource(R.string.limits_boot))
			Column(
				modifier = Modifier
					.padding(start = 16.dp, end = 16.dp, top = 24.dp)
					.fillMaxWidth()
					.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
					.padding(20.dp),
				verticalArrangement = Arrangement.spacedBy(8.dp),
			) {
				Text(stringResource(R.string.limits_reset_title), style = MaterialTheme.typography.titleMedium)
				Text(stringResource(R.string.limits_reset_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
			}
			Column(
				modifier = Modifier
					.padding(start = 16.dp, end = 16.dp, top = 24.dp)
					.fillMaxWidth()
					.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
					.padding(20.dp),
				verticalArrangement = Arrangement.spacedBy(8.dp),
			) {
				Text(stringResource(R.string.limits_more_title), style = MaterialTheme.typography.titleMedium)
				Text(stringResource(R.string.limits_more_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
				if (privateSpace) {
					OutlinedButton(onClick = onPrivateSpace, modifier = Modifier.padding(top = 8.dp)) {
						Text(stringResource(R.string.limits_private_space))
					}
				}
			}
		}
	}
}

@Composable
private fun Limit(text: String) {
	Row(modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
		Icon(Icons.Close, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp).padding(top = 1.dp))
		Text(text, style = MaterialTheme.typography.bodyLarge)
	}
}