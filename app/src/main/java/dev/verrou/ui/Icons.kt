package dev.verrou.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

public object Icons {

	public val Back: ImageVector by lazy { Icons.stroke("back", "M19 12H5M11 18l-6-6 6-6") }
	public val Chevron: ImageVector by lazy { Icons.stroke("chevron", "M9 6l6 6-6 6") }
	public val Check: ImageVector by lazy { Icons.stroke("check", "M5 12l5 5 9-10", 2.5F) }
	public val Close: ImageVector by lazy { Icons.stroke("close", "M6 6l12 12M18 6L6 18") }
	public val Lock: ImageVector by lazy { Icons.stroke("lock", "M7 11h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2zM8 11V7a4 4 0 0 1 8 0v4") }
	public val Search: ImageVector by lazy { Icons.stroke("search", "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14zM20 20l-4-4") }
	public val Settings: ImageVector by lazy { Icons.stroke("settings", "M4 7h10M18 7h2M14 7a2 2 0 1 0 4 0 2 2 0 0 0-4 0M4 17h4M12 17h8M8 17a2 2 0 1 0 4 0 2 2 0 0 0-4 0") }
	public val History: ImageVector by lazy { Icons.stroke("history", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7v5l3 2") }
	public val Shield: ImageVector by lazy { Icons.stroke("shield", "M12 3l8 3v6c0 4.5-3.4 8.3-8 9-4.6-.7-8-4.5-8-9V6zM8.5 12l2.5 2.5 4.5-5") }
	public val ShieldOff: ImageVector by lazy { Icons.stroke("shield_off", "M12 3l8 3v6c0 4.5-3.4 8.3-8 9-4.6-.7-8-4.5-8-9V6zM4 4l16 16") }
	public val Info: ImageVector by lazy { Icons.stroke("info", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 11v5M12 8h.01") }
	public val Timer: ImageVector by lazy { Icons.stroke("timer", "M12 5a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM12 9v4l2 2M9 2h6") }
	public val Plus: ImageVector by lazy { Icons.stroke("plus", "M12 5v14M5 12h14") }
	public val Backspace: ImageVector by lazy { Icons.stroke("backspace", "M21 5H9l-6 7 6 7h12zM17 9l-5 6M12 9l5 6") }
	public val Fingerprint: ImageVector by lazy { Icons.stroke("fingerprint", "M12 11v3a8 8 0 0 0 1.5 4.7M8.6 7.6A5 5 0 0 1 17 11v1M7 11a5 5 0 0 1 .4-2M7 14a12 12 0 0 0 1.2 5M17 15a14 14 0 0 1-.6 3.5M5 5.5A9 9 0 0 1 21 11M3 9a9 9 0 0 1 .7-2M3 13v-2", 1.8F) }
	public val Accessibility: ImageVector by lazy { Icons.stroke("accessibility", "M12 3a1.5 1.5 0 1 0 0 3 1.5 1.5 0 0 0 0-3zM5 8l7 1.5L19 8M12 9.5V14l-3 6M12 14l3 6") }
	public val Layers: ImageVector by lazy { Icons.stroke("layers", "M5 7h11a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2zM8 3h11a2 2 0 0 1 2 2v9") }
	public val Battery: ImageVector by lazy { Icons.stroke("battery", "M9 4h6a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM10 2h4M13 8l-3 5h4l-3 5") }
	public val Phone: ImageVector by lazy { Icons.stroke("phone", "M9 2h6a3 3 0 0 1 3 3v14a3 3 0 0 1-3 3H9a3 3 0 0 1-3-3V5a3 3 0 0 1 3-3zM11 18h2") }
	public val Code: ImageVector by lazy { Icons.stroke("code", "M8 7l-5 5 5 5M16 7l5 5-5 5") }
	public val NoAds: ImageVector by lazy { Icons.stroke("no_ads", "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM5.6 5.6l12.8 12.8") }
	public val Eye: ImageVector by lazy { Icons.stroke("eye", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z") }
	public val EyeOff: ImageVector by lazy { Icons.stroke("eye_off", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12zM12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6zM4 4l16 16") }
	public val More: ImageVector by lazy { Icons.stroke("more", "M12 4.5v.01M12 12v.01M12 19.5v.01", 3F) }

	private fun stroke(name: String, path: String, width: Float = 2F): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24F, 24F)
		.addPath(
			pathData = PathParser().parsePathString(path).toNodes(),
			fill = null,
			stroke = SolidColor(Color.Black),
			strokeLineWidth = width,
			strokeLineCap = StrokeCap.Round,
			strokeLineJoin = StrokeJoin.Round,
		)
		.build()
}