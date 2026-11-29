package boolgasoft.driss.protocol

/**
 * The link to the server, under the commands: a socket on the JVM (SocketTransport),
 * something else elsewhere.
 */
interface CommandTransport : ByteSource {
    /** Writes the bytes of one whole command at once. */
    @Throws(IOException::class)
    fun write(bytes: ByteArray)

    /** Closes the link; never fails. */
    fun close()
}

/**
 * Once the connection is established, it is bidirectional.
 * So, the server can send commands even if the client has not previously requested it.
 */
class CommandConnection(
    /** The link under the commands: the server reads the client's address there. */
    val transport: CommandTransport,
) {

    private val mReader = DataReader(transport)

    /** Blocks until a command arrives; null when the connection is lost. */
    @Throws(IOException::class)
    fun read(): BaseCommand? = BaseCommand.parse(mReader)

    @Throws(IOException::class)
    fun write(command: BaseCommand) {
        val lWriter = DataWriter()
        command.write(lWriter)
        transport.write(lWriter.toByteArray())
    }

    fun close() = transport.close()

    companion object {
        const val DEFAULT_PORT = 64788
        const val DEFAULT_PASSWORD = "azerty"
    }
}

/** Used by the client only: who receives the commands coming from the server. */
fun interface ICommandReceiver {
    fun receiveCommand(command: BaseCommand)
}
