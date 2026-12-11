package com.dessalines.thumbkey.utils

import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

// the neon board: bekh's old Mi Mix keyboard (thevoid's docs/keyboards/neon-board.png), sketched on the mock's
// neon.html and carried here. every key is a U of neon tube: the bottom edge and the sides, fading out up the key,
// no top edge, a halo hugging the line and the key's inside left dark. one string in the db (`neon`), so the
// settings sliders and the mac's broadcast (NeonReceiver) both just rewrite it.
data class Neon(
    val on: Boolean = true,
    val radius: Float = 3.5f, // dp, the corners
    val reach: Float = 85f, // % of the key's height the sides climb before they're gone
    val solid: Float = 18f, // % of the key's height from the bottom at full brightness
    val line: Float = 1.25f, // dp
    val hot: Float = 10f, // % of white mixed into the line, the tube's hot middle
    val glow: Float = 0.45f, // the halo's alpha
    val spread: Float = 1.4f, // the halo's width, in lines
    val blur: Float = 5f, // dp, the halo's softness
    val fill: Float = 0f, // % of the frame's colour inside the key
    val flick: Float = 95f, // % alpha of the flick letters
    val sym: Float = 65f, // % alpha of the symbols
    val after: Float = 200f, // ms the strike takes to die out after the finger lifts; 0 cuts it dead
    val flare: Float = 1f, // the halo's alpha at the strike
    val bloom: Float = 4f, // the halo's width at the strike, in lines (and its blur grows with it): bekh found the strike too small to say "pressed"
    val wash: Float = 14f, // % of the frame's colour lit inside the key at the strike, from the bottom up like the tube
    val pick: Boolean = true, // the flick letter the thumb is in lights up while it drags
    val frame: Long = 0xFF52B7E8,
    val ink: Long = 0xFF4DC0EB,
    val mod: Long = 0xFF8C88BA,
) {
    val frameColor get() = Color(frame)
    val inkColor get() = Color(ink)
    val modColor get() = Color(mod)

    fun encode(): String =
        listOf(
            "on" to (if (on) "1" else "0"),
            "radius" to num(radius),
            "reach" to num(reach),
            "solid" to num(solid),
            "line" to num(line),
            "hot" to num(hot),
            "glow" to num(glow),
            "spread" to num(spread),
            "blur" to num(blur),
            "fill" to num(fill),
            "flick" to num(flick),
            "sym" to num(sym),
            "after" to num(after),
            "flare" to num(flare),
            "bloom" to num(bloom),
            "wash" to num(wash),
            "pick" to (if (pick) "1" else "0"),
            "frame" to hex(frame),
            "ink" to hex(ink),
            "mod" to hex(mod),
        ).joinToString(" ") { "${it.first}=${it.second}" }

    // "reach=70 glow=.6 frame=3ef2ff", or a palette's name; unknown keys and bad values are skipped
    fun with(words: String): Neon {
        var n = this
        for (w in words.trim().split(Regex("[\\s;,]+"))) {
            if (w.isEmpty()) continue
            PALETTES[w]?.let { n = it(n) } ?: run {
                val (k, v) = w.split("=", limit = 2).let { if (it.size == 2) it[0] to it[1] else return@run }
                n = n.set(k.trim(), v.trim()) ?: n
            }
        }
        return n
    }

    private fun set(
        k: String,
        v: String,
    ): Neon? {
        val f = v.removeSuffix("%").removeSuffix("dp").toFloatOrNull()
        return when (k) {
            "on" -> copy(on = v == "1" || v == "true" || v == "on")
            "radius" -> f?.let { copy(radius = it) }
            "reach" -> f?.let { copy(reach = it) }
            "solid" -> f?.let { copy(solid = it) }
            "line" -> f?.let { copy(line = it) }
            "hot" -> f?.let { copy(hot = it) }
            "glow" -> f?.let { copy(glow = it) }
            "spread" -> f?.let { copy(spread = it) }
            "blur" -> f?.let { copy(blur = it) }
            "fill" -> f?.let { copy(fill = it) }
            "flick" -> f?.let { copy(flick = it) }
            "sym" -> f?.let { copy(sym = it) }
            "after" -> f?.let { copy(after = it) }
            "flare" -> f?.let { copy(flare = it) }
            "bloom" -> f?.let { copy(bloom = it) }
            "wash" -> f?.let { copy(wash = it) }
            "pick" -> copy(pick = v == "1" || v == "true" || v == "on")
            "frame" -> parseHex(v)?.let { copy(frame = it) }
            "ink" -> parseHex(v)?.let { copy(ink = it) }
            "mod" -> parseHex(v)?.let { copy(mod = it) }
            else -> null
        }
    }

    companion object {
        val DEFAULT = Neon()

        // the sheet's palettes
        val PALETTES: Map<String, (Neon) -> Neon> =
            linkedMapOf(
                "mimix" to { n -> n.copy(frame = 0xFF52B7E8, ink = 0xFF4DC0EB, mod = 0xFF8C88BA) },
                "house" to { n -> n.copy(frame = 0xFF3EF2FF, ink = 0xFF3EF2FF, mod = 0xFFFF3EC8) },
                "whiteink" to { n -> n.copy(frame = 0xFF52B7E8, ink = 0xFFE8E8EA, mod = 0xFF8C88BA) },
                "houseviolet" to { n -> n.copy(frame = 0xFF3EF2FF, ink = 0xFFE8E8EA, mod = 0xFF8C88BA) },
            )

        fun decode(s: String?): Neon = if (s.isNullOrBlank()) DEFAULT else DEFAULT.with(s)

        private fun num(f: Float) = if (f == f.toInt().toFloat()) f.toInt().toString() else "%.2f".format(f).trimEnd('0')

        private fun hex(c: Long) = "%06x".format(c and 0xFFFFFF)

        private fun parseHex(v: String): Long? =
            v.removePrefix("#").let { if (it.length == 6) it.toLongOrNull(16)?.let { c -> 0xFF000000 or c } else null }
    }
}

// what the keyboard draws by; Neon(on = false) leaves every key upstream's
val LocalNeon = compositionLocalOf { Neon(on = false) }

// whether the key being drawn is a controller (globe, 123, backspace, enter, space): those take `mod`
val LocalNeonMod = compositionLocalOf { false }

// the U, drawn behind a key's padded box and not clipped by it, so the halo can spill past the edge.
// `strike` is the touch, 1 while the finger is down and dying to 0 after it lifts: the sides climb all the
// way, the halo comes up to `flare` and widens to `bloom`, the key's inside washes up to `wash`, and the line runs near
// white, like a tube struck.
fun DrawScope.drawNeonFrame(
    n: Neon,
    color: Color,
    strike: Float,
) {
    val s = strike.coerceIn(0f, 1f)
    val w = size.width
    val h = size.height
    val lineW = n.line * density
    val r = (n.radius * density).coerceAtMost(minOf(w, h) / 2)
    val reach = (n.reach + (100f - n.reach) * s).coerceIn(1f, 100f) / 100f
    val solid = (n.solid / 100f).coerceIn(0f, reach)
    val glow = n.glow + (maxOf(n.flare, n.glow) - n.glow) * s

    // the tube's centre line, half a line in from the box
    val inset = lineW / 2
    val l = inset
    val rt = w - inset
    val b = h - inset
    val path =
        android.graphics.Path().apply {
            moveTo(l, 0f)
            lineTo(l, b - r)
            if (r > 0f) arcTo(l, b - 2 * r, l + 2 * r, b, 180f, -90f, false)
            lineTo(rt - r, b)
            if (r > 0f) arcTo(rt - 2 * r, b - 2 * r, rt, b, 90f, -90f, false)
            lineTo(rt, 0f)
        }

    // alpha by height: full from the bottom up to `solid`, nothing past `reach`
    fun fade(
        c: Int,
        extra: Float,
    ): Shader {
        val clear = c and 0x00FFFFFF
        val top = (1f - (reach + extra)).coerceIn(0f, 1f)
        val full = (1f - (solid + extra)).coerceIn(top, 1f)
        return LinearGradient(0f, 0f, 0f, h, intArrayOf(clear, clear, c, c), floatArrayOf(0f, top, full, 1f), Shader.TileMode.CLAMP)
    }

    val spread = n.spread + (maxOf(n.bloom, n.spread) - n.spread) * s
    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        if (n.wash > 0f && s > 0f) {
            val inside =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    shader = fade(color.copy(alpha = (n.wash / 100f * s).coerceIn(0f, 1f)).toArgb(), 0f)
                }
            nc.drawRoundRect(0f, 0f, w, h, r, r, inside)
        }
        if (glow > 0f && spread > 0f) {
            val sigma = n.blur * (1f + spread) / (1f + maxOf(n.spread, 0.01f)) * density / 2f
            val halo =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = lineW * (1f + spread)
                    shader = fade(color.copy(alpha = glow.coerceIn(0f, 1f)).toArgb(), 0.06f)
                    if (sigma > 0.5f) maskFilter = BlurMaskFilter((sigma - 0.5f) / 0.57735f, BlurMaskFilter.Blur.NORMAL)
                }
            nc.drawPath(path, halo)
        }
        val hotPct = n.hot + (maxOf(n.hot, 55f) - n.hot) * s
        val hot = lerp(color, Color.White, (hotPct / 100f).coerceIn(0f, 1f))
        val tube =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = lineW
                shader = fade(hot.toArgb(), 0f)
            }
        nc.drawPath(path, tube)
    }
}

private fun lerp(
    a: Color,
    b: Color,
    t: Float,
) = Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, a.alpha)

// a key's text colour under the neon: the ink (or the controllers' violet) at the flicks' and symbols' alphas
fun neonTextColor(
    n: Neon,
    mod: Boolean,
    variant: ColorVariant,
): Color {
    val base = if (mod) n.modColor else n.inkColor
    val a =
        when (variant) {
            ColorVariant.PRIMARY -> 1f
            ColorVariant.MUTED -> n.sym / 100f
            else -> n.flick / 100f
        }
    return base.copy(alpha = a.coerceIn(0f, 1f))
}
