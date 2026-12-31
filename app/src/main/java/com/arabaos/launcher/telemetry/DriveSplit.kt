package com.arabaos.launcher.telemetry

/** Dimensions in dp. Allow for the outer padding and the gap between panel and map; the dock is below them. */
internal object DriveSplit {
    const val CHROME = 3 * 8
    fun enabled(simple: Boolean, width: Float, height: Float) =
        simple && width >= 800 && height >= 440 && width > height

    fun panel(width: Float, preference: Float, expanded: Boolean): Float {
        val available = width - CHROME
        return if (expanded) (available * .54f).coerceIn(360f, 720f).coerceAtMost(available - 330f)
        else (width * preference.coerceIn(.33f, .42f)).coerceIn(300f, 620f)
    }

    fun live(value: Int?, status: DataStatus, range: IntRange = 0..Int.MAX_VALUE) =
        value?.takeIf { status == DataStatus.LIVE && it in range }
}
