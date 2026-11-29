package boolgasoft.driss.core.keyboard

import boolgasoft.driss.protocol.CharsetCommand
import boolgasoft.driss.protocol.KeyboardStatusCommand
import kotlin.concurrent.Volatile
import kotlin.jvm.JvmStatic

/**
 * What the server says of its keyboard (protocol 3 and 6): the characters it can type, the
 * key of each, and the mode of the PC's input method. Written by the connection thread,
 * read by the screens: each field is replaced whole, never modified.
 */
class ServerKeyboard {

    @Volatile
    private var mCharset: Set<Int>? = null

    @Volatile
    private var mKeys: Map<Int, Int> = emptyMap()

    @Volatile
    private var mImeMode: Byte = CharsetCommand.IME_NONE

    /**
     * The characters the server can type, or null when unknown (not connected, or a
     * server that does not speak protocol 3): then every key shows normally.
     */
    fun getCharset(): Set<Int>? = mCharset

    /** The key of each character the server can type (evdev), empty when unknown. */
    fun getKeys(): Map<Int, Int> = mKeys

    /** The mode of the PC's input method, CharsetCommand.IME_NONE when it has none. */
    fun getImeMode(): Byte = mImeMode

    /** Forgets everything: a new connection, a new authentication. */
    fun reset() {
        mCharset = null
        mImeMode = CharsetCommand.IME_NONE
        mKeys = emptyMap()
    }

    /** The server's list of characters, with their keys. */
    fun receive(command: CharsetCommand) {
        val lCharset = HashSet<Int>()
        val lKeys = HashMap<Int, Int>()
        val lCodePoints = command.codePoints
        val lKeyCodes = command.keys
        for (lIdx in lCodePoints.indices) {
            lCharset.add(lCodePoints[lIdx])
            if (lIdx < lKeyCodes.size) {
                lKeys[lCodePoints[lIdx]] = lKeyCodes[lIdx]
            }
        }
        mImeMode = command.imeMode
        mKeys = lKeys
        mCharset = lCharset
    }

    /**
     * Whether a status of the server calls for the list of characters again (its keyboard
     * map changed). Unknown codes are ignored: the server may know more than this app.
     */
    fun needsCharset(command: KeyboardStatusCommand): Boolean =
        command.code == KeyboardStatusCommand.CODE_TABLE_CHANGED

    companion object {
        /**
         * The sign of the input method switch on the space bar: where it leads, in the
         * script it leads to -- or null when the PC has no input method with
         * modes. Only the Korean IME announces modes so far: hangul from latin, latin from
         * hangul; both while its mode is not known yet (the first switch tells it).
         */
        @JvmStatic
        fun imeSwitchSign(imeMode: Byte): String? = when (imeMode) {
            CharsetCommand.IME_LATIN -> "가"
            CharsetCommand.IME_NATIVE -> "A"
            CharsetCommand.IME_UNKNOWN -> "가/A"
            else -> null
        }
    }
}
