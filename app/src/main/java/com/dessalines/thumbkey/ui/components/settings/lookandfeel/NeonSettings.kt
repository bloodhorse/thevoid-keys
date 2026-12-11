package com.dessalines.thumbkey.ui.components.settings.lookandfeel

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.AnnotatedString
import com.dessalines.thumbkey.db.AppSettingsViewModel
import com.dessalines.thumbkey.utils.Neon
import me.zhanghai.compose.preference.ListPreference
import me.zhanghai.compose.preference.ListPreferenceType
import me.zhanghai.compose.preference.SliderPreference
import me.zhanghai.compose.preference.SwitchPreference

// the neon board's knobs (utils/Neon.kt). every slider writes the db on every step, so the keyboard below
// changes under the thumb while it drags; the mac's NeonReceiver writes the same string.
private data class Knob(
    val key: String,
    val title: String,
    val range: ClosedFloatingPointRange<Float>,
    val steps: Int,
    val get: (Neon) -> Float,
)

private val KNOBS =
    listOf(
        Knob("reach", "Sides reach %", 10f..100f, 17) { it.reach },
        Knob("solid", "Solid bottom %", 0f..50f, 24) { it.solid },
        Knob("radius", "Corners dp", 0f..12f, 23) { it.radius },
        Knob("line", "Line dp", 0.5f..4f, 13) { it.line },
        Knob("hot", "Hot core %", 0f..100f, 19) { it.hot },
        Knob("glow", "Glow", 0f..1f, 19) { it.glow },
        Knob("spread", "Glow width", 0f..6f, 29) { it.spread },
        Knob("blur", "Glow blur dp", 0f..16f, 31) { it.blur },
        Knob("fill", "Fill %", 0f..30f, 29) { it.fill },
        Knob("flick", "Flicks %", 0f..100f, 19) { it.flick },
        Knob("sym", "Symbols %", 0f..100f, 19) { it.sym },
        Knob("after", "Afterglow ms", 0f..600f, 23) { it.after },
        Knob("flare", "Strike glow", 0f..1f, 19) { it.flare },
        Knob("bloom", "Strike glow width", 0f..10f, 19) { it.bloom },
        Knob("wash", "Strike fill %", 0f..40f, 39) { it.wash },
    )

private val PALETTE_NAMES =
    linkedMapOf(
        "mimix" to "Mi Mix: cyan, violet",
        "house" to "House: cyan, magenta",
        "whiteink" to "White ink, Mi Mix frames",
        "houseviolet" to "House cyan, white ink, violet",
    )

@Composable
fun NeonSettings(
    neonText: String?,
    appSettingsViewModel: AppSettingsViewModel,
) {
    val neon = Neon.decode(neonText)
    fun write(words: String) = appSettingsViewModel.updateNeon(Neon.decode(neonText).with(words).encode())

    SwitchPreference(
        value = neon.on,
        onValueChange = { write("on=${if (it) 1 else 0}") },
        title = { Text("Neon board") },
        summary = { Text("Half-frames of neon tube, after the old Mi Mix keyboard") },
        icon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
    )
    if (!neon.on) return

    var palette by remember { mutableStateOf("mimix") }
    ListPreference(
        type = ListPreferenceType.DROPDOWN_MENU,
        value = palette,
        onValueChange = {
            palette = it
            write(it)
        },
        values = PALETTE_NAMES.keys.toList(),
        valueToText = { AnnotatedString(PALETTE_NAMES[it] ?: it) },
        title = { Text("Neon colours") },
        summary = { Text("frame #%06x, ink #%06x, controllers #%06x".format(neon.frame and 0xFFFFFF, neon.ink and 0xFFFFFF, neon.mod and 0xFFFFFF)) },
        icon = { Icon(Icons.Outlined.Palette, contentDescription = null) },
    )

    SwitchPreference(
        value = neon.pick,
        onValueChange = { write("pick=${if (it) 1 else 0}") },
        title = { Text("Light the flick letter") },
        summary = { Text("The letter the thumb is in glows while it drags") },
    )

    for (k in KNOBS) {
        val now = k.get(neon)
        var slider by remember(k.key) { mutableFloatStateOf(now) }
        SliderPreference(
            value = now,
            sliderValue = slider,
            onValueChange = { write("${k.key}=$it") },
            onSliderValueChange = {
                val changed = it != slider
                slider = it
                if (changed) write("${k.key}=$it")
            },
            valueRange = k.range,
            valueSteps = k.steps,
            title = { Text("${k.title}: ${fmt(slider)}") },
        )
    }
}

private fun fmt(f: Float) = if (f == Math.round(f).toFloat()) Math.round(f).toString() else "%.2f".format(f).trimEnd('0')
