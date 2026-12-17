package inc.flide.vim8.ime.ui.circle

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import inc.flide.vim8.AppPrefs

/**
 * Live state of the floating circle, shared between the keyboard UI (which draws it and
 * takes touches) and the input method service (which tells the system which part of the
 * window takes touches and how much room the app gives up).
 *
 * All positions are pixels in the keyboard window.
 */
class FloatingCircleState(private val prefs: AppPrefs) {
    private val circlePrefs get() = prefs.keyboard.floatingCircle

    /** Called whenever the touchable region or the app's room changes. */
    var onRegionChanged: () -> Unit = {}

    var touchMode by mutableStateOf(circlePrefs.touchMode.get())
        private set

    var windowSize by mutableStateOf(Size.Zero)
    var safe by mutableStateOf(Rect.Zero)

    /** Folds that split the window, in window pixels; see [TrackHinges]. */
    var hingesInWindow by mutableStateOf(emptyList<Rect>())
    var centre by mutableStateOf(Offset.Zero)
        private set
    var radius by mutableFloatStateOf(0f)
        private set
    var zone by mutableStateOf(Rect.Zero)
        private set

    /** Window y above which the app keeps the screen (window height when nothing is taken). */
    var contentTop by mutableFloatStateOf(Float.NaN)
        private set

    var isEditing by mutableStateOf(false)
        private set

    /** Circle centre while dragging in edit mode. */
    var editCentre by mutableStateOf<Offset?>(null)
        private set

    var isMenuOpen by mutableStateOf(false)
        private set
    var menuRect by mutableStateOf(Rect.Zero)

    /** Bounds of the classic keyboard shown for number, selection, symbol, clipboard modes. */
    var panelRect by mutableStateOf<Rect?>(null)

    var lastInputAt by mutableLongStateOf(0L)
        private set

    /** Bounds of the suggestion chips while they are shown, else null; they take touches. */
    var chipsRect by mutableStateOf<Rect?>(null)
        private set

    fun setChips(rect: Rect?) {
        if (rect == chipsRect) return
        chipsRect = rect
        onRegionChanged()
    }

    fun update(centre: Offset, radius: Float, zone: Rect, contentTop: Float) {
        val changed = centre != this.centre || radius != this.radius || zone != this.zone ||
            contentTop != this.contentTop
        this.centre = centre
        this.radius = radius
        this.zone = zone
        this.contentTop = contentTop
        if (changed) onRegionChanged()
    }

    fun onStartInput() {
        if (circlePrefs.alwaysStartCircleOnly.get()) setMode(TouchMode.CIRCLE_ONLY)
        closeMenu()
    }

    fun toggleMode() = setMode(touchMode.toggled())

    fun setMode(mode: TouchMode) {
        if (mode == touchMode) return
        touchMode = mode
        if (!circlePrefs.alwaysStartCircleOnly.get()) circlePrefs.touchMode.set(mode)
        onRegionChanged()
    }

    fun noteInput(time: Long) {
        lastInputAt = time
    }

    fun openMenu() {
        isMenuOpen = true
        onRegionChanged()
    }

    fun closeMenu() {
        if (!isMenuOpen) return
        isMenuOpen = false
        menuRect = Rect.Zero
        onRegionChanged()
    }

    fun startEditing() {
        closeMenu()
        editCentre = centre
        isEditing = true
        onRegionChanged()
    }

    fun dragBy(delta: Offset) {
        val from = editCentre ?: centre
        editCentre = CircleGeometry.clampCentre(from + delta, radius, safe)
    }

    /** Saves the dragged position for [posture] and switches to free placement. */
    fun confirmEditing(posture: String) {
        val dropped = editCentre ?: centre
        circlePrefs.positions.set(
            CirclePositions.with(
                circlePrefs.positions.get(),
                posture,
                CircleGeometry.toFraction(dropped, windowSize)
            )
        )
        circlePrefs.placement.set(CirclePlacement.FREE)
        stopEditing()
    }

    fun cancelEditing() = stopEditing()

    /** Forgets the free position of [posture]; the circle goes back to its default spot. */
    fun resetPosition(posture: String) {
        circlePrefs.positions.set(CirclePositions.without(circlePrefs.positions.get(), posture))
        if (isEditing) editCentre = null
        closeMenu()
        onRegionChanged()
    }

    private fun stopEditing() {
        isEditing = false
        editCentre = null
        onRegionChanged()
    }
}
