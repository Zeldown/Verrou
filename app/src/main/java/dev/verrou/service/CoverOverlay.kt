package dev.verrou.service

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import dev.verrou.R
import dev.verrou.Verrou
import dev.verrou.data.Palette
import dev.verrou.data.ThemeMode
import dev.verrou.lock.Guard
import dev.verrou.ui.theme.Palettes

public class CoverOverlay(private val context: Context, private val type: Int) {

	private val windowManager: WindowManager = this.context.getSystemService(WindowManager::class.java)

	private val views: MutableList<View> = ArrayList()

	public fun show(covers: List<Guard.Cover>) {
		while (this.views.size > covers.size) {
			this.windowManager.removeViewImmediate(this.views.removeAt(this.views.size - 1))
		}
		covers.forEachIndexed { index, cover ->
			val params = this.params(cover)
			if (index < this.views.size) {
				this.windowManager.updateViewLayout(this.views[index], params)
			} else {
				val view = this.create()
				this.windowManager.addView(view, params)
				this.views += view
			}
		}
	}

	public fun hide() {
		this.show(emptyList())
	}

	private fun create(): View {
		val state = Verrou.of(this.context).store.current.value
		val night = when (state?.themeMode) {
			ThemeMode.LIGHT -> false
			ThemeMode.DARK -> true
			else -> this.context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
		}
		val layout = FrameLayout(this.context)
		layout.setBackgroundColor(if (night) Color.rgb(17, 20, 24) else Color.rgb(248, 249, 252))
		layout.isClickable = true
		layout.isFocusable = false
		val icon = ImageView(this.context)
		icon.setImageResource(R.drawable.ic_lock)
		val palette = state?.palette ?: Palette.DYNAMIC
		icon.setColorFilter(if (palette == Palette.DYNAMIC && Palettes.hasDynamic()) this.context.getColor(if (night) android.R.color.system_accent1_200 else android.R.color.system_accent1_600) else Palettes.accent(palette, night).primary.toInt())
		val size = (48 * this.context.resources.displayMetrics.density).toInt()
		layout.addView(icon, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
		return layout
	}

	private fun params(cover: Guard.Cover): WindowManager.LayoutParams {
		val rect = cover.bounds
		val touch = if (cover.touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
		val params = WindowManager.LayoutParams(
			rect.width(),
			rect.height(),
			this.type,
			WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_SECURE or touch,
			PixelFormat.OPAQUE,
		)
		params.gravity = Gravity.TOP or Gravity.START
		params.x = rect.left
		params.y = rect.top
		params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
		params.windowAnimations = 0
		return params
	}
}