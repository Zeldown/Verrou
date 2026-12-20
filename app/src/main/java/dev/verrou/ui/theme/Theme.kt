package dev.verrou.ui.theme

import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import dev.verrou.data.Palette
import dev.verrou.data.ThemeMode

@Composable
public fun VerrouTheme(mode: ThemeMode = ThemeMode.SYSTEM, palette: Palette = Palette.DYNAMIC, content: @Composable () -> Unit) {
	val dark = when (mode) {
		ThemeMode.SYSTEM -> isSystemInDarkTheme()
		ThemeMode.LIGHT -> false
		ThemeMode.DARK -> true
	}
	val context = LocalContext.current
	val scheme = if (palette == Palette.DYNAMIC && Palettes.hasDynamic()) {
		if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
	} else {
		Palettes.scheme(palette, dark)
	}
	val activity = LocalActivity.current as? ComponentActivity
	SideEffect {
		val transparent = AndroidColor.TRANSPARENT
		val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
		activity?.enableEdgeToEdge(style, style)
	}
	MaterialTheme(colorScheme = scheme, content = content)
}

public object Palettes {

	public fun hasDynamic(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

	public fun accent(palette: Palette, dark: Boolean): Accent = when (palette) {
		Palette.DYNAMIC, Palette.BLUE -> if (dark) Accent(0xFF9ACBFA, 0xFF003352, 0xFF0F4A73, 0xFFCFE5FF) else Accent(0xFF2F628C, 0xFFFFFFFF, 0xFFCFE5FF, 0xFF001D33)
		Palette.GREEN -> if (dark) Accent(0xFFA1D39A, 0xFF0A390F, 0xFF235024, 0xFFBCF0B4) else Accent(0xFF3B6939, 0xFFFFFFFF, 0xFFBCF0B4, 0xFF002204)
		Palette.TERRACOTTA -> if (dark) Accent(0xFFFFB5A0, 0xFF561F0F, 0xFF723523, 0xFFFFDBD1) else Accent(0xFF8F4C38, 0xFFFFFFFF, 0xFFFFDBD1, 0xFF3A0B01)
		Palette.GRAPHITE -> if (dark) Accent(0xFFBBC7DB, 0xFF253140, 0xFF3C4858, 0xFFD7E3F8) else Accent(0xFF535F70, 0xFFFFFFFF, 0xFFD7E3F8, 0xFF101C2B)
	}

	public fun scheme(palette: Palette, dark: Boolean): ColorScheme {
		val accent = this.accent(palette, dark)
		val primary = Color(accent.primary)
		val onPrimary = Color(accent.onPrimary)
		val container = Color(accent.container)
		val onContainer = Color(accent.onContainer)
		return if (dark) {
			darkColorScheme(
				primary = primary,
				onPrimary = onPrimary,
				primaryContainer = container,
				onPrimaryContainer = onContainer,
				secondary = primary,
				onSecondary = onPrimary,
				secondaryContainer = container,
				onSecondaryContainer = onContainer,
				tertiary = primary,
				onTertiary = onPrimary,
				tertiaryContainer = container,
				onTertiaryContainer = onContainer,
				background = Color(0xFF111418),
				onBackground = Color(0xFFE1E2E8),
				surface = Color(0xFF111418),
				onSurface = Color(0xFFE1E2E8),
				surfaceVariant = Color(0xFF42474E),
				onSurfaceVariant = Color(0xFFC2C7CF),
				surfaceTint = primary,
				inverseSurface = Color(0xFFE1E2E8),
				inverseOnSurface = Color(0xFF2E3135),
				inversePrimary = Color(this.accent(palette, false).primary),
				outline = Color(0xFF8C9199),
				outlineVariant = Color(0xFF42474E),
				surfaceBright = Color(0xFF37393E),
				surfaceDim = Color(0xFF111418),
				surfaceContainerLowest = Color(0xFF0B0E13),
				surfaceContainerLow = Color(0xFF191C20),
				surfaceContainer = Color(0xFF1D2024),
				surfaceContainerHigh = Color(0xFF272A2F),
				surfaceContainerHighest = Color(0xFF32353A),
			)
		} else {
			lightColorScheme(
				primary = primary,
				onPrimary = onPrimary,
				primaryContainer = container,
				onPrimaryContainer = onContainer,
				secondary = primary,
				onSecondary = onPrimary,
				secondaryContainer = container,
				onSecondaryContainer = onContainer,
				tertiary = primary,
				onTertiary = onPrimary,
				tertiaryContainer = container,
				onTertiaryContainer = onContainer,
				background = Color(0xFFF8F9FC),
				onBackground = Color(0xFF191C20),
				surface = Color(0xFFF8F9FC),
				onSurface = Color(0xFF191C20),
				surfaceVariant = Color(0xFFDEE3EB),
				onSurfaceVariant = Color(0xFF42474E),
				surfaceTint = primary,
				inverseSurface = Color(0xFF2E3135),
				inverseOnSurface = Color(0xFFEFF0F6),
				inversePrimary = Color(this.accent(palette, true).primary),
				outline = Color(0xFF72777F),
				outlineVariant = Color(0xFFC2C7CF),
				surfaceBright = Color(0xFFF8F9FC),
				surfaceDim = Color(0xFFD8DAE0),
				surfaceContainerLowest = Color(0xFFFFFFFF),
				surfaceContainerLow = Color(0xFFF2F3F7),
				surfaceContainer = Color(0xFFECEEF3),
				surfaceContainerHigh = Color(0xFFE6E8EE),
				surfaceContainerHighest = Color(0xFFE1E2E8),
			)
		}
	}

	public data class Accent(public val primary: Long, public val onPrimary: Long, public val container: Long, public val onContainer: Long)
}

public val MaterialTheme.success: Color
	@Composable get() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5F) Color(0xFF8DD99A) else Color(0xFF146C2E)