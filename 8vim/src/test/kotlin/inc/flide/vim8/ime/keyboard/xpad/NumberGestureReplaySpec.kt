package inc.flide.vim8.ime.keyboard.xpad

import android.content.Context
import android.util.DisplayMetrics
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import arrow.core.None
import inc.flide.vim8.AppPrefs
import inc.flide.vim8.R
import inc.flide.vim8.Vim8ImeService
import inc.flide.vim8.appPreferenceModel
import inc.flide.vim8.datastore.CachedPreferenceModel
import inc.flide.vim8.datastore.model.PreferenceData
import inc.flide.vim8.ime.input.InputEventDispatcher
import inc.flide.vim8.ime.input.InputFeedbackController
import inc.flide.vim8.ime.keyboard.xpad.gestures.CentreTapDetector
import inc.flide.vim8.ime.keyboard.xpad.gestures.ManualScheduler
import inc.flide.vim8.ime.layout.Cache
import inc.flide.vim8.ime.layout.YamlLayoutLoader
import inc.flide.vim8.ime.layout.models.KeyboardAction
import inc.flide.vim8.ime.layout.models.KeyboardActionType
import inc.flide.vim8.ime.layout.models.KeyboardData
import inc.flide.vim8.ime.layout.parsers.yaml.YamlParser
import inc.flide.vim8.ime.theme.ThemeManager
import inc.flide.vim8.ime.ui.circle.CircleGeometry
import inc.flide.vim8.ime.ui.circle.CircleTouchGate
import inc.flide.vim8.ime.ui.circle.TouchMode
import inc.flide.vim8.keyboardManager
import inc.flide.vim8.themeManager
import io.kotest.assertions.arrow.core.shouldBeRight
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldContainExactly
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import java.io.File

/**
 * Replays recorded touch strokes through the real [KeyboardController], the real circle
 * geometry and the user's real layout file, and records what the keyboard types.
 *
 * The strokes are the user's number gestures, several of which start OUTSIDE the circle.
 */
class NumberGestureReplaySpec : FunSpec({
    lateinit var keyboardData: KeyboardData
    val typed = mutableListOf<String>()

    fun rawFile(name: String) = File("src/main/res/raw/$name.yaml")

    beforeSpec {
        mockkStatic(::appPreferenceModel)
        mockkStatic(Context::keyboardManager)
        mockkStatic(Context::themeManager)
        mockkObject(Vim8ImeService)
        val dispatcher = mockk<InputEventDispatcher> {
            val action = slot<KeyboardAction>()
            every { sendDownUp(capture(action), any()) } answers {
                val sent = action.captured
                typed += if (sent.keyboardActionType == KeyboardActionType.INPUT_TEXT) {
                    sent.text
                } else {
                    "key:${sent.keyEventCode}"
                }
            }
        }
        val context = mockk<Context> {
            every { resources } returns mockk {
                every { displayMetrics } returns DisplayMetrics().also { it.density = 1f }
                every { openRawResource(R.raw.sector_circle_buttons) } answers {
                    rawFile("sector_circle_buttons").inputStream()
                }
                every { openRawResource(R.raw.d_pad_actions) } answers {
                    rawFile("d_pad_actions").inputStream()
                }
                every { openRawResource(R.raw.special_core_gestures) } answers {
                    rawFile("special_core_gestures").inputStream()
                }
            }
            every { keyboardManager() } returns lazy {
                mockk {
                    every { inputEventDispatcher } returns dispatcher
                    every { activeState } returns mockk { every { isFnOn } returns false }
                }
            }
            every { themeManager() } returns lazy {
                mockk {
                    every { currentTheme } returns mockk {
                        every { value } returns ThemeManager.ThemeInfo(
                            lightColorScheme(),
                            ThemeManager.FixedTrailColor(Color.Black)
                        )
                    }
                }
            }
        }
        ReplayHarness.context = context

        val cache = mockk<Cache>(relaxed = true) { every { load(any()) } returns None }
        val layout = javaClass.getResourceAsStream("/layouts/canumeral.yaml")!!
        YamlLayoutLoader(YamlParser(), cache, context).loadKeyboardData(layout)
            .shouldBeRight().also { keyboardData = it }

        every { Vim8ImeService.keyboardData() } answers { keyboardData }
        every { Vim8ImeService.inputFeedbackController() } returns
            mockk<InputFeedbackController>(relaxed = true)
        every { appPreferenceModel() } returns CachedPreferenceModel(
            mockk<AppPrefs> {
                every { keyboard } returns mockk {
                    every { trail } returns mockk {
                        every { isVisible } returns off()
                    }
                    every { circle } returns mockk {
                        every { dynamic } returns mockk {
                            every { isEnabled } returns off()
                            every { isOverlayEnabled } returns off()
                        }
                    }
                }
            }
        )
    }

    afterSpec { unmockkAll() }

    beforeTest { typed.clear() }

    context("classic keyboard: number strokes type the same digit as defined in the layout") {
        withData(
            nameFn = { "digit $it" },
            TouchTraces.digitStrokes.keys.toList()
        ) { digit ->
            val centre = Offset(540f, 300f)
            val radius = 120f
            ReplayHarness.replay(
                centre,
                radius,
                TouchTraces.stroke(centre, radius, TouchTraces.digitStrokes.getValue(digit))
            )
            typed shouldContainExactly listOf(digit)
        }
    }

    context("floating circle: what passes the touch gate types the same digit") {
        // Bottom-right corner of a phone screen, smaller circle than the classic keyboard.
        val centre = Offset(900f, 2050f)
        val radius = 140f

        fun typedThroughGate(digit: String, mode: TouchMode): List<String> {
            typed.clear()
            // 1.0x zone, extended only on the side the stroke starts on.
            val reach = TouchTraces.minimalReach(digit)
            val zone = CircleGeometry.touchZone(centre, radius, 1f, reach)
            val controller = ReplayHarness.controller(centre, radius)
            val gate = CircleTouchGate()
            TouchTraces.stroke(centre, radius, TouchTraces.digitStrokes.getValue(digit))
                .filter { gate.accept(it.action, it.position, mode, centre, radius, zone) }
                .forEach { controller.onTouchEventInternal(it.toMotionEvent()) }
            return typed.toList()
        }

        withData(
            nameFn = { "EXTENDED, left start: digit $it" },
            TouchTraces.leftStartDigits
        ) { digit ->
            typedThroughGate(digit, TouchMode.EXTENDED) shouldContainExactly listOf(digit)
        }

        withData(
            nameFn = { "EXTENDED, right start: digit $it" },
            TouchTraces.rightStartDigits
        ) { digit ->
            typedThroughGate(digit, TouchMode.EXTENDED) shouldContainExactly listOf(digit)
        }

        withData(
            nameFn = { "EXTENDED, any start: digit $it" },
            TouchTraces.digitStrokes.keys.toList()
        ) { digit ->
            typedThroughGate(digit, TouchMode.EXTENDED) shouldContainExactly listOf(digit)
        }

        withData(
            nameFn = { "CIRCLE ONLY, outside start does not reach the keyboard: digit $it" },
            TouchTraces.digitStrokes.keys.toList()
        ) { digit ->
            typedThroughGate(digit, TouchMode.CIRCLE_ONLY) shouldContainExactly emptyList()
        }
    }

    context("floating circle centre taps") {
        val centre = Offset(540f, 1600f)
        val radius = 160f
        lateinit var scheduler: ManualScheduler
        lateinit var toggles: MutableList<String>

        fun controller(): KeyboardController {
            scheduler = ManualScheduler()
            toggles = mutableListOf()
            val controller = ReplayHarness.controller(centre, radius)
            controller.centreTaps = CentreTapDetector(
                { CentreTapDetector.Config(2, 250, 600) },
                scheduler,
                object : CentreTapDetector.Listener {
                    override fun onHeldTap() = controller.typeCentreTap()
                    override fun onToggleZone() {
                        toggles += "toggle"
                    }
                    override fun onLongPressMenu() {
                        toggles += "menu"
                    }
                }
            )
            return controller
        }

        fun KeyboardController.play(touches: List<RecordedTouch>) = touches.forEach {
            scheduler.advanceTo(it.time)
            onTouchEventInternal(it.toMotionEvent())
        }

        fun tapAt(time: Long) = TouchTraces.stroke(
            centre,
            radius,
            listOf(TouchTraces.CENTRE),
            startTime = time,
            msPerSample = 40L
        )

        test("double tap on the centre switches the zone and types nothing") {
            val c = controller()
            c.play(tapAt(1_000) + tapAt(1_150))
            scheduler.advanceTo(5_000)
            toggles shouldContainExactly listOf("toggle")
            typed shouldContainExactly emptyList()
        }

        test("a single tap still types what the layout maps it to, a space") {
            val c = controller()
            c.play(tapAt(1_000))
            scheduler.advanceTo(5_000)
            toggles shouldContainExactly emptyList()
            typed shouldContainExactly listOf(" ")
        }

        test("a tap right before a number stroke keeps the typed order") {
            val c = controller()
            val stroke = TouchTraces.stroke(
                centre,
                radius,
                TouchTraces.digitStrokes.getValue("1"),
                startTime = 1_100
            )
            c.play(tapAt(1_000) + stroke)
            scheduler.advanceTo(10_000)
            typed shouldContainExactly listOf(" ", "1")
        }

        withData(
            nameFn = { "number stroke $it still types $it" },
            TouchTraces.digitStrokes.keys.toList()
        ) { digit ->
            val c = controller()
            c.play(TouchTraces.stroke(centre, radius, TouchTraces.digitStrokes.getValue(digit)))
            scheduler.advanceTo(100_000)
            typed shouldContainExactly listOf(digit)
            toggles shouldContainExactly emptyList()
        }
    }
})

/** Feeds recorded touches to a fresh controller with a real [Keyboard] at a given place. */
object ReplayHarness {
    lateinit var context: Context

    fun controller(centre: Offset, radius: Float): KeyboardController {
        val keyboard = Keyboard(context).also {
            it.circle.centre = centre
            it.circle.radius = radius
        }
        return KeyboardController(context).also { it.keyboard = keyboard }
    }

    fun replay(centre: Offset, radius: Float, touches: List<RecordedTouch>) {
        val controller = controller(centre, radius)
        touches.forEach { controller.onTouchEventInternal(it.toMotionEvent()) }
    }
}

private fun off(): PreferenceData<Boolean> = mockk(relaxed = true) {
    every { get() } returns false
}
