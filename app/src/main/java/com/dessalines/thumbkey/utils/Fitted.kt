package com.dessalines.thumbkey.utils

// written by tools/fit.py from his flick log (2026-12-12, 4588 labelled flicks): for each eight-way key of
// layout 15, by its letter, where an arc starts when the line before it is his and not Slices' 60/30.
// a direction missing here keeps 60/30. don't edit by hand: pull and fit again
object Fitted {
    val starts: Map<String, Map<SwipeDirection, Double>> =
        mapOf(
            "o" to mapOf(SwipeDirection.BOTTOM to 335.2, SwipeDirection.BOTTOM_RIGHT to 30.0, SwipeDirection.RIGHT to 64.2, SwipeDirection.TOP_RIGHT to 119.5, SwipeDirection.TOP to 155.8, SwipeDirection.BOTTOM_LEFT to 300.0),
            "e" to mapOf(SwipeDirection.BOTTOM to 330.0),
            "n" to mapOf(SwipeDirection.BOTTOM to 331.5),
            "i" to mapOf(SwipeDirection.BOTTOM_LEFT to 297.0),
        )
}
