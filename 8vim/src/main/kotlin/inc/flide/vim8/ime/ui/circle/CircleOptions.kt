package inc.flide.vim8.ime.ui.circle

import androidx.compose.ui.geometry.Offset

/** Where the floating circle lives. */
enum class CirclePlacement {
    /** Docked under the input box like a normal keyboard; the app is resized to make room. */
    DOCKED,

    /** Anywhere on screen, over the app content; the app is not resized or panned. */
    FREE
}

/** Horizontal anchor of the docked circle. */
enum class CircleHandedness {
    CENTER,
    RIGHT,
    LEFT
}

/** Gesture that switches between [TouchMode.CIRCLE_ONLY] and [TouchMode.EXTENDED]. */
enum class ZoneToggleGesture(val taps: Int) {
    DOUBLE_TAP_CENTRE(2),
    TRIPLE_TAP_CENTRE(3)
}

/** Where the suggestion chips sit around the floating circle. */
enum class CircleChipSide {
    ABOVE,
    LEFT,
    RIGHT
}

/** Opacity presets, in percent. */
enum class CircleOpacityPreset(val percent: Int) {
    BLACK(100),
    MID_TRANSPARENT(55),
    TRANSPARENT(25)
}

/**
 * Free positions of the circle, one per posture (for example "compact-portrait"), stored as
 * fractions of the window so they survive rotation, folding and split-screen.
 *
 * Serialised as `posture=x,y;posture=x,y`.
 */
object CirclePositions {
    fun parse(raw: String): Map<String, Offset> = raw.split(';')
        .mapNotNull { entry ->
            val (key, value) = entry.split('=', limit = 2).takeIf { it.size == 2 }
                ?: return@mapNotNull null
            val (x, y) = value.split(',').takeIf { it.size == 2 } ?: return@mapNotNull null
            val fx = x.toFloatOrNull() ?: return@mapNotNull null
            val fy = y.toFloatOrNull() ?: return@mapNotNull null
            if (key.isBlank() || !fx.isFinite() || !fy.isFinite()) return@mapNotNull null
            key to Offset(fx.coerceIn(0f, 1f), fy.coerceIn(0f, 1f))
        }
        .toMap()

    fun serialize(positions: Map<String, Offset>): String = positions.entries
        .sortedBy { it.key }
        .joinToString(";") { (key, value) -> "$key=${value.x},${value.y}" }

    fun with(raw: String, posture: String, fraction: Offset): String =
        serialize(parse(raw) + (posture to fraction))

    fun without(raw: String, posture: String): String = serialize(parse(raw) - posture)
}
