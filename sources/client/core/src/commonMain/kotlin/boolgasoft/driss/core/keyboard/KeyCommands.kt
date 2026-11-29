package boolgasoft.driss.core.keyboard

import boolgasoft.driss.protocol.KeyboardCommand
import boolgasoft.funcboard.KeyModifiers
import boolgasoft.funcboard.KeyboardEngine
import kotlin.jvm.JvmStatic

/**
 * The keyboard's output turned into the protocol: the keyboard knows nothing of
 * the protocol, it emits key names and its own modifier flags; the translation is done
 * HERE. That is what lets it be reused or tested without a server.
 */
object KeyCommands {

    /** A character, with its modifiers. */
    @JvmStatic
    fun character(codePoint: Int, keyboardModifiers: Int): KeyboardCommand =
        KeyboardCommand(protocolModifiers(keyboardModifiers), codePoint)

    /** A special key, or null when the protocol has no sentinel for it. */
    @JvmStatic
    fun special(keyName: String, keyboardModifiers: Int): KeyboardCommand? {
        val lSentinel = sentinelOf(keyName) ?: return null
        return KeyboardCommand(protocolModifiers(keyboardModifiers), lSentinel)
    }

    /** Modifiers pressed alone, with no key. */
    @JvmStatic
    fun modifiersAlone(keyboardModifiers: Int): KeyboardCommand =
        KeyboardCommand(protocolModifiers(keyboardModifiers), KeyboardCommand.NO_KEY)

    /** The keyboard's flags as the protocol's: the same keys, one by one. */
    @JvmStatic
    fun protocolModifiers(keyboardModifiers: Int): Int =
        (if (keyboardModifiers and KeyModifiers.CTRL != 0) KeyboardCommand.MOD_CTRL else 0) or
                (if (keyboardModifiers and KeyModifiers.ALT != 0) KeyboardCommand.MOD_ALT else 0) or
                (if (keyboardModifiers and KeyModifiers.META != 0) KeyboardCommand.MOD_META else 0) or
                (if (keyboardModifiers and KeyModifiers.SHIFT != 0) KeyboardCommand.MOD_SHIFT else 0)

    /** The protocol's sentinel of a key name of the layout files, or null if it has none. */
    @JvmStatic
    fun sentinelOf(keyName: String): Int? = when (keyName) {
        "backspace" -> KeyboardCommand.BACKSPACE
        "tab" -> KeyboardCommand.TAB
        "enter" -> KeyboardCommand.ENTER
        "left" -> KeyboardCommand.LEFT
        "up" -> KeyboardCommand.UP
        "right" -> KeyboardCommand.RIGHT
        "down" -> KeyboardCommand.DOWN
        "esc" -> KeyboardCommand.ESC
        "insert" -> KeyboardCommand.INSERT
        "delete" -> KeyboardCommand.DELETE
        "home" -> KeyboardCommand.HOME
        "end" -> KeyboardCommand.END
        "pageUp" -> KeyboardCommand.PAGE_UP
        "pageDown" -> KeyboardCommand.PAGE_DOWN
        "space" -> ' '.code
        KeyboardEngine.IME_SWITCH -> KeyboardCommand.IME_SWITCH
        "f1" -> KeyboardCommand.F1
        "f2" -> KeyboardCommand.F2
        "f3" -> KeyboardCommand.F3
        "f4" -> KeyboardCommand.F4
        "f5" -> KeyboardCommand.F5
        "f6" -> KeyboardCommand.F6
        "f7" -> KeyboardCommand.F7
        "f8" -> KeyboardCommand.F8
        "f9" -> KeyboardCommand.F9
        "f10" -> KeyboardCommand.F10
        "f11" -> KeyboardCommand.F11
        "f12" -> KeyboardCommand.F12
        else -> null
    }
}
