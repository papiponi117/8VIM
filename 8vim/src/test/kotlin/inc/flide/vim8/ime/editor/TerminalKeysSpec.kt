package inc.flide.vim8.ime.editor

import android.view.KeyEvent
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.shouldBe

class TerminalKeysSpec : FunSpec({
    context("isTerminal") {
        withData(
            "com.termux" to true,
            "org.gnu.emacs" to true,
            "org.gnu.emacs.debug" to true,
            "com.termuxx" to false,
            "com.whatsapp" to false,
            "" to false
        ) { (name, expected) -> TerminalKeys.isTerminal(name) shouldBe expected }
        test("no package") { TerminalKeys.isTerminal(null) shouldBe false }
    }

    context("ctrlKeyCode") {
        withData(
            "c" to KeyEvent.KEYCODE_C,
            "C" to KeyEvent.KEYCODE_C,
            "a" to KeyEvent.KEYCODE_A,
            "z" to KeyEvent.KEYCODE_Z,
            " " to KeyEvent.KEYCODE_SPACE,
            "1" to null,
            "ab" to null,
            "" to null
        ) { (text, expected) -> TerminalKeys.ctrlKeyCode(text) shouldBe expected }
    }
})
