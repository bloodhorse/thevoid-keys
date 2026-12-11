package com.dessalines.thumbkey.utils

import org.junit.Test
import java.io.File

// not a test: the reader run over his flick log, for tools/fit.py. with app/build/fit/flicks.jsonl in
// place (fit.py puts it there) every logged touch goes through GestureReader at his phone's numbers
// (2.625 density, window 5, 32 px) and its angle, in Slices' degrees, and travel land in angles.tsv.
// without the file it does nothing, so the normal test run never notices it
class ArcDumpTest {
    @Test
    fun dump() {
        val dir = File("build/fit")
        val src = File(dir, "flicks.jsonl")
        if (!src.exists()) return
        val config = GestureReader.Config.of(2.625f, 5)
        val pt = Regex("""\[\s*(-?[\d.eE+-]+)\s*,\s*(-?[\d.eE+-]+)\s*,\s*(-?[\d.eE+-]+)\s*]""")
        File(dir, "angles.tsv").printWriter().use { out ->
            src.forEachLine { line ->
                val t = Regex(""""t":\s*(\d+)""").find(line)?.groupValues?.get(1) ?: return@forEachLine
                val pts = line.substringAfter("\"pts\":", "")
                val raw = pt.findAll(pts).map { GestureReader.Pt(it.groupValues[2].toDouble(), it.groupValues[3].toDouble()) }.toList()
                if (raw.size < 2) return@forEachLine
                val r = GestureReader.read(raw, config, 32.0)
                val a = Slices.angleOf(r.dx, r.dy)
                out.println("$t\t${"%.2f".format(a)}\t${"%.1f".format(r.maxDisplacement / 2.625)}\t${if (r.isCircular) 1 else 0}")
            }
        }
    }
}
