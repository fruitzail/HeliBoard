// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.LiquidGlassConfig
import helium314.keyboard.latin.utils.BackButton
import helium314.keyboard.latin.utils.prefs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LiquidGlassLabScreen(
    onClickBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    LiquidGlassConfig.reload(ctx)

    var blurRadius by remember { mutableIntStateOf(LiquidGlassConfig.blurRadius) }
    var backdropOpacity by remember { mutableFloatStateOf(LiquidGlassConfig.backdropOpacity) }
    var specular by remember { mutableFloatStateOf(LiquidGlassConfig.specular) }
    var dispersion by remember { mutableFloatStateOf(LiquidGlassConfig.dispersion) }
    var springsEnabled by remember { mutableStateOf(LiquidGlassConfig.springsEnabled) }
    var tiltEnabled by remember { mutableStateOf(LiquidGlassConfig.tiltLightEnabled) }
    var meshEnabled by remember { mutableStateOf(LiquidGlassConfig.wallpaperMeshEnabled) }
    var contrastHalo by remember { mutableStateOf(LiquidGlassConfig.contrastHaloEnabled) }
    val darkPreview = isSystemInDarkTheme()

    fun syncAndReload() {
        LiquidGlassConfig.reload(ctx)
        KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.liquid_glass_lab)) },
                navigationIcon = { BackButton(onClickBack) },
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AndroidView(
                factory = { context -> LiquidGlassLabPreviewView(context) },
                update = { view ->
                    view.updateParams(
                        blurPx = blurRadius,
                        opacity = backdropOpacity,
                        specular = specular,
                        dispersion = dispersion,
                        springsEnabled = springsEnabled,
                        tiltEnabled = tiltEnabled,
                        meshEnabled = meshEnabled,
                        contrastHalo = contrastHalo,
                        darkMode = darkPreview,
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(20.dp)),
            )

            Text(
                text = stringResource(R.string.liquid_glass_presets),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = blurRadius in 70..90 && backdropOpacity <= 0.30f,
                    onClick = {
                        blurRadius = 80
                        backdropOpacity = 0.22f
                        specular = 1.15f
                        dispersion = 1.25f
                        LiquidGlassConfig.applyPreset(ctx, blurRadius, backdropOpacity, specular, dispersion)
                        syncAndReload()
                    },
                    label = { Text(stringResource(R.string.liquid_glass_preset_clear)) },
                )
                FilterChip(
                    selected = blurRadius in 45..69 && backdropOpacity in 0.38f..0.55f,
                    onClick = {
                        blurRadius = 56
                        backdropOpacity = 0.45f
                        specular = 1.00f
                        dispersion = 0.95f
                        LiquidGlassConfig.applyPreset(ctx, blurRadius, backdropOpacity, specular, dispersion)
                        syncAndReload()
                    },
                    label = { Text(stringResource(R.string.liquid_glass_preset_regular)) },
                )
                FilterChip(
                    selected = backdropOpacity >= 0.62f,
                    onClick = {
                        blurRadius = 36
                        backdropOpacity = 0.70f
                        specular = 0.85f
                        dispersion = 0.70f
                        LiquidGlassConfig.applyPreset(ctx, blurRadius, backdropOpacity, specular, dispersion)
                        syncAndReload()
                    },
                    label = { Text(stringResource(R.string.liquid_glass_preset_smoked)) },
                )
                OutlinedButton(
                    onClick = {
                        LiquidGlassConfig.resetDefaults(ctx)
                        blurRadius = LiquidGlassConfig.DEFAULT_BLUR_RADIUS
                        backdropOpacity = LiquidGlassConfig.DEFAULT_BACKDROP_OPACITY
                        specular = LiquidGlassConfig.DEFAULT_SPECULAR
                        dispersion = LiquidGlassConfig.DEFAULT_DISPERSION
                        springsEnabled = LiquidGlassConfig.DEFAULT_SPRINGS
                        tiltEnabled = LiquidGlassConfig.DEFAULT_TILT_LIGHT
                        meshEnabled = LiquidGlassConfig.DEFAULT_WALLPAPER_MESH
                        contrastHalo = LiquidGlassConfig.DEFAULT_CONTRAST_HALO
                        syncAndReload()
                    },
                ) {
                    Text(stringResource(R.string.button_default))
                }
            }

            HorizontalDivider()

            LabSliderRow(
                title = stringResource(R.string.liquid_glass_blur_radius),
                valueText = "${blurRadius} px",
                value = blurRadius.toFloat(),
                range = 0f..120f,
                onValueChange = {
                    blurRadius = it.roundToInt()
                    prefs.edit { putInt(LiquidGlassConfig.PREF_BLUR_RADIUS, blurRadius) }
                    syncAndReload()
                },
            )
            LabSliderRow(
                title = stringResource(R.string.liquid_glass_opacity),
                valueText = "${(backdropOpacity * 100).roundToInt()}%",
                value = backdropOpacity,
                range = 0.12f..0.90f,
                onValueChange = {
                    backdropOpacity = it
                    prefs.edit { putFloat(LiquidGlassConfig.PREF_BACKDROP_OPACITY, backdropOpacity) }
                    syncAndReload()
                },
            )
            LabSliderRow(
                title = stringResource(R.string.liquid_glass_specular),
                valueText = "${(specular * 100).roundToInt()}%",
                value = specular,
                range = 0f..1.6f,
                onValueChange = {
                    specular = it
                    prefs.edit { putFloat(LiquidGlassConfig.PREF_SPECULAR, specular) }
                    syncAndReload()
                },
            )
            LabSliderRow(
                title = stringResource(R.string.liquid_glass_dispersion),
                valueText = "${(dispersion * 100).roundToInt()}%",
                value = dispersion,
                range = 0f..2.0f,
                onValueChange = {
                    dispersion = it
                    prefs.edit { putFloat(LiquidGlassConfig.PREF_DISPERSION, dispersion) }
                    syncAndReload()
                },
            )

            HorizontalDivider()

            LabSwitchRow(
                title = stringResource(R.string.liquid_glass_springs),
                subtitle = stringResource(R.string.liquid_glass_springs_summary),
                checked = springsEnabled,
                onCheckedChange = {
                    springsEnabled = it
                    prefs.edit { putBoolean(LiquidGlassConfig.PREF_SPRINGS, it) }
                    syncAndReload()
                },
            )
            LabSwitchRow(
                title = stringResource(R.string.liquid_glass_tilt_light),
                subtitle = stringResource(R.string.liquid_glass_tilt_light_summary),
                checked = tiltEnabled,
                onCheckedChange = {
                    tiltEnabled = it
                    prefs.edit { putBoolean(LiquidGlassConfig.PREF_TILT_LIGHT, it) }
                    syncAndReload()
                },
            )
            LabSwitchRow(
                title = stringResource(R.string.liquid_glass_wallpaper_mesh),
                subtitle = stringResource(R.string.liquid_glass_wallpaper_mesh_summary),
                checked = meshEnabled,
                onCheckedChange = {
                    meshEnabled = it
                    prefs.edit { putBoolean(LiquidGlassConfig.PREF_WALLPAPER_MESH, it) }
                    syncAndReload()
                },
            )
            LabSwitchRow(
                title = stringResource(R.string.liquid_glass_contrast_halo),
                subtitle = stringResource(R.string.liquid_glass_contrast_halo_summary),
                checked = contrastHalo,
                onCheckedChange = {
                    contrastHalo = it
                    prefs.edit { putBoolean(LiquidGlassConfig.PREF_CONTRAST_HALO, it) }
                    syncAndReload()
                },
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun LabSliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
        )
    }
}

@Composable
private fun LabSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
