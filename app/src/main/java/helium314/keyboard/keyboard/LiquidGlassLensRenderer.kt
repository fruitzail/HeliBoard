// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import androidx.core.graphics.ColorUtils
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.settings.LiquidGlassConfig
import helium314.keyboard.latin.utils.dpToPx
import helium314.keyboard.latin.utils.isDarkColor
import java.util.WeakHashMap

/**
 * Lint-safe bridge for API 29+/33+ Liquid Glass v2 rendering:
 * - Static RenderNode idle-key cache (120fps)
 * - AGSL SDF keycap shaders with dual-lobe specular + chromatic edge dispersion
 * - Live RenderEffect + RuntimeShader backdrop refraction for Key Previews & Accent Popups
 */
object LiquidGlassShaderBridge {
    @JvmStatic
    fun createKeyPainter(resources: Resources): LiquidGlassKeyPainter = LiquidGlassKeyPainter(resources)

    @JvmStatic
    fun createStaticKeyCache(): LiquidGlassStaticKeyCache = LiquidGlassStaticKeyCache()

    @JvmStatic
    fun applyPillBackgroundIfSupported(view: View, colors: Colors, colorType: ColorType): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (KeyboardTheme.STYLE_LIQUID_GLASS != colors.themeStyle) return false
        val res = view.resources
        val insetH = 8.dpToPx(res)
        val insetV = 4.dpToPx(res)
        val radiusPx = 16.dpToPx(res).toFloat()
        val isDark = isDarkColor(colors.get(ColorType.MAIN_BACKGROUND))
        val tint = colors.get(colorType)
        view.background = LiquidGlassPillDrawable(
            tintColor = tint,
            isDark = isDark,
            cornerRadiusPx = radiusPx,
            minIntrinsicWidth = 64.dpToPx(res),
            minIntrinsicHeight = 32.dpToPx(res),
            insetLeft = insetH,
            insetTop = insetV,
            insetRight = insetH,
            insetBottom = insetV,
        )
        return true
    }

    @JvmStatic
    fun applyCardBackgroundIfSupported(view: View, colors: Colors): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (KeyboardTheme.STYLE_LIQUID_GLASS != colors.themeStyle) return false
        val res = view.resources
        val isDark = isDarkColor(colors.get(ColorType.MAIN_BACKGROUND))
        val tint = colors.get(ColorType.KEY_BACKGROUND)
        view.background = LiquidGlassPillDrawable(
            tintColor = tint,
            isDark = isDark,
            cornerRadiusPx = 14.dpToPx(res).toFloat(),
            minIntrinsicWidth = 48.dpToPx(res),
            minIntrinsicHeight = 32.dpToPx(res),
        )
        return true
    }

    @JvmStatic
    fun applyRefractiveKeyPreviewBackground(
        view: View,
        colors: Colors,
        sourceNode: Any?,
        offsetX: Int,
        offsetY: Int,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (KeyboardTheme.STYLE_LIQUID_GLASS != colors.themeStyle) return false
        val res = view.resources
        val mainBg = colors.get(ColorType.MAIN_BACKGROUND)
        val isDark = isDarkColor(mainBg)
        val base = if (isDark) colors.get(ColorType.KEY_BACKGROUND) else Color.WHITE
        val previewTint = ColorUtils.setAlphaComponent(base, maxOf(Color.alpha(base), 92))
        val padH = 5.dpToPx(res)
        val padBottom = 60.dpToPx(res)
        val minW = 35.dpToPx(res) + padH * 2
        val minH = 5.dpToPx(res) + padH + padBottom

        val node = sourceNode as? RenderNode
        view.background = if (node != null) {
            LiquidGlassRefractiveDrawable(
                sourceNode = node,
                offsetX = offsetX.toFloat(),
                offsetY = offsetY.toFloat(),
                sheetBackdropColor = mainBg,
                tintColor = previewTint,
                isDark = isDark,
                cornerRadiusPx = 16.dpToPx(res).toFloat(),
                bevelPx = 14.dpToPx(res).toFloat(),
                refractPx = 18.dpToPx(res).toFloat(),
                blurPx = 6.dpToPx(res).toFloat(),
                minIntrinsicWidth = minW,
                minIntrinsicHeight = minH,
                padLeft = padH,
                padTop = padH,
                padRight = padH,
                padBottom = padBottom,
            )
        } else {
            LiquidGlassPillDrawable(
                tintColor = ColorUtils.setAlphaComponent(base, maxOf(Color.alpha(base), 228)),
                isDark = isDark,
                cornerRadiusPx = 16.dpToPx(res).toFloat(),
                minIntrinsicWidth = minW,
                minIntrinsicHeight = minH,
                padLeft = padH,
                padTop = padH,
                padRight = padH,
                padBottom = padBottom,
            )
        }
        return true
    }

    @JvmStatic
    fun applyRefractivePopupBackground(
        view: View,
        colors: Colors,
        sourceNode: Any?,
        offsetX: Int,
        offsetY: Int,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        if (KeyboardTheme.STYLE_LIQUID_GLASS != colors.themeStyle) return false
        val node = sourceNode as? RenderNode ?: return false
        val res = view.resources
        val mainBg = colors.get(ColorType.MAIN_BACKGROUND)
        val isDark = isDarkColor(mainBg)
        val base = if (isDark) colors.get(ColorType.KEY_BACKGROUND) else Color.WHITE
        val popupTint = ColorUtils.setAlphaComponent(base, maxOf(Color.alpha(base), 104))

        view.background = LiquidGlassRefractiveDrawable(
            sourceNode = node,
            offsetX = offsetX.toFloat(),
            offsetY = offsetY.toFloat(),
            sheetBackdropColor = mainBg,
            tintColor = popupTint,
            isDark = isDark,
            cornerRadiusPx = 18.dpToPx(res).toFloat(),
            bevelPx = 14.dpToPx(res).toFloat(),
            refractPx = 16.dpToPx(res).toFloat(),
            blurPx = 7.dpToPx(res).toFloat(),
            minIntrinsicWidth = -1,
            minIntrinsicHeight = -1,
        )
        return true
    }
}

class LiquidGlassStaticKeyCache {
    private val impl: Api29StaticKeyCache? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Api29StaticKeyCache() else null

    var isDirty: Boolean = true
        private set

    fun isSupported(): Boolean = impl != null

    fun invalidate() {
        isDirty = true
    }

    fun beginRecord(width: Int, height: Int): Canvas? {
        val cache = impl ?: return null
        if (width <= 0 || height <= 0) return null
        return cache.beginRecord(width, height)
    }

    fun endRecord() {
        impl?.endRecord()
        isDirty = false
    }

    fun draw(canvas: Canvas) {
        impl?.draw(canvas)
    }

    fun getRawRenderNode(): Any? = impl?.node

    fun clear() {
        isDirty = true
        impl?.clear()
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private class Api29StaticKeyCache {
    val node = RenderNode("LiquidGlassStaticKeys")

    fun beginRecord(width: Int, height: Int): Canvas {
        node.setPosition(0, 0, width, height)
        return node.beginRecording(width, height)
    }

    fun endRecord() {
        node.endRecording()
    }

    fun draw(canvas: Canvas) {
        if (node.hasDisplayList()) {
            canvas.drawRenderNode(node)
        }
    }

    fun clear() {
        node.discardDisplayList()
    }
}

class LiquidGlassKeyPainter(resources: Resources) {
    private val impl: LiquidGlassKeyRenderer? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) LiquidGlassKeyRenderer(resources) else null

    fun isSupported(): Boolean = impl != null

    fun drawKey(
        canvas: Canvas,
        key: Key,
        width: Int,
        height: Int,
        colors: Colors,
        springScale: Float,
        showIdleBorder: Boolean,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            impl?.drawKey(canvas, key, width, height, colors, springScale, showIdleBorder)
        }
    }

    fun clear() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            impl?.clear()
        }
    }
}

private const val LENS_KEY_AGSL = """
    uniform float2 uSize;
    uniform float  uRadius;
    uniform float  uBevel;
    uniform float2 uLightDir;
    uniform float4 uTint;
    uniform float  uIsDark;
    uniform float  uPress;
    uniform float  uBorder;
    uniform float  uSpecStrength;
    uniform float  uDispersion;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + r;
        return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
    }

    half4 main(float2 coord) {
        float2 center = uSize * 0.5;
        float pad = 1.5;
        float2 halfSize = max(center - float2(pad), float2(1.0));
        float r = min(uRadius, min(halfSize.x, halfSize.y));
        float2 p = coord - center;

        float d = sdRoundedBox(p, halfSize, r);

        float lensVis = clamp(max(uBorder, uPress), 0.0, 1.0);
        float shadowAlpha = (1.0 - smoothstep(-0.5, 2.2, d - 0.6)) * 0.14 * lensVis;

        float cov = clamp(0.5 - d / 1.35, 0.0, 1.0) * lensVis;
        if (cov <= 0.004 && shadowAlpha <= 0.002) {
            return half4(0.0);
        }

        float2 n = float2(
            sdRoundedBox(p + float2(1.0, 0.0), halfSize, r) - sdRoundedBox(p - float2(1.0, 0.0), halfSize, r),
            sdRoundedBox(p + float2(0.0, 1.0), halfSize, r) - sdRoundedBox(p - float2(0.0, 1.0), halfSize, r)
        );
        float nLen = length(n);
        n = (nLen > 0.0001) ? (n / nLen) : float2(0.0, -1.0);

        float t = clamp(-d / max(uBevel, 1.0), 0.0, 1.0);
        float edge = 1.0 - t;
        float slope = edge * edge;

        float facing = dot(n, -uLightDir);
        float lobeF = pow(max(facing, 0.0), 4.5);
        float lobeB = pow(max(-facing, 0.0), 4.5);

        float bandW = clamp(uBevel * 0.45, 2.5, 7.0);
        float glowIn = clamp((-d - 0.8) / 1.8, 0.0, 1.0);
        float glow = glowIn * pow(clamp(1.0 - (-d - 2.2) / bandW, 0.0, 1.0), 1.5);
        float hair = clamp(1.0 - abs(d + 0.9) / 1.6, 0.0, 1.0);

        float3 dispersionTint = float3(
            0.055 * max(n.x, 0.0) - 0.038 * max(-n.x, 0.0),
            0.018,
            0.068 * max(-n.x, 0.0) - 0.026 * max(n.x, 0.0)
        ) * slope * uDispersion;

        float verticalSheen = (0.5 - p.y / max(uSize.y, 1.0)) * mix(0.09, 0.06, uIsDark);
        float3 bodyRgb = clamp(uTint.rgb + float3(verticalSheen) + dispersionTint, float3(0.0), float3(1.0));
        float bodyAlpha = clamp(uTint.a + uPress * mix(0.22, 0.28, uIsDark), 0.0, 0.94);

        // Continuous subtle Fresnel edge + directional dual-lobe specular + outer TIR hairline
        float fresnel = pow(edge, 2.2) * 0.24;
        float specScale = mix(0.95, 0.72, uIsDark) * (1.0 + 0.35 * uPress) * uSpecStrength;
        float specHair = hair * (0.82 * (lobeF + lobeB) + 0.16 + fresnel) * specScale;
        float specGlow = glow * (0.28 * lobeF + 0.10 * lobeB) * specScale;
        float spec = clamp(specHair + specGlow, 0.0, 0.96);

        // Razor-thin dark outer TIR outline so crystal keys stay crisp on white backgrounds
        float outerRim = clamp(1.0 - abs(d + 0.15) / 1.05, 0.0, 1.0) * lensVis;
        float rimDarkA = outerRim * mix(0.14, 0.24, uIsDark);

        float3 glassRgb = clamp(mix(bodyRgb, float3(1.0), spec * 0.82) + float3(spec * 0.30), float3(0.0), float3(1.0));
        float glassA = clamp(max(bodyAlpha, spec * 0.94), 0.0, 1.0) * cov;

        float outA = clamp(glassA + max(shadowAlpha, rimDarkA) * (1.0 - glassA), 0.0, 1.0);
        float3 premulRgb = glassRgb * glassA;
        return half4(half3(premulRgb), half(outA));
    }
"""

private const val LENS_REFRACT_AGSL = """
    uniform shader content;
    uniform float  uMargin;
    uniform float2 uViewSize;
    uniform float4 uRect;       // cx, cy, halfW, halfH inside local view space
    uniform float  uRadius;
    uniform float  uBevel;
    uniform float  uRefractPx;
    uniform float  uDispersion;
    uniform float2 uLightDir;
    uniform float  uSpecStrength;
    uniform float4 uTint;
    uniform float  uIsDark;
    uniform float2 uSampleLo;
    uniform float2 uSampleHi;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + r;
        return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
    }

    half4 main(float2 coord) {
        float2 p = coord - float2(uMargin, uMargin);
        if (p.x < 0.0 || p.y < 0.0 || p.x > uViewSize.x || p.y > uViewSize.y) {
            return half4(0.0);
        }

        float2 rel = p - uRect.xy;
        float r = min(uRadius, min(uRect.z, uRect.w));
        float d = sdRoundedBox(rel, uRect.zw, r);

        float shadowAlpha = (1.0 - smoothstep(-0.5, 5.0, d - 1.2)) * 0.22;
        float cov = clamp(0.5 - d / 1.5, 0.0, 1.0);
        if (cov <= 0.004 && shadowAlpha <= 0.002) {
            return half4(0.0);
        }

        float2 n = float2(
            sdRoundedBox(rel + float2(1.0, 0.0), uRect.zw, r) - sdRoundedBox(rel - float2(1.0, 0.0), uRect.zw, r),
            sdRoundedBox(rel + float2(0.0, 1.0), uRect.zw, r) - sdRoundedBox(rel - float2(0.0, 1.0), uRect.zw, r)
        );
        float nLen = length(n);
        n = (nLen > 0.0001) ? (n / nLen) : float2(0.0, -1.0);

        float t = clamp(-d / max(uBevel, 1.0), 0.0, 1.0);
        float edge = 1.0 - t;
        float gB = pow(5.0, -1.8);
        float slope = (pow(1.0 + 4.0 * t, -1.8) - gB) / (1.0 - gB);

        float2 offset = n * (-slope * uRefractPx);
        float disp = 0.08 * uDispersion;
        float2 cR = clamp(coord + offset * (1.0 - disp * slope), uSampleLo, uSampleHi);
        float2 cG = clamp(coord + offset, uSampleLo, uSampleHi);
        float2 cB = clamp(coord + offset * (1.0 + disp * slope), uSampleLo, uSampleHi);

        float3 bgCol = float3(
            content.eval(cR).r,
            content.eval(cG).g,
            content.eval(cB).b
        );

        // Saturate refracted backdrop slightly for lively liquid optics
        float lum = dot(bgCol, float3(0.2126, 0.7152, 0.0722));
        bgCol = clamp(mix(float3(lum), bgCol, 1.18), float3(0.0), float3(1.0));

        // Blend translucent glass tint over refracted backdrop
        float3 glassCol = mix(bgCol, uTint.rgb, uTint.a);

        // Dual-lobe directional specular highlight
        float facing = dot(n, -uLightDir);
        float lobeF = pow(max(facing, 0.0), 4.5);
        float lobeB = pow(max(-facing, 0.0), 4.5);

        float bandW = clamp(uBevel * 0.45, 2.5, 7.0);
        float glowIn = clamp((-d - 1.0) / 2.0, 0.0, 1.0);
        float glow = glowIn * pow(clamp(1.0 - (-d - 3.0) / bandW, 0.0, 1.0), 1.5);
        float hair = clamp(1.0 - abs(d + 1.0) / 1.8, 0.0, 1.0);

        float specScale = mix(0.85, 0.65, uIsDark) * uSpecStrength;
        float spec = clamp((hair * 0.72 * (lobeF + lobeB) + glow * 0.18 * lobeF) * specScale, 0.0, 0.95);
        glassCol = clamp(glassCol + float3(spec), float3(0.0), float3(1.0));

        float3 outRgb = glassCol * cov;
        float outA = max(cov, shadowAlpha * (1.0 - cov));
        return half4(half3(outRgb), half(outA));
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class LiquidGlassKeyRenderer(resources: Resources) {
    private val keyCornerRadiusPx = 14.dpToPx(resources).toFloat()
    private val bevelPx = 11.dpToPx(resources).toFloat()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val keyShaders = WeakHashMap<Key, RuntimeShader>()

    fun drawKey(
        canvas: Canvas,
        key: Key,
        width: Int,
        height: Int,
        colors: Colors,
        springScale: Float,
        showIdleBorder: Boolean,
    ) {
        if (width <= 0 || height <= 0) return

        val isAction = key.hasActionKeyBackground()
        val isSpacebar = key.backgroundType == Key.BACKGROUND_TYPE_SPACEBAR
        val isFunctional = key.hasFunctionalBackground()
        val isEmptyBg = key.backgroundType == Key.BACKGROUND_TYPE_EMPTY

        val borderVisible = when {
            isEmptyBg -> 0f
            isAction || isSpacebar -> 1f
            !colors.hasKeyBorders -> 0f
            showIdleBorder -> 1f
            else -> 0f
        }

        val pressFromSpring = ((springScale - 1f) / 0.07f).coerceIn(0f, 1.2f)
        val press = if (key.isPressed) maxOf(pressFromSpring, 1f) else pressFromSpring

        val rawTint = when {
            isAction -> ColorUtils.setAlphaComponent(colors.get(ColorType.ACTION_KEY_BACKGROUND), 196)
            isSpacebar -> colors.get(ColorType.SPACE_BAR_BACKGROUND)
            isFunctional -> colors.get(ColorType.FUNCTIONAL_KEY_BACKGROUND)
            else -> colors.get(ColorType.KEY_BACKGROUND)
        }

        val cornerRadius = if (isAction || isSpacebar) {
            minOf(width, height) * 0.5f
        } else {
            keyCornerRadiusPx
        }
        val isDark = isDarkColor(colors.get(ColorType.MAIN_BACKGROUND))
        val lx = if (LiquidGlassConfig.tiltLightEnabled) LiquidGlassLightSensor.lightDirX else LiquidGlassLightSensor.DEFAULT_X
        val ly = if (LiquidGlassConfig.tiltLightEnabled) LiquidGlassLightSensor.lightDirY else LiquidGlassLightSensor.DEFAULT_Y

        val shader = keyShaders.getOrPut(key) { RuntimeShader(LENS_KEY_AGSL) }
        shader.setFloatUniform("uSize", width.toFloat(), height.toFloat())
        shader.setFloatUniform("uRadius", cornerRadius)
        shader.setFloatUniform("uBevel", bevelPx)
        shader.setFloatUniform("uLightDir", lx, ly)
        shader.setFloatUniform(
            "uTint",
            Color.red(rawTint) / 255f,
            Color.green(rawTint) / 255f,
            Color.blue(rawTint) / 255f,
            Color.alpha(rawTint) / 255f,
        )
        shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
        shader.setFloatUniform("uPress", press)
        shader.setFloatUniform("uBorder", borderVisible)
        shader.setFloatUniform("uSpecStrength", LiquidGlassConfig.specular)
        shader.setFloatUniform("uDispersion", LiquidGlassConfig.dispersion)

        paint.shader = shader
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }

    fun clear() {
        keyShaders.clear()
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class LiquidGlassPillDrawable(
    private val tintColor: Int,
    private val isDark: Boolean,
    private val cornerRadiusPx: Float,
    private val minIntrinsicWidth: Int = -1,
    private val minIntrinsicHeight: Int = -1,
    private val insetLeft: Int = 0,
    private val insetTop: Int = 0,
    private val insetRight: Int = 0,
    private val insetBottom: Int = 0,
    private val padLeft: Int = 0,
    private val padTop: Int = 0,
    private val padRight: Int = 0,
    private val padBottom: Int = 0,
) : Drawable() {
    private val shader = RuntimeShader(LENS_KEY_AGSL)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var pressed = false

    override fun getIntrinsicWidth(): Int = minIntrinsicWidth

    override fun getIntrinsicHeight(): Int = minIntrinsicHeight

    override fun isStateful(): Boolean = true

    override fun onStateChange(state: IntArray): Boolean {
        val nextPressed = state.any { it == android.R.attr.state_pressed }
        if (nextPressed != pressed) {
            pressed = nextPressed
            invalidateSelf()
            return true
        }
        return false
    }

    override fun getPadding(padding: Rect): Boolean {
        if (padLeft == 0 && padTop == 0 && padRight == 0 && padBottom == 0) {
            return super.getPadding(padding)
        }
        padding.set(padLeft, padTop, padRight, padBottom)
        return true
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val l = (b.left + insetLeft).toFloat()
        val t = (b.top + insetTop).toFloat()
        val w = (b.width() - insetLeft - insetRight).coerceAtLeast(0).toFloat()
        val h = (b.height() - insetTop - insetBottom).coerceAtLeast(0).toFloat()
        if (w <= 0f || h <= 0f) return

        val lx = if (LiquidGlassConfig.tiltLightEnabled) LiquidGlassLightSensor.lightDirX else LiquidGlassLightSensor.DEFAULT_X
        val ly = if (LiquidGlassConfig.tiltLightEnabled) LiquidGlassLightSensor.lightDirY else LiquidGlassLightSensor.DEFAULT_Y

        shader.setFloatUniform("uSize", w, h)
        shader.setFloatUniform("uRadius", cornerRadiusPx)
        shader.setFloatUniform("uBevel", minOf(h * 0.35f, cornerRadiusPx))
        shader.setFloatUniform("uLightDir", lx, ly)
        shader.setFloatUniform(
            "uTint",
            Color.red(tintColor) / 255f,
            Color.green(tintColor) / 255f,
            Color.blue(tintColor) / 255f,
            Color.alpha(tintColor) / 255f,
        )
        shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
        shader.setFloatUniform("uPress", if (pressed) 1f else 0f)
        shader.setFloatUniform("uBorder", 1f)
        shader.setFloatUniform("uSpecStrength", LiquidGlassConfig.specular)
        shader.setFloatUniform("uDispersion", LiquidGlassConfig.dispersion)

        paint.shader = shader
        canvas.save()
        canvas.translate(l, t)
        canvas.drawRect(0f, 0f, w, h, paint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        // Tint is passed natively via uTint so specular highlights stay pure white.
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
class LiquidGlassRefractiveDrawable(
    private val sourceNode: RenderNode,
    private val offsetX: Float,
    private val offsetY: Float,
    private val sheetBackdropColor: Int,
    private val tintColor: Int,
    private val isDark: Boolean,
    private val cornerRadiusPx: Float,
    private val bevelPx: Float,
    private val refractPx: Float,
    private val blurPx: Float,
    private val minIntrinsicWidth: Int,
    private val minIntrinsicHeight: Int,
    private val padLeft: Int = 0,
    private val padTop: Int = 0,
    private val padRight: Int = 0,
    private val padBottom: Int = 0,
) : Drawable() {
    private val backdropNode = RenderNode("LGRefractBackdrop")
    private val lensNode = RenderNode("LGRefractLens")
    private val layerNode = RenderNode("LGRefractLayer").apply {
        setUseCompositingLayer(true, null)
    }
    private val shader = RuntimeShader(LENS_REFRACT_AGSL)
    private val fallback = LiquidGlassPillDrawable(
        tintColor = ColorUtils.setAlphaComponent(tintColor, maxOf(Color.alpha(tintColor), 228)),
        isDark = isDark,
        cornerRadiusPx = cornerRadiusPx,
        minIntrinsicWidth = minIntrinsicWidth,
        minIntrinsicHeight = minIntrinsicHeight,
        padLeft = padLeft,
        padTop = padTop,
        padRight = padRight,
        padBottom = padBottom,
    )

    override fun getIntrinsicWidth(): Int = minIntrinsicWidth

    override fun getIntrinsicHeight(): Int = minIntrinsicHeight

    override fun getPadding(padding: Rect): Boolean {
        if (padLeft == 0 && padTop == 0 && padRight == 0 && padBottom == 0) {
            return super.getPadding(padding)
        }
        padding.set(padLeft, padTop, padRight, padBottom)
        return true
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width()
        val h = b.height()
        if (w <= 0 || h <= 0) return

        if (!canvas.isHardwareAccelerated || !sourceNode.hasDisplayList()) {
            fallback.bounds = b
            fallback.draw(canvas)
            return
        }

        val visibleLeft = padLeft.toFloat()
        val visibleTop = padTop.toFloat()
        val visibleRight = (w - padRight).coerceAtLeast(padLeft + 2).toFloat()
        val visibleBottom = (h - padBottom).coerceAtLeast(padTop + 2).toFloat()
        val rectW = visibleRight - visibleLeft
        val rectH = visibleBottom - visibleTop

        val margin = (refractPx + blurPx * 2f).toInt().coerceIn(8, 64)
        val recW = w + margin * 2
        val recH = h + margin * 2

        backdropNode.setPosition(0, 0, recW, recH)
        val recCanvas = backdropNode.beginRecording(recW, recH)
        // Base opaque-safe floor derived from sheet tint so edges never sample black void
        val opaqueFloor = ColorUtils.setAlphaComponent(sheetBackdropColor, 128)
        recCanvas.drawColor(opaqueFloor)
        recCanvas.save()
        recCanvas.translate(margin - offsetX, margin - offsetY)
        recCanvas.drawRenderNode(sourceNode)
        recCanvas.restore()
        backdropNode.endRecording()

        val lx = if (LiquidGlassConfig.tiltLightEnabled) LiquidGlassLightSensor.lightDirX else LiquidGlassLightSensor.DEFAULT_X
        val ly = if (LiquidGlassConfig.tiltLightEnabled) LiquidGlassLightSensor.lightDirY else LiquidGlassLightSensor.DEFAULT_Y

        shader.setFloatUniform("uMargin", margin.toFloat())
        shader.setFloatUniform("uViewSize", w.toFloat(), h.toFloat())
        shader.setFloatUniform(
            "uRect",
            visibleLeft + rectW * 0.5f,
            visibleTop + rectH * 0.5f,
            rectW * 0.5f,
            rectH * 0.5f,
        )
        shader.setFloatUniform("uRadius", cornerRadiusPx)
        shader.setFloatUniform("uBevel", bevelPx)
        shader.setFloatUniform("uRefractPx", refractPx)
        shader.setFloatUniform("uDispersion", LiquidGlassConfig.dispersion)
        shader.setFloatUniform("uLightDir", lx, ly)
        shader.setFloatUniform("uSpecStrength", LiquidGlassConfig.specular)
        shader.setFloatUniform(
            "uTint",
            Color.red(tintColor) / 255f,
            Color.green(tintColor) / 255f,
            Color.blue(tintColor) / 255f,
            Color.alpha(tintColor) / 255f,
        )
        shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
        shader.setFloatUniform("uSampleLo", 1f, 1f)
        shader.setFloatUniform("uSampleHi", (recW - 2).toFloat(), (recH - 2).toFloat())

        val blurEffect = RenderEffect.createBlurEffect(blurPx.coerceAtLeast(1f), blurPx.coerceAtLeast(1f), Shader.TileMode.CLAMP)
        val shaderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
        lensNode.setRenderEffect(RenderEffect.createChainEffect(shaderEffect, blurEffect))
        lensNode.setPosition(0, 0, recW, recH)
        val lensCanvas = lensNode.beginRecording(recW, recH)
        lensCanvas.drawRenderNode(backdropNode)
        lensNode.endRecording()

        layerNode.setPosition(0, 0, recW, recH)
        val layerCanvas = layerNode.beginRecording(recW, recH)
        layerCanvas.drawRenderNode(lensNode)
        layerNode.endRecording()

        canvas.save()
        canvas.translate((b.left - margin).toFloat(), (b.top - margin).toFloat())
        canvas.drawRenderNode(layerNode)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {}

    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
