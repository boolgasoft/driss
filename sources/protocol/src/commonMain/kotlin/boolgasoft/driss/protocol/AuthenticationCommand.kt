package boolgasoft.driss.protocol

import kotlin.jvm.JvmStatic

/**
 * First message of a connection, client to server.
 *
 * FROZEN FORMAT: this is the only message a peer must read before knowing which
 * protocol the other one speaks. Never change it; anything new goes into a command
 * that depends on the negotiated protocol.
 */
class AuthenticationCommand(
    val clientVersion: ProgramVersion,
    val password: String,
) : BaseCommand() {

    @Throws(IOException::class)
    override fun write(writer: DataWriter) {
        writer.writeByte(AUTHENTICATION.toInt())
        clientVersion.write(writer)
        writer.writeUTF(password)
    }

    companion object {
        @JvmStatic
        @Throws(IOException::class)
        fun parse(reader: DataReader): AuthenticationCommand =
            AuthenticationCommand(ProgramVersion.parse(reader), reader.readUTF())
    }
}
