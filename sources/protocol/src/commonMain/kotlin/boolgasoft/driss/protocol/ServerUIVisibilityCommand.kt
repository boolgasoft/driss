package boolgasoft.driss.protocol

import kotlin.jvm.JvmStatic

class ServerUIVisibilityCommand(val visibility: Boolean) : BaseCommand() {

    override fun write(writer: DataWriter) {
        writer.writeByte(SERVER_UI_VISIBILITY.toInt())
        writer.writeBoolean(visibility)
    }

    companion object {
        @JvmStatic
        @Throws(IOException::class)
        fun parse(reader: DataReader): ServerUIVisibilityCommand =
            ServerUIVisibilityCommand(reader.readBoolean())
    }
}
