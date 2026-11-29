package boolgasoft.driss.protocol

import kotlin.jvm.JvmOverloads
import kotlin.jvm.JvmStatic

class MouseMoveCommand(val x: Int, val y: Int) : BaseCommand() {

    override fun write(writer: DataWriter) {
        writer.writeByte(MOUSE_MOVE.toInt())
        writer.writeInt(x)
        writer.writeInt(y)
    }

    companion object {
        @JvmStatic
        @Throws(IOException::class)
        fun parse(reader: DataReader): MouseMoveCommand =
            MouseMoveCommand(reader.readInt(), reader.readInt())
    }
}

class MouseWheelCommand @JvmOverloads constructor(
    val amount: Byte,
    /** Modifiers held around the wheel (protocol 5): Ctrl + wheel zooms. */
    val modifiers: Int = 0,
) : BaseCommand() {

    override fun write(writer: DataWriter) {
        writer.writeByte(MOUSE_WHEEL.toInt())
        writer.writeByte(amount.toInt())
        writer.writeByte(modifiers)
    }

    companion object {
        @JvmStatic
        @Throws(IOException::class)
        fun parse(reader: DataReader): MouseWheelCommand =
            MouseWheelCommand(reader.readByte(), reader.readUnsignedByte())
    }
}

class MouseButtonCommand @JvmOverloads constructor(
    val button: Byte,
    val state: Byte,
    /**
     * Modifiers held around the click (protocol 5), same flags as KeyboardCommand:
     * Ctrl + click, Shift + click. Applied to clicks and double clicks only; ignored on
     * DOWN / UP (drag and drop: when would Ctrl be released?).
     */
    val modifiers: Int = 0,
) : BaseCommand() {

    override fun write(writer: DataWriter) {
        writer.writeByte(MOUSE_BUTTON.toInt())
        writer.writeByte(button.toInt())
        writer.writeByte(state.toInt())
        writer.writeByte(modifiers)
    }

    companion object {
        const val BUTTON_LEFT: Byte = 0
        const val BUTTON_RIGHT: Byte = 1
        const val BUTTON_MIDDLE: Byte = 2

        const val STATE_DOWN: Byte = 0
        const val STATE_UP: Byte = 1
        const val STATE_CLICK: Byte = 2
        const val STATE_DBLCLICK: Byte = 3

        @JvmStatic
        @Throws(IOException::class)
        fun parse(reader: DataReader): MouseButtonCommand =
            MouseButtonCommand(reader.readByte(), reader.readByte(), reader.readUnsignedByte())
    }
}
