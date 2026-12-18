package inc.flide.vim8.ime.ui.circle

import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import inc.flide.vim8.R
import inc.flide.vim8.Vim8ImeService
import inc.flide.vim8.appPreferenceModel
import inc.flide.vim8.datastore.model.observeAsState
import inc.flide.vim8.ime.keyboard.xpad.Keyboard
import inc.flide.vim8.ime.keyboard.xpad.KeyboardController
import inc.flide.vim8.ime.keyboard.xpad.SectorCorner
import inc.flide.vim8.ime.keyboard.xpad.SectorLineStyle
import inc.flide.vim8.ime.keyboard.xpad.gestures.CentreTapDetector
import inc.flide.vim8.lib.compose.DisposableLifecycleEffect
import inc.flide.vim8.lib.compose.stringRes
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.onFailure
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

const val CIRCLE_MIN_SIZE_DP = 72
const val CIRCLE_MAX_SIZE_DP = 260
private const val ZONE_PREVIEW_MS = 1500L
private val tickStroke = 1.75.dp
private val indicatorDot = 3.dp
private val zoneOutline = 1.dp
private const val RIM_GAP_DEGREES = 6f

/**
 * The floating circle: a filled black circle with optional sector tick marks, the gesture
 * trail and the zone indicator; everything else in the keyboard window is transparent and,
 * through the service's touchable region, passes touches to the app below.
 *
 * Gestures are read by the unchanged [KeyboardController]; [CircleTouchGate] only chooses
 * which gestures reach it.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun FloatingCircleLayout(
    state: FloatingCircleState,
    onOpenSettings: () -> Unit,
    onSwitchKeyboard: () -> Unit
) = with(LocalDensity.current) {
    val context = LocalContext.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val prefs by appPreferenceModel()
    val circlePrefs = prefs.keyboard.floatingCircle

    val sizeDp by circlePrefs.sizeDp.observeAsState()
    val opacity by circlePrefs.opacity.observeAsState()
    val showTicks by circlePrefs.showTicks.observeAsState()
    val tickLength by circlePrefs.tickLength.observeAsState()
    val tickColor by circlePrefs.tickColor.observeAsState()
    val showOutline by circlePrefs.showOutline.observeAsState()
    val outlineColor by circlePrefs.outlineColor.observeAsState()
    val outlineWidthDp by circlePrefs.outlineWidthDp.observeAsState()
    val zoneSize by circlePrefs.zoneSize.observeAsState()
    val reachLeft by circlePrefs.zoneReachLeft.observeAsState()
    val reachRight by circlePrefs.zoneReachRight.observeAsState()
    val reachUp by circlePrefs.zoneReachUp.observeAsState()
    val reachDown by circlePrefs.zoneReachDown.observeAsState()
    val showIndicator by circlePrefs.showModeIndicator.observeAsState()
    val placement by circlePrefs.placement.observeAsState()
    val handedness by circlePrefs.handedness.observeAsState()
    val marginDp by circlePrefs.marginDp.observeAsState()
    val positions by circlePrefs.positions.observeAsState()
    val keepFieldAbove by circlePrefs.keepFieldAbove.observeAsState()
    val autoOffEnabled by circlePrefs.autoOffEnabled.observeAsState()
    val autoOffSeconds by circlePrefs.autoOffSeconds.observeAsState()
    val showRim by circlePrefs.showRimColours.observeAsState()
    val rimWidthDp by circlePrefs.rimWidthDp.observeAsState()
    val rimColours = RimSector.entries.map { sector ->
        val colour by circlePrefs.rimColourOf(sector).observeAsState()
        Color(colour)
    }
    val display = prefs.keyboard.display
    val lineStyle by display.lineStyle.observeAsState()
    val cornerColours = SectorCorner.entries.map { corner ->
        val colour by display.colourOf(corner).observeAsState()
        Color(colour)
    }

    val keyboard = remember { Keyboard(context) }
    val controller = remember { KeyboardController(context) }.also { it.keyboard = keyboard }
    val gate = remember { CircleTouchGate() }
    val touchEvents = remember { Channel<MotionEvent>(64) }
    val scope = rememberCoroutineScope()

    // Placement: everything below is plain arithmetic on the current window and settings.
    val posture = CirclePlan.postureKey(
        configuration.screenWidthDp.toFloat(),
        configuration.screenHeightDp.toFloat()
    )
    val radius = sizeDp.coerceIn(CIRCLE_MIN_SIZE_DP, CIRCLE_MAX_SIZE_DP).dp.toPx() / 2f
    val planInput = CirclePlanInput(
        window = state.windowSize,
        safe = state.safe,
        radius = radius,
        margin = marginDp.dp.toPx(),
        placement = placement,
        handedness = handedness,
        freeFraction = CirclePositions.parse(positions)[posture],
        hinges = hingesInView(state.hingesInWindow, view),
        keepFieldAbove = keepFieldAbove
    )
    val planned = CirclePlan.centre(planInput)
    val centre = state.editCentre ?: planned
    val zone = CircleGeometry.touchZone(
        centre,
        radius,
        zoneSize / 10f,
        ZoneReach(reachLeft / 10f, reachRight / 10f, reachUp / 10f, reachDown / 10f)
    )
    keyboard.circle.centre = centre
    keyboard.circle.radius = radius
    val contentTop = CirclePlan.contentTop(planInput, planned)
    SideEffect {
        if (state.windowSize != Size.Zero) state.update(centre, radius, zone, contentTop)
    }
    // Keep back-swipe navigation from stealing strokes that start in the touch zone near a
    // screen edge. Android honours at most 200 dp of exclusion per edge.
    SideEffect {
        val taken = if (state.touchMode == TouchMode.EXTENDED) zone else Rect(centre, radius)
        ViewCompat.setSystemGestureExclusionRects(
            view,
            listOf(
                android.graphics.Rect(
                    taken.left.toInt(),
                    taken.top.toInt(),
                    taken.right.toInt(),
                    taken.bottom.toInt()
                )
            )
        )
    }

    // Briefly outline the touch zone whenever its size or reach changes (e.g. in settings).
    var showZoneOutline by remember { mutableStateOf(false) }
    var zoneSettingsSeen by remember { mutableStateOf<List<Int>?>(null) }
    val zoneSettings = listOf(zoneSize, reachLeft, reachRight, reachUp, reachDown, sizeDp)
    LaunchedEffect(zoneSettings) {
        if (zoneSettingsSeen != null && zoneSettingsSeen != zoneSettings) {
            showZoneOutline = true
            delay(ZONE_PREVIEW_MS)
            showZoneOutline = false
        }
        zoneSettingsSeen = zoneSettings
    }

    // The zone switches itself off after a while without input, if asked to.
    LaunchedEffect(state.touchMode, state.lastInputAt, autoOffEnabled, autoOffSeconds) {
        if (autoOffEnabled && state.touchMode == TouchMode.EXTENDED) {
            delay(autoOffSeconds.coerceAtLeast(1) * 1000L)
            state.setMode(TouchMode.CIRCLE_ONLY)
        }
    }

    DisposableEffect(controller) {
        controller.centreTaps = CentreTapDetector(
            config = {
                CentreTapDetector.Config(
                    tapsToToggle = circlePrefs.toggleGesture.get().taps
                        .takeIf { circlePrefs.toggleEnabled.get() },
                    multiTapTimeoutMs = circlePrefs.multiTapTimeoutMs.get().toLong(),
                    longPressMs = circlePrefs.longPressMs.get().toLong().takeIf {
                        circlePrefs.longPressEnabled.get() &&
                            !controller.layoutUsesCentreLongPress()
                    }
                )
            },
            scheduler = { delayMs, block ->
                val job: Job = scope.launch {
                    delay(delayMs)
                    block()
                }
                CentreTapDetector.Cancellable { job.cancel() }
            },
            listener = object : CentreTapDetector.Listener {
                override fun onHeldTap() = controller.typeCentreTap()

                override fun onToggleZone() {
                    state.toggleMode()
                    Vim8ImeService.inputFeedbackController()?.performHapticFeedback(0.5)
                }

                override fun onLongPressMenu() {
                    state.openMenu()
                    Vim8ImeService.inputFeedbackController()?.performHapticFeedback(0.8)
                }
            }
        )
        onDispose {
            controller.centreTaps?.flush()
            controller.centreTaps = null
        }
    }

    fun cancelGesture() {
        gate.reset()
        try {
            val event = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
            controller.onTouchEventInternal(event)
            event.recycle()
        } catch (e: Throwable) {
            // Ignore: nothing to cancel.
        }
    }
    DisposableEffect(Unit) { onDispose { cancelGesture() } }
    DisposableLifecycleEffect(onPause = { cancelGesture() })

    val alpha = opacity.coerceIn(10, 100) / 100f

    Box(modifier = Modifier.fillMaxSize()) {
        CircleSurface(state, gate, touchEvents, controller, centre, radius) {
            CircleLook(
                alpha,
                showTicks,
                tickLength,
                Color(tickColor),
                showIndicator,
                showZoneOutline,
                outlineWidth = if (showOutline) outlineWidthDp.coerceIn(1, 4).dp else 0.dp,
                outlineColor = Color(outlineColor),
                tickColours = cornerColours.takeIf { lineStyle == SectorLineStyle.FOUR_COLOURS },
                rimWidth = if (showRim) rimWidthDp.coerceIn(2, 16).dp else 0.dp,
                rimColours = rimColours
            )
        }
        if (!state.isEditing) {
            CircleSuggestionChips(state)
        } else {
            SideEffect { state.setChips(null) }
        }
        if (state.isMenuOpen) {
            CircleMenu(
                state = state,
                onOpenSettings = onOpenSettings,
                onSwitchKeyboard = onSwitchKeyboard,
                onResetPosition = { state.resetPosition(posture) }
            )
        }
        if (state.isEditing) {
            EditPositionOverlay(state = state, posture = posture)
        }
    }

    LaunchedEffect(Unit) {
        for (event in touchEvents) {
            if (!isActive) break
            controller.onTouchEventInternal(event)
            event.recycle()
        }
    }
}

/** What the circle looks like; the trail is drawn by the controller. */
private data class CircleLook(
    val alpha: Float,
    val showTicks: Boolean,
    val tickLength: Int,
    val tickColor: Color,
    val showIndicator: Boolean,
    val showZoneOutline: Boolean,
    /** Thin ring around the edge, so the circle shows on a black screen; zero for none. */
    val outlineWidth: Dp,
    val outlineColor: Color,
    /** One colour per tick, in [SectorCorner] order, for the four-colour look; else null. */
    val tickColours: List<Color>? = null,
    /** Width of the coloured sector arcs on the rim; zero for none. */
    val rimWidth: Dp = 0.dp,
    /** One colour per sector, in [RimSector] order. */
    val rimColours: List<Color> = emptyList()
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CircleSurface(
    state: FloatingCircleState,
    gate: CircleTouchGate,
    touchEvents: Channel<MotionEvent>,
    controller: KeyboardController,
    centre: Offset,
    radius: Float,
    look: () -> CircleLook
) {
    val view = LocalView.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                state.windowSize = coordinates.size.toSize()
                state.safe = safeArea(view, coordinates.size.toSize())
            }
            .pointerInteropFilter { event ->
                val point = Offset(event.x, event.y)
                if (event.actionMasked == MotionEvent.ACTION_DOWN && state.isMenuOpen) {
                    state.closeMenu()
                }
                val taken = gate.accept(
                    event.actionMasked,
                    point,
                    state.touchMode,
                    state.centre,
                    state.radius,
                    state.zone
                )
                if (taken) {
                    state.noteInput(event.eventTime)
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN,
                        MotionEvent.ACTION_MOVE,
                        MotionEvent.ACTION_UP,
                        MotionEvent.ACTION_CANCEL -> {
                            val copy = MotionEvent.obtainNoHistory(event)
                            touchEvents.trySend(copy).onFailure { copy.recycle() }
                        }
                    }
                }
                taken
            }
            .drawBehind {
                val look = look()
                val (alpha, showTicks, tickLength, tick, showIndicator, showZoneOutline) = look
                drawCircle(Color.Black.copy(alpha = alpha), radius, centre)
                // The ring keeps its own colour, not the fill's opacity, so it stays visible.
                val ring = look.outlineWidth.toPx()
                if (ring > 0f) {
                    drawCircle(
                        look.outlineColor,
                        radius - ring / 2f,
                        centre,
                        style = Stroke(width = ring)
                    )
                }
                // Coloured sector arcs, just inside the outline, keeping their own opacity.
                val rim = look.rimWidth.toPx()
                if (rim > 0f) {
                    val arcRadius = radius - ring - rim / 2f
                    for (arc in RimArcs.arcs(RIM_GAP_DEGREES)) {
                        drawArc(
                            color = look.rimColours.getOrElse(arc.sector.ordinal) { tick },
                            startAngle = arc.startAngle,
                            sweepAngle = arc.sweepAngle,
                            useCenter = false,
                            topLeft = Offset(centre.x - arcRadius, centre.y - arcRadius),
                            size = Size(arcRadius * 2f, arcRadius * 2f),
                            style = Stroke(width = rim)
                        )
                    }
                }
                if (showTicks) {
                    val width = tickStroke.toPx()
                    val segments = CircleGeometry.ticks(
                        centre,
                        radius,
                        tickLength / 100f,
                        inset = ring + rim + width / 2f + 1.dp.toPx()
                    )
                    for ((i, segment) in segments.withIndex()) {
                        val colour = look.tickColours?.getOrNull(i) ?: tick
                        drawLine(
                            colour.copy(alpha = colour.alpha * alpha),
                            segment.start,
                            segment.end,
                            strokeWidth = width,
                            cap = StrokeCap.Round
                        )
                    }
                }
                if (showIndicator && state.touchMode == TouchMode.EXTENDED) {
                    drawCircle(tick.copy(alpha = tick.alpha * alpha), indicatorDot.toPx(), centre)
                }
                if (showZoneOutline || state.isEditing) {
                    drawZone(state.zone)
                }
                if (controller.hasTrail && controller.trailPoints.isNotEmpty()) {
                    controller.drawTrail(this, controller.trailPoints)
                }
            }
    )
}

private fun DrawScope.drawZone(zone: Rect) {
    drawRect(
        color = Color.White.copy(alpha = 0.45f),
        topLeft = zone.topLeft,
        size = zone.size,
        style = Stroke(zoneOutline.toPx())
    )
    drawRect(
        color = Color.Black.copy(alpha = 0.35f),
        topLeft = zone.topLeft.copy(x = zone.left + 1f, y = zone.top + 1f),
        size = zone.size.copy(width = zone.width - 2f, height = zone.height - 2f),
        style = Stroke(zoneOutline.toPx())
    )
}

/**
 * Part of the window clear of system bars, display cutouts and system gesture areas (back
 * swipe at the sides, home bar at the bottom), so the circle can never end up under them.
 */
private fun safeArea(view: View, size: Size): Rect {
    val insets = ViewCompat.getRootWindowInsets(view)?.getInsets(
        WindowInsetsCompat.Type.systemBars() or
            WindowInsetsCompat.Type.displayCutout() or
            WindowInsetsCompat.Type.systemGestures()
    )
    return if (insets == null) {
        Rect(0f, 0f, size.width, size.height)
    } else {
        Rect(
            insets.left.toFloat(),
            insets.top.toFloat(),
            size.width - insets.right,
            size.height - insets.bottom
        )
    }
}

@Composable
private fun CircleMenu(
    state: FloatingCircleState,
    onOpenSettings: () -> Unit,
    onSwitchKeyboard: () -> Unit,
    onResetPosition: () -> Unit
) = with(LocalDensity.current) {
    val prefs by appPreferenceModel()
    val suggestionsOn by prefs.wordPrediction.enabled.observeAsState()
    val menuWidth = 200.dp
    // Open on the side of the circle that faces the middle of the screen.
    val towardsLeft = state.centre.x > state.windowSize.width / 2f
    val gap = 8.dp.toPx()
    val x = if (towardsLeft) {
        state.centre.x - state.radius - gap - menuWidth.toPx()
    } else {
        state.centre.x + state.radius + gap
    }
    val top = state.centre.y - state.radius
    val menuHeight = state.menuRect.height.takeIf { it > 0f } ?: (6 * 48).dp.toPx()
    val clampedX = x.coerceIn(
        state.safe.left,
        (state.safe.right - menuWidth.toPx()).coerceAtLeast(state.safe.left)
    )
    val clampedY = top.coerceIn(
        state.safe.top,
        (state.safe.bottom - menuHeight).coerceAtLeast(state.safe.top)
    )

    LaunchedEffect(Unit) {
        delay(8_000)
        state.closeMenu()
    }

    Surface(
        modifier = Modifier
            .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
            .width(menuWidth)
            .onGloballyPositioned { state.menuRect = it.boundsInWindow() },
        shape = RoundedCornerShape(12.dp),
        color = Color(0xEE202020),
        contentColor = Color.White
    ) {
        Column {
            MenuItem(stringRes(R.string.circle__menu__settings)) {
                state.closeMenu()
                onOpenSettings()
            }
            MenuItem(stringRes(R.string.circle__menu__edit_position)) { state.startEditing() }
            MenuItem(stringRes(R.string.circle__menu__reset_position), onResetPosition)
            MenuItem(
                stringRes(
                    if (state.touchMode == TouchMode.EXTENDED) {
                        R.string.circle__menu__zone_turn_off
                    } else {
                        R.string.circle__menu__zone_turn_on
                    }
                )
            ) {
                state.toggleMode()
                state.closeMenu()
            }
            MenuItem(
                stringRes(
                    if (suggestionsOn) {
                        R.string.circle__menu__suggestions_turn_off
                    } else {
                        R.string.circle__menu__suggestions_turn_on
                    }
                )
            ) {
                prefs.wordPrediction.enabled.set(!suggestionsOn)
                state.closeMenu()
            }
            MenuItem(stringRes(R.string.circle__menu__switch_keyboard)) {
                state.closeMenu()
                onSwitchKeyboard()
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(label, color = Color.White)
    }
}

/**
 * "Edit position" mode: the whole window takes touches, dragging anywhere moves the circle,
 * and nothing is typed until it is confirmed or cancelled.
 */
@Composable
private fun EditPositionOverlay(state: FloatingCircleState, posture: String) =
    with(LocalDensity.current) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.12f))
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        state.dragBy(drag)
                    }
                }
        ) {
            Surface(
                modifier = Modifier.offset {
                    IntOffset(
                        state.safe.left.roundToInt() + 16.dp.roundToPx(),
                        state.safe.top.roundToInt() + 16.dp.roundToPx()
                    )
                },
                shape = RoundedCornerShape(12.dp),
                color = Color(0xEE202020),
                contentColor = Color.White
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(stringRes(R.string.circle__edit__hint), color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { state.confirmEditing(posture) }) {
                            Text(stringRes(R.string.circle__edit__done), color = Color.White)
                        }
                        TextButton(onClick = { state.resetPosition(posture) }) {
                            Text(stringRes(R.string.circle__edit__reset), color = Color.White)
                        }
                        TextButton(onClick = { state.cancelEditing() }) {
                            Text(stringRes(R.string.circle__edit__cancel), color = Color.White)
                        }
                    }
                }
            }
        }
    }

/** Moves [hinges] from window pixels into the pixels of [view], where the circle is drawn. */
private fun hingesInView(hinges: List<Rect>, view: View): List<Rect> {
    if (hinges.isEmpty()) return hinges
    val location = IntArray(2)
    view.getLocationInWindow(location)
    val shift = Offset(-location[0].toFloat(), -location[1].toFloat())
    return hinges.map { it.translate(shift) }
}
