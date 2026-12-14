// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.Window
import android.view.WindowManager
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.settings.LiquidGlassConfig
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.dpToPx
import java.util.function.Consumer

/**
 * Coordinates Android 12+ cross-window background blur and bottom-sheet clip outline
 * for [KeyboardTheme.STYLE_LIQUID_GLASS] on the IME SoftInputWindow.
 */
class LiquidGlassWindowController(private val service: LatinIME) {
    private val cornerRadiusPx = 24.dpToPx(service.resources).toFloat()
    private val blurDrawable = BlurRegionDrawable(cornerRadiusPx)
    private var blurListener: Consumer<Boolean>? = null
    private var lastBlurActive: Boolean? = null
    private var lastTopInsetPx = 0

    fun registerBlurListener() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || blurListener != null) return
        val wm = service.getSystemService(WindowManager::class.java) ?: return
        val listener = Consumer<Boolean> { enabled ->
            if (lastBlurActive != enabled) {
                lastBlurActive = enabled
                if (isLiquidGlassActive()) {
                    KeyboardSwitcher.getInstance().setThemeNeedsReload()
                }
            }
        }
        blurListener = listener
        wm.addCrossWindowBlurEnabledListener(listener)
    }

    fun unregisterBlurListener() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val listener = blurListener ?: return
        service.getSystemService(WindowManager::class.java)?.removeCrossWindowBlurEnabledListener(listener)
        blurListener = null
    }

    fun updateWindowBlur(topInsetPx: Int = lastTopInsetPx) {
        if (topInsetPx >= 0) {
            lastTopInsetPx = topInsetPx
        }
        val window: Window = service.window?.window ?: return
        if (!isLiquidGlassActive()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.setBackgroundBlurRadius(0)
            }
            return
        }

        blurDrawable.setTopInset(lastTopInsetPx)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setBackgroundDrawable(blurDrawable)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            LiquidGlassConfig.reload(service)
            val wm = service.getSystemService(WindowManager::class.java)
            val crossWindowBlurEnabled = wm?.isCrossWindowBlurEnabled == true
            lastBlurActive = crossWindowBlurEnabled
            val radius = if (crossWindowBlurEnabled) LiquidGlassConfig.blurRadius else 0
            window.setBackgroundBlurRadius(radius)
            blurDrawable.invalidateSelf()
        }
    }

    fun clearWindowBlur() {
        val window: Window = service.window?.window ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.setBackgroundBlurRadius(0)
        }
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    }

    private fun isLiquidGlassActive(): Boolean =
        KeyboardTheme.STYLE_LIQUID_GLASS == Settings.getValues().mColors.themeStyle

    private class BlurRegionDrawable(private val topCornerRadius: Float) : Drawable() {
        private var topInset: Int = 0

        fun setTopInset(insetPx: Int) {
            val clamped = insetPx.coerceAtLeast(0)
            if (topInset != clamped) {
                topInset = clamped
                invalidateSelf()
            }
        }

        override fun draw(canvas: Canvas) {
            // Intentionally transparent: visual frost & keys are drawn by MainKeyboardFrame/Views,
            // while DecorView reads getOutline() to clip cross-window blur to the keyboard bounds.
        }

        override fun setAlpha(alpha: Int) {}

        override fun setColorFilter(colorFilter: ColorFilter?) {}

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

        override fun getOutline(outline: Outline) {
            val b = bounds
            val top = topInset.coerceAtMost(b.height())
            val radius = topCornerRadius.toInt().coerceAtLeast(0)
            // Extend bottom by cornerRadius so only top-left & top-right corners appear rounded.
            outline.setRoundRect(b.left, b.top + top, b.right, b.bottom + radius, topCornerRadius)
            outline.alpha = 1f
        }
    }
}
