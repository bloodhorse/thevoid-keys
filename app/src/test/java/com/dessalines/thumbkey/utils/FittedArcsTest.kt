package com.dessalines.thumbkey.utils

import com.dessalines.thumbkey.utils.SwipeDirection.BOTTOM
import com.dessalines.thumbkey.utils.SwipeDirection.BOTTOM_LEFT
import com.dessalines.thumbkey.utils.SwipeDirection.BOTTOM_RIGHT
import com.dessalines.thumbkey.utils.SwipeDirection.LEFT
import com.dessalines.thumbkey.utils.SwipeDirection.RIGHT
import com.dessalines.thumbkey.utils.SwipeDirection.TOP
import com.dessalines.thumbkey.utils.SwipeDirection.TOP_LEFT
import com.dessalines.thumbkey.utils.SwipeDirection.TOP_RIGHT
import org.junit.Assert.assertEquals
import org.junit.Test

// his lines (Fitted) and the fold, on layout 15's `o` and `i`, copied by hand like WordPickTest's keys.
// angles are Slices': 0 down, 90 right, 270 left
class FittedArcsTest {
    private val o = setOf(TOP_LEFT, TOP, TOP_RIGHT, RIGHT, BOTTOM_RIGHT, BOTTOM, BOTTOM_LEFT, LEFT)
    private val i = setOf(BOTTOM_LEFT, LEFT)

    private fun read(
        held: Set<SwipeDirection>,
        letter: String,
        fold: Boolean,
        angle: Double,
    ) = Slices.read(Slices.arcs(SwipeNWay.EIGHT_WAY, Fitted.starts[letter], fold) { it in held }, angle)

    @Test
    fun `g on o reaches toward d as far as his g's land`() {
        // his g flicks sit around 37° left of straight down, his d's within 10°: 60/30 cut them at 30°
        val gd = Fitted.starts.getValue("o").getValue(BOTTOM)
        assertEquals(BOTTOM_LEFT, read(o, "o", true, 328.0))
        assertEquals(BOTTOM_LEFT, read(o, "o", true, gd - 0.5))
        assertEquals(BOTTOM, read(o, "o", true, gd + 0.5))
        assertEquals(BOTTOM, read(o, "o", true, 352.0))
    }

    @Test
    fun `x on i takes half the empty down on a real flick`() {
        // 25° left of straight down: the empty down's, so `i`, before the fold
        assertEquals(BOTTOM, read(i, "i", false, 335.0))
        assertEquals(BOTTOM_LEFT, read(i, "i", true, 335.0))
        assertEquals(BOTTOM_LEFT, read(i, "i", true, 359.0))
        // past straight down it's still the empty down's other half: `i`
        assertEquals(BOTTOM, read(i, "i", true, 10.0))
        assertEquals(LEFT, read(i, "i", true, 280.0))
        // the empty up and right stay `i`'s
        assertEquals(TOP, read(i, "i", true, 180.0))
        assertEquals(RIGHT, read(i, "i", true, 90.0))
    }

    @Test
    fun `a key with no fitted lines keeps 60-30 unfolded`() {
        val a = setOf(BOTTOM_RIGHT, RIGHT)
        assertEquals(BOTTOM, read(a, "zz", false, 25.0))
        assertEquals(BOTTOM_RIGHT, read(a, "zz", false, 35.0))
        assertEquals(BOTTOM_RIGHT, read(a, "zz", true, 5.0))
        // the old call, no fit and no fold, is the old cut
        assertEquals(TOP_RIGHT, Slices.read(Slices.arcs(SwipeNWay.EIGHT_WAY) { it == TOP_RIGHT || it == TOP }, 140.0))
    }
}
