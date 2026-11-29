package boolgasoft.driss.protocol

import kotlin.jvm.JvmStatic

/**
 * Client to server: "which characters can you type?". Answered by [CharsetCommand].
 * Protocol 3 and above.
 */
class CharsetRequestCommand : BaseCommand() {

    override fun write(writer: DataWriter) {
        writer.writeByte(CHARSET_REQUEST.toInt())
    }

    companion object {
        @JvmStatic
        fun parse(@Suppress("UNUSED_PARAMETER") reader: DataReader): CharsetRequestCommand =
            CharsetRequestCommand()
    }
}

/**
 * Server to client, in answer to [CharsetRequestCommand]: the characters the server
 * can type (those of its keyboard map), and the generation of that map. Special keys
 * (Enter, Esc, F1...) are not listed: they are always available. Protocol 3 and above.
 *
 * Protocol 6: each character comes with its key (evdev code of the key without its
 * modifiers, 0 when it takes several keys), and the map says the mode of the PC's input
 * method -- the client offers the IME switch when there is one.
 */
class CharsetCommand(
    val generation: Int,
    val imeMode: Byte,
    val codePoints: IntArray,
    /** The key of each character of [codePoints], same order; 0 if several keys. */
    val keys: IntArray,
) : BaseCommand() {

    override fun write(writer: DataWriter) {
        writer.writeByte(CHARSET.toInt())
        writer.writeInt(generation)
        writer.writeByte(imeMode.toInt())
        writer.writeInt(codePoints.size)
        for (lIdx in codePoints.indices) {
            writer.writeInt(codePoints[lIdx])
            writer.writeShort(keys[lIdx])
        }
    }

    companion object {
        /** A keyboard map holds a few hundred characters: anything far above is corrupt. */
        private const val MAX_COUNT = 65536

        /** No input method with modes: no IME switch. */
        const val IME_NONE: Byte = 0
        /** An input method in its latin mode (Korean: en). */
        const val IME_LATIN: Byte = 1
        /** An input method in its native mode (Korean: hangul). */
        const val IME_NATIVE: Byte = 2
        /**
         * An input method with modes, its mode not known yet (IBus tells it at the first
         * switch): the client offers the switch anyway, the first one makes it known.
         */
        const val IME_UNKNOWN: Byte = 3

        @JvmStatic
        @Throws(IOException::class)
        fun parse(reader: DataReader): CharsetCommand {
            val lGeneration = reader.readInt()
            val lImeMode = reader.readByte()
            val lCount = reader.readInt()
            if (lCount < 0 || lCount > MAX_COUNT) {
                throw ProtocolException("Bad character count")
            }
            val lCodePoints = IntArray(lCount)
            val lKeys = IntArray(lCount)
            for (lIdx in 0 until lCount) {
                lCodePoints[lIdx] = reader.readInt()
                lKeys[lIdx] = reader.readUnsignedShort()
            }
            return CharsetCommand(lGeneration, lImeMode, lCodePoints, lKeys)
        }
    }
}

/**
 * Server to client, ONLY in answer to a keystroke, and only when there is something to
 * say: the server never speaks first. A code and an optional parameter (0 otherwise).
 *
 * The client IGNORES a code it does not know: new codes can be added without changing
 * the protocol version. Protocol 3 and above.
 */
class KeyboardStatusCommand(val code: Byte, val param: Int) : BaseCommand() {

    override fun write(writer: DataWriter) {
        writer.writeByte(KEYBOARD_STATUS.toInt())
        writer.writeByte(code.toInt())
        writer.writeInt(param)
    }

    companion object {
        /** The keyboard map changed since the last character list: ask for it again. */
        const val CODE_TABLE_CHANGED: Byte = 0

        @JvmStatic
        @Throws(IOException::class)
        fun parse(reader: DataReader): KeyboardStatusCommand =
            KeyboardStatusCommand(reader.readByte(), reader.readInt())
    }
}
