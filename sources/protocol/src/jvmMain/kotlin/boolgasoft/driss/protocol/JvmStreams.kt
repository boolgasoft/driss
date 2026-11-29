package boolgasoft.driss.protocol

import java.io.InputStream
import java.io.OutputStream

/**
 * The protocol on plain Java streams, for code that holds a socket's streams itself: the
 * server's self test talks to the server as a client does.
 */
object JvmStreams {

    /** Writes one whole command (not flushed). */
    @JvmStatic
    @Throws(java.io.IOException::class)
    fun write(command: BaseCommand, output: OutputStream) {
        val lWriter = DataWriter()
        command.write(lWriter)
        output.write(lWriter.toByteArray())
    }

    /** Reads the protocol's values from [input]. */
    @JvmStatic
    fun reader(input: InputStream): DataReader = DataReader { input.read() }
}
