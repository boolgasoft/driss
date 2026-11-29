package boolgasoft.driss.protocol

import kotlin.jvm.JvmStatic

class KeyboardCommand(val modifiers: Int, val code: Int) : BaseCommand() {

    val isCtrl: Boolean
        get() = (modifiers and MOD_CTRL) != 0
    val isAlt: Boolean
        get() = (modifiers and MOD_ALT) != 0
    val isMeta: Boolean
        get() = (modifiers and MOD_META) != 0
    val isShift: Boolean
        get() = (modifiers and MOD_SHIFT) != 0

    override fun write(writer: DataWriter) {
        writer.writeByte(KEYBOARD.toInt())
        writer.writeByte(modifiers)
        writer.writeInt(code)
    }

    companion object {
        // --- Sentinels ---------------------------------------------------------
        // A negative code is a key without a character. A positive code is a Unicode
        // code point.
        //
        // One block for the client and the server (shared module): each
        // value must be mapped in the server's InputSimulator (sentinelKey(), evdev codes,
        // common to the three systems' backends).
        //
        // Numbered by families, with reserved ranges: adding a key later must not force
        // an awkward placement or a renumbering.

        // Editing and navigation
        const val BACKSPACE = -1   // delete backwards
        const val TAB = -2
        const val ENTER = -3
        const val LEFT = -4
        const val UP = -5
        const val RIGHT = -6
        const val DOWN = -7
        const val ESC = -8
        const val INSERT = -9
        const val DELETE = -10     // delete forwards
        const val HOME = -11
        const val END = -12
        const val PAGE_UP = -13
        const val PAGE_DOWN = -14
        // -15 to -19: reserved (Menu, Print Screen, Pause...)

        // Function keys -- contiguous block: F(n) = F1 - (n - 1)
        const val F1 = -20
        const val F2 = -21
        const val F3 = -22
        const val F4 = -23
        const val F5 = -24
        const val F6 = -25
        const val F7 = -26
        const val F8 = -27
        const val F9 = -28
        const val F10 = -29
        const val F11 = -30
        const val F12 = -31
        // -32 to -43: reserved (F13 to F24)

        // Writing (protocol 6)
        /** Switches the PC's input method between its latin and native modes (en / hangul). */
        const val IME_SWITCH = -44
        // -45 to -49: reserved

        // --- Modifiers (protocol 4, Shift since protocol 5) ------------------------
        // One byte of flags, sent before the code. Bits not listed here are reserved:
        // a receiver ignores them.
        const val MOD_CTRL = 0x01
        const val MOD_ALT = 0x02
        /** Windows key, Super (Linux), Command (macOS): one key, three names. */
        const val MOD_META = 0x04
        /**
         * Shift, for SPECIAL keys only (Shift + Tab, Shift + Enter, Shift + arrows): on a
         * character, Shift is in the character itself (the capital), the client never sets it.
         */
        const val MOD_SHIFT = 0x08

        /** Code of a command that carries no key: its modifiers are pressed alone. */
        const val NO_KEY = 0

        @JvmStatic
        @Throws(IOException::class)
        fun parse(reader: DataReader): KeyboardCommand =
            KeyboardCommand(reader.readUnsignedByte(), reader.readInt())
    }
}
