package boolgasoft.driss.protocol

/**
 * An input/output failure. Common code has no IOException: on the JVM it IS
 * java.io.IOException, so that the Java code catching it keeps working.
 */
expect open class IOException(message: String?) : Exception

/** The bytes received do not form a valid command. */
class ProtocolException(message: String) : IOException(message)

/** The stream ended in the middle of a command (or before one: see BaseCommand.parse). */
class EndOfStreamException : IOException("End of stream")
