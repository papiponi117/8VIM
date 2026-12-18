package inc.flide.vim8.ime.keyboard.xpad.gestures

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe

/** Runs scheduled blocks only when the test advances time. */
class ManualScheduler : CentreTapDetector.Scheduler {
    private data class Task(val at: Long, val block: () -> Unit, var cancelled: Boolean = false)

    var now = 0L
        private set
    private val tasks = mutableListOf<Task>()

    override fun schedule(delayMs: Long, block: () -> Unit): CentreTapDetector.Cancellable {
        val task = Task(now + delayMs, block)
        tasks += task
        return CentreTapDetector.Cancellable { task.cancelled = true }
    }

    fun advanceTo(time: Long) {
        while (true) {
            val next = tasks.filter { !it.cancelled && it.at <= time }.minByOrNull { it.at }
                ?: break
            tasks.remove(next)
            now = next.at
            next.block()
        }
        now = time
    }
}

class CentreTapDetectorSpec : FunSpec({
    lateinit var scheduler: ManualScheduler
    lateinit var events: MutableList<String>
    var config = CentreTapDetector.Config(2, 250, 600)

    fun detector() = CentreTapDetector(
        { config },
        scheduler,
        object : CentreTapDetector.Listener {
            override fun onHeldTap() {
                events += "tap"
            }

            override fun onToggleZone() {
                events += "toggle"
            }

            override fun onLongPressMenu() {
                events += "menu"
            }
        }
    )

    /** A tap from [down] to [up]; returns whether the caller must not type it. */
    fun CentreTapDetector.tap(down: Long, up: Long): Boolean {
        scheduler.advanceTo(down)
        onDown(down, insideCircle = true)
        scheduler.advanceTo(up)
        return onCentreTapUp(up)
    }

    beforeTest {
        scheduler = ManualScheduler()
        events = mutableListOf()
        config = CentreTapDetector.Config(2, 250, 600)
    }

    test("double tap toggles the zone and types nothing") {
        val d = detector()
        d.tap(0, 60) shouldBe true
        d.tap(200, 260) shouldBe true
        scheduler.advanceTo(2_000)
        events shouldContainExactly listOf("toggle")
    }

    test("single tap is typed once the double-tap time has passed") {
        val d = detector()
        d.tap(0, 60) shouldBe true
        scheduler.advanceTo(300)
        events.shouldBeEmpty()
        scheduler.advanceTo(310)
        events shouldContainExactly listOf("tap")
    }

    test("two slow taps type two spaces and do not toggle") {
        val d = detector()
        d.tap(0, 60)
        d.tap(400, 460)
        scheduler.advanceTo(2_000)
        events shouldContainExactly listOf("tap", "tap")
    }

    test("a stroke right after a tap types the held tap first") {
        val d = detector()
        d.tap(0, 60)
        scheduler.advanceTo(100)
        d.onDown(100, insideCircle = true)
        events.shouldBeEmpty()
        d.onStrokeStarted()
        events shouldContainExactly listOf("tap")
    }

    test("a stroke starting outside the circle types the held tap at once") {
        val d = detector()
        d.tap(0, 60)
        scheduler.advanceTo(100)
        d.onDown(100, insideCircle = false)
        events shouldContainExactly listOf("tap")
    }

    test("triple tap mode: two taps are typed, three toggle") {
        config = config.copy(tapsToToggle = 3)
        val d = detector()
        d.tap(0, 50)
        d.tap(150, 200)
        scheduler.advanceTo(1_000)
        events shouldContainExactly listOf("tap", "tap")
        events.clear()
        d.tap(2_000, 2_050)
        d.tap(2_150, 2_200)
        d.tap(2_300, 2_350)
        scheduler.advanceTo(4_000)
        events shouldContainExactly listOf("toggle")
    }

    test("long press opens the menu and types nothing") {
        val d = detector()
        scheduler.advanceTo(0)
        d.onDown(0, insideCircle = true)
        scheduler.advanceTo(700)
        events shouldContainExactly listOf("menu")
        d.onCentreTapUp(800) shouldBe true
        scheduler.advanceTo(2_000)
        events shouldContainExactly listOf("menu")
    }

    test("a long press does not count as the first tap of a double tap") {
        val d = detector()
        scheduler.advanceTo(0)
        d.onDown(0, insideCircle = true)
        scheduler.advanceTo(700)
        d.onCentreTapUp(700)
        d.tap(800, 850)
        scheduler.advanceTo(2_000)
        events shouldContainExactly listOf("menu", "tap")
    }

    test("moving off the centre cancels the long press") {
        val d = detector()
        d.onDown(0, insideCircle = true)
        scheduler.advanceTo(100)
        d.onStrokeStarted()
        scheduler.advanceTo(2_000)
        events.shouldBeEmpty()
    }

    test("toggle off: taps are not held and the caller types them") {
        config = config.copy(tapsToToggle = null)
        val d = detector()
        d.tap(0, 60) shouldBe false
        d.tap(100, 160) shouldBe false
        scheduler.advanceTo(2_000)
        events.shouldBeEmpty()
    }

    test("long press off: holding the centre does nothing special") {
        config = config.copy(longPressMs = null)
        val d = detector()
        d.onDown(0, insideCircle = true)
        scheduler.advanceTo(5_000)
        events.shouldBeEmpty()
    }
})
