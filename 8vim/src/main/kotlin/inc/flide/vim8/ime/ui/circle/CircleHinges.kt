package inc.flide.vim8.ime.ui.circle

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Rect
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Keeps [FloatingCircleState.hingesInWindow] up to date with the folds that split the window: a
 * half-opened foldable, or a hinge that hides content. A fully open, flat fold is not one
 * of them, so the circle may sit across the crease of a flat Magic V5 screen.
 *
 * [uiContext] must be a UI context (the input method service itself, not a wrapper).
 * Devices that report no folds, or refuse an input method context, leave the list empty.
 */
@Composable
fun TrackHinges(uiContext: Context, state: FloatingCircleState) {
    LaunchedEffect(uiContext) {
        val tracker = runCatching { WindowInfoTracker.getOrCreate(uiContext) }.getOrNull()
            ?: return@LaunchedEffect
        runCatching { tracker.windowLayoutInfo(uiContext) }
            .getOrNull()
            ?.map { info ->
                info.displayFeatures
                    .filterIsInstance<FoldingFeature>()
                    .filter { it.isSeparating }
                    .map {
                        val b = it.bounds
                        Rect(
                            b.left.toFloat(),
                            b.top.toFloat(),
                            b.right.toFloat(),
                            b.bottom.toFloat()
                        )
                    }
            }
            ?.catch { emit(emptyList()) }
            ?.collect { state.hingesInWindow = it }
    }
}
