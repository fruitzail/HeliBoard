// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.settings

import android.content.Context
import androidx.core.content.edit
import helium314.keyboard.latin.utils.prefs

/**
 * Runtime-tunable optical & motion parameters for Liquid Glass v2.
 * Cached in volatile fields so 120fps rendering reads primitives with zero SharedPreferences overhead.
 */
object LiquidGlassConfig {
    const val PREF_BLUR_RADIUS = "liquid_glass_blur_radius"
    const val PREF_BACKDROP_OPACITY = "liquid_glass_backdrop_opacity"
    const val PREF_SPECULAR = "liquid_glass_specular"
    const val PREF_DISPERSION = "liquid_glass_dispersion"
    const val PREF_SPRINGS = "liquid_glass_springs"
    const val PREF_TILT_LIGHT = "liquid_glass_tilt_light"
    const val PREF_WALLPAPER_MESH = "liquid_glass_wallpaper_mesh"
    const val PREF_CONTRAST_HALO = "liquid_glass_contrast_halo"

    const val DEFAULT_BLUR_RADIUS = 80
    const val DEFAULT_BACKDROP_OPACITY = 0.22f
    const val DEFAULT_SPECULAR = 1.15f
    const val DEFAULT_DISPERSION = 1.25f
    const val DEFAULT_SPRINGS = true
    const val DEFAULT_TILT_LIGHT = true
    const val DEFAULT_WALLPAPER_MESH = true
    const val DEFAULT_CONTRAST_HALO = true

    @Volatile var blurRadius: Int = DEFAULT_BLUR_RADIUS
        private set
    @Volatile var backdropOpacity: Float = DEFAULT_BACKDROP_OPACITY
        private set
    @Volatile var specular: Float = DEFAULT_SPECULAR
        private set
    @Volatile var dispersion: Float = DEFAULT_DISPERSION
        private set
    @Volatile var springsEnabled: Boolean = DEFAULT_SPRINGS
        private set
    @Volatile var tiltLightEnabled: Boolean = DEFAULT_TILT_LIGHT
        private set
    @Volatile var wallpaperMeshEnabled: Boolean = DEFAULT_WALLPAPER_MESH
        private set
    @Volatile var contrastHaloEnabled: Boolean = DEFAULT_CONTRAST_HALO
        private set

    @JvmStatic
    fun reload(context: Context) {
        val prefs = context.prefs()
        blurRadius = prefs.getInt(PREF_BLUR_RADIUS, DEFAULT_BLUR_RADIUS).coerceIn(0, 120)
        backdropOpacity = prefs.getFloat(PREF_BACKDROP_OPACITY, DEFAULT_BACKDROP_OPACITY).coerceIn(0.12f, 0.90f)
        specular = prefs.getFloat(PREF_SPECULAR, DEFAULT_SPECULAR).coerceIn(0f, 1.6f)
        dispersion = prefs.getFloat(PREF_DISPERSION, DEFAULT_DISPERSION).coerceIn(0f, 2.0f)
        springsEnabled = prefs.getBoolean(PREF_SPRINGS, DEFAULT_SPRINGS)
        tiltLightEnabled = prefs.getBoolean(PREF_TILT_LIGHT, DEFAULT_TILT_LIGHT)
        wallpaperMeshEnabled = prefs.getBoolean(PREF_WALLPAPER_MESH, DEFAULT_WALLPAPER_MESH)
        contrastHaloEnabled = prefs.getBoolean(PREF_CONTRAST_HALO, DEFAULT_CONTRAST_HALO)
    }

    fun applyPreset(
        context: Context,
        blur: Int,
        opacity: Float,
        spec: Float,
        disp: Float,
    ) {
        context.prefs().edit {
            putInt(PREF_BLUR_RADIUS, blur.coerceIn(0, 120))
            putFloat(PREF_BACKDROP_OPACITY, opacity.coerceIn(0.12f, 0.90f))
            putFloat(PREF_SPECULAR, spec.coerceIn(0f, 1.6f))
            putFloat(PREF_DISPERSION, disp.coerceIn(0f, 2.0f))
        }
        reload(context)
    }

    fun resetDefaults(context: Context) {
        context.prefs().edit {
            remove(PREF_BLUR_RADIUS)
            remove(PREF_BACKDROP_OPACITY)
            remove(PREF_SPECULAR)
            remove(PREF_DISPERSION)
            remove(PREF_SPRINGS)
            remove(PREF_TILT_LIGHT)
            remove(PREF_WALLPAPER_MESH)
            remove(PREF_CONTRAST_HALO)
        }
        reload(context)
    }
}
