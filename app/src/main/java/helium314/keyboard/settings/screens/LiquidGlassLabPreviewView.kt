// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.MotionEvent
import android.view.View
import androidx.annotation.RequiresApi
import androidx.core.graphics.ColorUtils
import helium314.keyboard.keyboard.LiquidGlassLightSensor
import helium314.keyboard.latin.settings.LiquidGlassConfig
import helium314.keyboard.latin.utils.dpToPx
import kotlin.math.abs

/**
 * Interactive AGSL preview card inside Liquid Glass Lab.
 * Simulates app content blurred behind a translucent glass sheet and renders tactile
 * glass keycaps with spring press physics (omega=16, zeta=0.6).
 */
class LiquidGlassLabPreviewView(context: Context) : View(context) {
    private data class PreviewKey(
        val label: String,
        val rect: RectF = RectF(),
        val isAction: Boolean = false,
        val isPill: Boolean = false,
        var pressed: Boolean = false,
        var scale: Float = 1f,
        var velocity: Float = 0f,
    )

    private val keys = listOf(
        PreviewKey("Q"),
        PreviewKey("W"),
        PreviewKey("E"),
        PreviewKey("Space", isPill = true),
        PreviewKey("Enter", isAction = true, isPill = true),
    )

    private var blurPx = LiquidGlassConfig.DEFAULT_BLUR_RADIUS
    private var opacity = LiquidGlassConfig.DEFAULT_BACKDROP_OPACITY
    private var specular = LiquidGlassConfig.DEFAULT_SPECULAR
    private var dispersion = LiquidGlassConfig.DEFAULT_DISPERSION
    private var springsEnabled = LiquidGlassConfig.DEFAULT_SPRINGS
    private var tiltEnabled = LiquidGlassConfig.DEFAULT_TILT_LIGHT
    private var meshEnabled = LiquidGlassConfig.DEFAULT_WALLPAPER_MESH
    private var contrastHalo = LiquidGlassConfig.DEFAULT_CONTRAST_HALO
    private var isDarkMode = true

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val sheetPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.dpToPx(resources).toFloat().coerceAtLeast(1f)
    }
    private val fallbackKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheetPath = Path()
    private val sheetRect = RectF()
    private var lastFrameNs = 0L

    private val api33: Api33PreviewHelper? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Api33PreviewHelper(keys.size) else null

    fun updateParams(
        blurPx: Int,
        opacity: Float,
        specular: Float,
        dispersion: Float,
        springsEnabled: Boolean,
        tiltEnabled: Boolean,
        meshEnabled: Boolean,
        contrastHalo: Boolean,
        darkMode: Boolean,
    ) {
        this.blurPx = blurPx
        this.opacity = opacity
        this.specular = specular
        this.dispersion = dispersion
        this.springsEnabled = springsEnabled
        this.tiltEnabled = tiltEnabled
        this.meshEnabled = meshEnabled
        this.contrastHalo = contrastHalo
        this.isDarkMode = darkMode
        invalidate()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && tiltEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            LiquidGlassLightSensor.register(this)
        } else {
            LiquidGlassLightSensor.unregister(this)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        LiquidGlassLightSensor.unregister(this)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val x = event.x
                val y = event.y
                var changed = false
                for (k in keys) {
                    val hit = k.rect.contains(x, y)
                    if (k.pressed != hit) {
                        k.pressed = hit
                        changed = true
                    }
                }
                if (changed) {
                    lastFrameNs = System.nanoTime()
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                var changed = false
                for (k in keys) {
                    if (k.pressed) {
                        k.pressed = false
                        changed = true
                    }
                }
                if (changed) {
                    lastFrameNs = System.nanoTime()
                    invalidate()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        val pad = 12.dpToPx(resources).toFloat()
        val gap = 8.dpToPx(resources).toFloat()
        val sheetTop = h * 0.24f
        sheetRect.set(0f, sheetTop, w.toFloat(), h.toFloat())
        val sheetRadius = 22.dpToPx(resources).toFloat()
        sheetPath.reset()
        sheetPath.addRoundRect(
            sheetRect,
            floatArrayOf(sheetRadius, sheetRadius, sheetRadius, sheetRadius, 0f, 0f, 0f, 0f),
            Path.Direction.CW,
        )

        val row1Top = sheetTop + pad
        val rowH = ((h - sheetTop - pad * 2 - gap) * 0.5f).coerceAtLeast(36f)
        val row1W = (w - pad * 2 - gap * 2) / 3f
        for (i in 0..2) {
            val left = pad + i * (row1W + gap)
            keys[i].rect.set(left, row1Top, left + row1W, row1Top + rowH)
        }
        val row2Top = row1Top + rowH + gap
        val spaceW = (w - pad * 2 - gap) * 0.68f
        keys[3].rect.set(pad, row2Top, pad + spaceW, row2Top + rowH)
        keys[4].rect.set(pad + spaceW + gap, row2Top, w - pad, row2Top + rowH)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Step spring animations
        val nowNs = System.nanoTime()
        var animating = false
        if (springsEnabled) {
            val dt = if (lastFrameNs == 0L) 0.016f else ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.032f)
            lastFrameNs = nowNs
            for (k in keys) {
                val target = if (k.pressed) 1.08f else 1.0f
                if (k.pressed || abs(k.scale - 1f) > 0.001f || abs(k.velocity) > 0.01f) {
                    var rem = dt
                    while (rem > 0f) {
                        val step = minOf(rem, 0.008f)
                        val accel = -256f * (k.scale - target) - 19.2f * k.velocity
                        k.velocity += accel * step
                        k.scale += k.velocity * step
                        rem -= step
                    }
                    if (!k.pressed && abs(k.scale - 1f) <= 0.001f && abs(k.velocity) <= 0.01f) {
                        k.scale = 1f
                        k.velocity = 0f
                    } else {
                        animating = true
                    }
                }
            }
        } else {
            for (k in keys) {
                k.scale = if (k.pressed) 1.04f else 1f
                k.velocity = 0f
            }
        }

        // Draw simulated underlying app (sharp above sheet, blurred inside sheet bounds)
        drawSimulatedAppContent(canvas, w, h, blurred = false)

        canvas.save()
        canvas.clipPath(sheetPath)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && canvas.isHardwareAccelerated && api33 != null) {
            api33.drawBlurredBackdrop(canvas, width, height, (blurPx * 0.45f)) { bc ->
                drawSimulatedAppContent(bc, w, h, blurred = true)
            }
        } else {
            drawSimulatedAppContent(canvas, w, h, blurred = true)
        }

        // Translucent sheet tint + optional wallpaper mesh
        val baseSheetRgb = if (isDarkMode) Color.rgb(13, 17, 23) else Color.rgb(238, 244, 250)
        sheetPaint.shader = null
        sheetPaint.color = ColorUtils.setAlphaComponent(baseSheetRgb, (opacity * 255f).toInt().coerceIn(28, 235))
        canvas.drawRect(sheetRect, sheetPaint)

        if (meshEnabled) {
            sheetPaint.shader = LinearGradient(
                0f, sheetRect.top, w, h,
                intArrayOf(0x2838BDF8, 0x20A855F7, 0x22EC4899),
                null,
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(sheetRect, sheetPaint)
        }

        rimPaint.color = if (isDarkMode) 0x45FFFFFF else 0x80FFFFFF.toInt()
        canvas.drawPath(sheetPath, rimPaint)
        canvas.restore()

        // Draw interactive glass keycaps
        val keyRadius = 14.dpToPx(resources).toFloat()
        val bevelPx = 11.dpToPx(resources).toFloat()
        val keyAlpha = (opacity * 255f * 1.18f).toInt().coerceIn(36, 215)
        val keyTint = if (isDarkMode) Color.argb(keyAlpha, 42, 52, 70) else Color.argb(keyAlpha, 255, 255, 255)
        val actionTint = if (isDarkMode) Color.argb(196, 56, 189, 248) else Color.argb(196, 10, 132, 255)
        val labelColor = if (isDarkMode) Color.rgb(248, 250, 252) else Color.rgb(15, 23, 42)
        val lx = if (tiltEnabled) LiquidGlassLightSensor.lightDirX else LiquidGlassLightSensor.DEFAULT_X
        val ly = if (tiltEnabled) LiquidGlassLightSensor.lightDirY else LiquidGlassLightSensor.DEFAULT_Y

        for (i in keys.indices) {
            val k = keys[i]
            val kw = k.rect.width()
            val kh = k.rect.height()
            if (kw <= 0f || kh <= 0f) continue

            canvas.save()
            canvas.translate(k.rect.left, k.rect.top)
            if (k.scale != 1f) {
                canvas.scale(k.scale, k.scale, kw * 0.5f, kh * 0.5f)
            }
            val pressVal = if (k.pressed) maxOf(((k.scale - 1f) / 0.08f).coerceIn(0f, 1.2f), 1f)
            else ((k.scale - 1f) / 0.08f).coerceIn(0f, 1.2f)
            val tint = if (k.isAction) actionTint else keyTint
            val rad = if (k.isPill) minOf(kw, kh) * 0.5f else keyRadius

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && api33 != null) {
                api33.drawKey(
                    canvas = canvas,
                    index = i,
                    w = kw,
                    h = kh,
                    radius = rad,
                    bevel = bevelPx,
                    lx = lx,
                    ly = ly,
                    tint = tint,
                    isDark = isDarkMode,
                    press = pressVal,
                    specStrength = specular,
                    disp = dispersion,
                )
            } else {
                fallbackKeyPaint.color = tint
                canvas.drawRoundRect(0f, 0f, kw, kh, rad, rad, fallbackKeyPaint)
            }

            textPaint.color = if (k.isAction) Color.WHITE else labelColor
            textPaint.textSize = (if (k.isPill) 14 else 17).dpToPx(resources).toFloat()
            if (contrastHalo && !k.isAction) {
                textPaint.setShadowLayer(2.2f, 0f, 0.5f, if (isDarkMode) 0x90000000.toInt() else 0x99FFFFFF.toInt())
            } else {
                textPaint.clearShadowLayer()
            }
            val fm = textPaint.fontMetrics
            val baseline = kh * 0.5f - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText(k.label, kw * 0.5f, baseline, textPaint)
            canvas.restore()
        }

        if (animating) {
            postInvalidateOnAnimation()
        }
    }

    private fun drawSimulatedAppContent(canvas: Canvas, w: Float, h: Float, blurred: Boolean) {
        bgPaint.shader = LinearGradient(
            0f, 0f, w, h,
            if (isDarkMode) intArrayOf(0xFF0F172A.toInt(), 0xFF1E1B4B.toInt(), 0xFF082F49.toInt())
            else intArrayOf(0xFFE0F2FE.toInt(), 0xFFEDE9FE.toInt(), 0xFFFCE7F3.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        // Vivid bubbles/chat chips underneath so blur & transparency changes are unmistakable
        bgPaint.color = 0xFF0EA5E9.toInt()
        canvas.drawRoundRect(w * 0.08f, h * 0.08f, w * 0.62f, h * 0.34f, 24f, 24f, bgPaint)
        bgPaint.color = 0xFFEC4899.toInt()
        canvas.drawCircle(w * 0.80f, h * 0.42f, minOf(w, h) * 0.24f, bgPaint)
        bgPaint.color = 0xFF8B5CF6.toInt()
        canvas.drawRoundRect(w * 0.14f, h * 0.50f, w * 0.66f, h * 0.88f, 28f, 28f, bgPaint)
        bgPaint.color = 0xFF10B981.toInt()
        canvas.drawCircle(w * 0.78f, h * 0.80f, minOf(w, h) * 0.18f, bgPaint)

        if (!blurred) {
            textPaint.clearShadowLayer()
            textPaint.color = Color.WHITE
            textPaint.textSize = 12.dpToPx(resources).toFloat()
            canvas.drawText("Tap keys below to test spring + optics", w * 0.35f, h * 0.17f, textPaint)
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private class Api33PreviewHelper(keyCount: Int) {
        private val backdropNode = RenderNode("LabBackdrop")
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val shaders = Array(keyCount) { RuntimeShader(PREVIEW_KEY_AGSL) }

        fun drawBlurredBackdrop(
            canvas: Canvas,
            w: Int,
            h: Int,
            blurRadius: Float,
            drawContent: (Canvas) -> Unit,
        ) {
            if (blurRadius > 0.5f) {
                backdropNode.setRenderEffect(
                    RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP),
                )
            } else {
                backdropNode.setRenderEffect(null)
            }
            backdropNode.setPosition(0, 0, w, h)
            val rec = backdropNode.beginRecording(w, h)
            drawContent(rec)
            backdropNode.endRecording()
            canvas.drawRenderNode(backdropNode)
        }

        fun drawKey(
            canvas: Canvas,
            index: Int,
            w: Float,
            h: Float,
            radius: Float,
            bevel: Float,
            lx: Float,
            ly: Float,
            tint: Int,
            isDark: Boolean,
            press: Float,
            specStrength: Float,
            disp: Float,
        ) {
            val shader = shaders[index]
            shader.setFloatUniform("uSize", w, h)
            shader.setFloatUniform("uRadius", radius)
            shader.setFloatUniform("uBevel", bevel)
            shader.setFloatUniform("uLightDir", lx, ly)
            shader.setFloatUniform(
                "uTint",
                Color.red(tint) / 255f,
                Color.green(tint) / 255f,
                Color.blue(tint) / 255f,
                Color.alpha(tint) / 255f,
            )
            shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
            shader.setFloatUniform("uPress", press)
            shader.setFloatUniform("uSpecStrength", specStrength)
            shader.setFloatUniform("uDispersion", disp)

            paint.shader = shader
            canvas.drawRect(0f, 0f, w, h, paint)
        }

        companion object {
            private const val PREVIEW_KEY_AGSL = """
                uniform float2 uSize;
                uniform float  uRadius;
                uniform float  uBevel;
                uniform float2 uLightDir;
                uniform float4 uTint;
                uniform float  uIsDark;
                uniform float  uPress;
                uniform float  uSpecStrength;
                uniform float  uDispersion;

                float sdRoundedBox(float2 p, float2 b, float r) {
                    float2 q = abs(p) - b + r;
                    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
                }

                half4 main(float2 coord) {
                    float2 center = uSize * 0.5;
                    float2 halfSize = max(center - float2(1.5), float2(1.0));
                    float r = min(uRadius, min(halfSize.x, halfSize.y));
                    float2 p = coord - center;
                    float d = sdRoundedBox(p, halfSize, r);
                    float shadowAlpha = (1.0 - smoothstep(-0.5, 2.2, d - 0.6)) * 0.16;
                    float cov = clamp(0.5 - d / 1.35, 0.0, 1.0);
                    if (cov <= 0.004 && shadowAlpha <= 0.002) return half4(0.0);

                    float2 n = float2(
                        sdRoundedBox(p + float2(1.0, 0.0), halfSize, r) - sdRoundedBox(p - float2(1.0, 0.0), halfSize, r),
                        sdRoundedBox(p + float2(0.0, 1.0), halfSize, r) - sdRoundedBox(p - float2(0.0, 1.0), halfSize, r)
                    );
                    float nLen = length(n);
                    n = (nLen > 0.0001) ? (n / nLen) : float2(0.0, -1.0);

                    float t = clamp(-d / max(uBevel, 1.0), 0.0, 1.0);
                    float slope = (1.0 - t) * (1.0 - t);
                    float facing = dot(n, -uLightDir);
                    float lobeF = pow(max(facing, 0.0), 4.5);
                    float lobeB = pow(max(-facing, 0.0), 4.5);
                    float bandW = clamp(uBevel * 0.45, 2.5, 7.0);
                    float glowIn = clamp((-d - 0.8) / 1.8, 0.0, 1.0);
                    float glow = glowIn * pow(clamp(1.0 - (-d - 2.2) / bandW, 0.0, 1.0), 1.5);
                    float hair = clamp(1.0 - abs(d + 0.9) / 1.6, 0.0, 1.0);

                    float3 dispTint = float3(
                        0.045 * max(n.x, 0.0) - 0.032 * max(-n.x, 0.0),
                        0.015,
                        0.055 * max(-n.x, 0.0) - 0.022 * max(n.x, 0.0)
                    ) * slope * uDispersion;

                    float verticalSheen = (0.5 - p.y / max(uSize.y, 1.0)) * mix(0.08, 0.05, uIsDark);
                    float3 bodyRgb = clamp(uTint.rgb + float3(verticalSheen) + dispTint, float3(0.0), float3(1.0));
                    float bodyAlpha = clamp(uTint.a + uPress * mix(0.16, 0.22, uIsDark), 0.0, 0.96);

                    float specScale = mix(0.95, 0.72, uIsDark) * (1.0 + 0.35 * uPress) * uSpecStrength;
                    float fresnel = pow(1.0 - t, 2.2) * 0.24;
                    float spec = clamp((hair * (0.82 * (lobeF + lobeB) + 0.16 + fresnel) + glow * (0.28 * lobeF + 0.10 * lobeB)) * specScale, 0.0, 0.96);
                    float outerRim = clamp(1.0 - abs(d + 0.15) / 1.05, 0.0, 1.0);
                    float rimDarkA = outerRim * mix(0.14, 0.24, uIsDark);
                    float3 glassRgb = clamp(mix(bodyRgb, float3(1.0), spec * 0.82) + float3(spec * 0.30), float3(0.0), float3(1.0));
                    float glassA = clamp(max(bodyAlpha, spec * 0.94), 0.0, 1.0) * cov;
                    float outA = clamp(glassA + max(shadowAlpha, rimDarkA) * (1.0 - glassA), 0.0, 1.0);
                    return half4(half3(glassRgb * glassA), half(outA));
                }
            """
        }
    }
}
