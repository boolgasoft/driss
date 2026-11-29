package boolgasoft.driss.protocol

import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

/** The link between client and server over TCP (Wi-Fi), on the JVM: both sides use it. */
class SocketTransport(private val socket: Socket) : CommandTransport {

    private val mInput: InputStream
    private val mOutput: OutputStream

    init {
        socket.setPerformancePreferences(0, 2, 1)
        socket.tcpNoDelay = true
        socket.receiveBufferSize = 1024 * 1024
        socket.sendBufferSize = 1024 * 1024
        mInput = socket.getInputStream()
        mOutput = socket.getOutputStream()
    }

    /** The address of the other side. */
    val inetAddress: InetAddress
        get() = socket.inetAddress

    /** The port of the other side. */
    val port: Int
        get() = socket.port

    override fun read(): Int = mInput.read()

    override fun write(bytes: ByteArray) {
        mOutput.write(bytes)
        mOutput.flush()
    }

    override fun close() {
        try { socket.shutdownInput() } catch (e: Exception) {}
        try { socket.shutdownOutput() } catch (e: Exception) {}
        try { mInput.close() } catch (e: Exception) {}
        try { mOutput.close() } catch (e: Exception) {}
        try { socket.close() } catch (e: Exception) {}
    }

    companion object {
        @JvmStatic
        @Throws(java.io.IOException::class)
        fun connect(host: String, port: Int): SocketTransport {
            val lSocket = Socket()
            lSocket.connect(InetSocketAddress(host, port), 1000)
            return SocketTransport(lSocket)
        }
    }
}
