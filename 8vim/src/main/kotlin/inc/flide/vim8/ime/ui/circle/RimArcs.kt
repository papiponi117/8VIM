package inc.flide.vim8.ime.ui.circle

/** The four sectors of the circle, as the gesture code reads them. */
enum class RimSector { RIGHT, TOP, LEFT, BOTTOM }

/**
 * A coloured arc of the rim per sector, so each sector is easy to find at a glance.
 *
 * Angles are in degrees as Compose's drawArc takes them: clockwise from 3 o'clock, because
 * y points down. Each arc covers its sector between the diagonal boundaries, less [gap]
 * degrees in total, split between its two ends, so the boundaries stay visible.
 */
object RimArcs {
    data class Arc(val sector: RimSector, val startAngle: Float, val sweepAngle: Float)

    fun arcs(gap: Float): List<Arc> {
        val g = gap.coerceIn(0f, 80f)
        // RIGHT spans -45..45 (centred on 3 o'clock); the others follow counter-clockwise,
        // which on screen is -90 degrees each.
        return RimSector.entries.mapIndexed { i, sector ->
            Arc(sector, startAngle = -45f - 90f * i + g / 2f, sweepAngle = 90f - g)
        }
    }
}
