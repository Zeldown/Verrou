package dev.verrou.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Composable
public fun VerrouTheme(content: @Composable () -> Unit) {
	val dark = isSystemInDarkTheme()
	val context = LocalContext.current
	val scheme = when {
		Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> dynamicDarkColorScheme(context)
		Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(context)
		dark -> darkColorScheme(
			primary = Color(0xFF9ACBFA),
			onPrimary = Color(0xFF003352),
			primaryContainer = Color(0xFF0F4A73),
			onPrimaryContainer = Color(0xFFCFE5FF),
			surface = Color(0xFF111418),
			onSurface = Color(0xFFE1E2E8),
			onSurfaceVariant = Color(0xFFC2C7CF),
			surfaceContainer = Color(0xFF1D2024),
			surfaceContainerHigh = Color(0xFF272A2F),
			outline = Color(0xFF8C9199),
			outlineVariant = Color(0xFF42474E),
		)
		else -> lightColorScheme(
			primary = Color(0xFF2F628C),
			onPrimary = Color(0xFFFFFFFF),
			primaryContainer = Color(0xFFCFE5FF),
			onPrimaryContainer = Color(0xFF001D33),
			surface = Color(0xFFF8F9FC),
			onSurface = Color(0xFF191C20),
			onSurfaceVariant = Color(0xFF42474E),
			surfaceContainer = Color(0xFFECEEF3),
			surfaceContainerHigh = Color(0xFFE6E8EE),
			outline = Color(0xFF72777F),
			outlineVariant = Color(0xFFC2C7CF),
		)
	}
	MaterialTheme(colorScheme = scheme, content = content)
}

public val MaterialTheme.success: Color
	@Composable get() = if (isSystemInDarkTheme()) Color(0xFF8DD99A) else Color(0xFF146C2E)