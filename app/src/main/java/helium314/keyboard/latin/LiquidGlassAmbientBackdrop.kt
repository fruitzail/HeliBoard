// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.graphics.ColorUtils
import helium314.keyboard.latin.settings.LiquidGlassConfig
import helium314.keyboard.latin.utils.dpToPx
import helium314.keyboard.latin.utils.isDarkColor

/**
 * Draws the 24dp top-rounded translucent glass sheet, optional zero-permission
 * WallpaperColors ambient color mesh (for main-key bevel refraction depth),
 * and crisp top specular rim highlight.
 */
class LiquidGlassSheetDrawable(
    context: Context,
    private val backdropColor: Int,
) : Drawable() {
    private val cornerRadiusPx = 24.dpToPx(context.resources).toFloat()
    private val rimWidthPx = 1.dpToPx(context.resources).toFloat().coerceAtLeast(1f)
    private val isDark = isDarkColor(backdropColor)

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = backdropColor
        style = Paint.Style.FILL
    }
    private val meshPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = rimWidthPx
        color = if (isDark) 0x45FFFFFF else 0x80FFFFFF.toInt()
    }

    private val path = Path()
    private val rectF = RectF()
    private val orbColors: IntArray = extractWallpaperOrbs(context, isDark)
    private var lastW = -1
    private var lastH = -1
    private var orb1Shader: Shader? = null
    private var orb2Shader: Shader? = null
    private var orb3Shader: Shader? = null

    private fun extractWallpaperOrbs(context: Context, dark: Boolean): IntArray {
        val defaults = if (dark) {
            intArrayOf(Color.rgb(56, 189, 248), Color.rgb(129, 140, 248), Color.rgb(45, 212, 191))
        } else {
            intArrayOf(Color.rgb(56, 189, 248), Color.rgb(167, 139, 250), Color.rgb(96, 165, 250))
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return defaults
        return runCatching {
            val wc = WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                ?: return@runCatching defaults
            val p = wc.primaryColor.toArgb()
            val s = wc.secondaryColor?.toArgb() ?: p
            val t = wc.tertiaryColor?.toArgb() ?: s
            intArrayOf(p, s, t)
        }.getOrDefault(defaults)
    }

    private fun rebuildGeometry(w: Int, h: Int) {
        if (w == lastW && h == lastH) return
        lastW = w
        lastH = h
        rectF.set(0f, 0f, w.toFloat(), h.toFloat())
        path.reset()
        val radii = floatArrayOf(
            cornerRadiusPx, cornerRadiusPx,
            cornerRadiusPx, cornerRadiusPx,
            0f, 0f,
            0f, 0f,
        )
        path.addRoundRect(rectF, radii, Path.Direction.CW)

        if (w > 0 && h > 0) {
            val orbAlpha = if (isDark) 42 else 34
            val r1 = maxOf(w * 0.55f, 1f)
            val r2 = maxOf(w * 0.50f, 1f)
            val r3 = maxOf(w * 0.60f, 1f)
            orb1Shader = RadialGradient(
                w * 0.18f, h * 0.22f, r1,
                ColorUtils.setAlphaComponent(orbColors[0], orbAlpha),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
            orb2Shader = RadialGradient(
                w * 0.84f, h * 0.28f, r2,
                ColorUtils.setAlphaComponent(orbColors[1], orbAlpha),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
            orb3Shader = RadialGradient(
                w * 0.50f, h * 0.92f, r3,
                ColorUtils.setAlphaComponent(orbColors[2], (orbAlpha * 0.8f).toInt()),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width()
        val h = b.height()
        if (w <= 0 || h <= 0) return
        rebuildGeometry(w, h)

        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        canvas.clipPath(path)

        canvas.drawPath(path, basePaint)

        if (LiquidGlassConfig.wallpaperMeshEnabled) {
            orb1Shader?.let { meshPaint.shader = it; canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), meshPaint) }
            orb2Shader?.let { meshPaint.shader = it; canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), meshPaint) }
            orb3Shader?.let { meshPaint.shader = it; canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), meshPaint) }
        }

        // Top specular rim edge
        canvas.drawPath(path, rimPaint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        basePaint.alpha = (Color.alpha(backdropColor) * alpha) / 255
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        // Sheet tint is controlled explicitly via backdropColor to preserve rim and wallpaper mesh fidelity.
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
