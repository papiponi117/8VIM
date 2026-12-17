package inc.flide.vim8.ime.ui.floating

import androidx.compose.ui.geometry.Size
import kotlin.math.min

internal fun Size.isWithinHeight(screenSize: Size) = height > screenSize.minHeight &&
    height < screenSize.maxHeight

internal fun Size.isWithinWidth(screenSize: Size) = width > screenSize.minWidth &&
    width < screenSize.maxWidth

/**
 * Smallest floating keyboard side, in dp. It used to be 60% of the screen's short side,
 * which on a large unfolded foldable (about 830 dp) forced a keyboard of 500 dp or more.
 * Now it is that, or [FLOATING_MIN_SIDE_DP], whichever is smaller.
 */
internal const val FLOATING_MIN_SIDE_DP = 180f

/** Default floating keyboard side, in dp: as before on phones, capped on large screens. */
internal const val FLOATING_DEFAULT_SIDE_DP = 300f

internal val Size.minHeight: Float
    get() = min(min(height, width) * 0.6f, FLOATING_MIN_SIDE_DP)
internal val Size.maxHeight: Float
    get() = min(height, width) * 0.8f
internal val Size.defaultSide: Float
    get() = min(min(height, width) * 0.6f, FLOATING_DEFAULT_SIDE_DP)
internal val Size.minWidth: Float
    get() = minHeight
internal val Size.maxWidth: Float
    get() = maxHeight

fun Size.coerceIn(size: Size): Size = Size(
    width = width.coerceIn(size.minWidth, size.maxWidth),
    height = height.coerceIn(size.minHeight, size.maxHeight)
)
