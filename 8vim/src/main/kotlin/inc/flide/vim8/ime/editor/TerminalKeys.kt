package inc.flide.vim8.ime.editor

import android.view.KeyEvent

/**
 * Terminal apps (Termux, Emacs) read real key presses, not committed text: Ctrl+C must
 * arrive as a key press with Ctrl held, and Backspace as a delete key, because there is
 * no text buffer for the keyboard to edit. Every other app keeps the normal behaviour.
 */
object TerminalKeys {
    const val CTRL_META = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON

    private val TERMINAL_PACKAGES = setOf("com.termux", "org.gnu.emacs")

    fun isTerminal(packageName: String?): Boolean {
        val name = packageName ?: return false
        return TERMINAL_PACKAGES.any { name == it || name.startsWith("$it.") }
    }

    /** Key code to send for Ctrl + [text], or null when there is no such key. */
    fun ctrlKeyCode(text: String): Int? {
        val char = text.singleOrNull()?.lowercaseChar() ?: return null
        return when (char) {
            in 'a'..'z' -> KeyEvent.KEYCODE_A + (char - 'a')
            ' ' -> KeyEvent.KEYCODE_SPACE
            else -> null
        }
    }
}
