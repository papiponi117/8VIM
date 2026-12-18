package inc.flide.vim8.ime.ui.circle

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import inc.flide.vim8.appPreferenceModel
import inc.flide.vim8.datastore.model.observeAsState
import inc.flide.vim8.suggestionsManager
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private val chipGap = 10.dp
private val chipShape = RoundedCornerShape(16.dp)
private val chipColor = Color(0xEE202020)

/**
 * Next-word suggestions beside the floating circle. They are part of the touchable region
 * only while shown ([FloatingCircleState.chipsRect]), and fade after the chosen idle time
 * so they do not keep blocking the app below.
 */
@Composable
fun CircleSuggestionChips(state: FloatingCircleState) = with(LocalDensity.current) {
    val context = LocalContext.current
    val prefs by appPreferenceModel()
    val prediction = prefs.wordPrediction
    val enabled by prediction.enabled.observeAsState()
    val side by prediction.circleChipSide.observeAsState()
    val fadeSeconds by prediction.circleChipFadeSeconds.observeAsState()
    val suggestionsManager by context.suggestionsManager()
    val suggestions by suggestionsManager.suggestions.collectAsState()

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(suggestions, enabled, fadeSeconds) {
        visible = enabled && suggestions.isNotEmpty()
        if (visible && fadeSeconds > 0) {
            delay(fadeSeconds * 1000L)
            visible = false
        }
    }
    val shown = visible && state.radius > 0f
    if (!shown) SideEffect { state.setChips(null) }
    DisposableEffect(Unit) { onDispose { state.setChips(null) } }

    var measured by remember { mutableStateOf(Size.Zero) }
    val rect = CircleChipPlacement.place(
        centre = state.centre,
        radius = state.radius,
        side = side,
        chips = measured,
        gap = chipGap.toPx(),
        safe = state.safe
    )

    AnimatedVisibility(visible = shown, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                .onGloballyPositioned {
                    measured = it.size.toSize()
                    if (shown) state.setChips(it.boundsInWindow())
                }
        ) {
            val commit: (String) -> Unit = { word -> suggestionsManager.commitWord(word) }
            if (side == CircleChipSide.ABOVE) {
                // Best in the middle, as on the classic suggestion bar.
                val order = listOf(2, 0, 1).mapNotNull { suggestions.getOrNull(it) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    order.forEach { Chip(it, commit) }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    suggestions.forEach { Chip(it, commit) }
                }
            }
        }
    }
}

@Composable
private fun Chip(word: String, onClick: (String) -> Unit) {
    Surface(
        modifier = Modifier.clickable { onClick(word) },
        shape = chipShape,
        color = chipColor,
        contentColor = Color.White
    ) {
        // The theme's text styles carry their own colour (black in a light theme), which
        // would win over contentColor, so the chip sets white on its text directly.
        Text(
            text = word,
            color = Color.White,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .widthIn(max = 160.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
