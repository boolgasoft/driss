package boolgasoft.driss.protocol

import kotlin.jvm.JvmStatic
import kotlin.math.max
import kotlin.math.min

/**
 * Version of a DRISS program, displayed and exchanged as
 * `release.build.protocolMin.protocolMax`, e.g. 7.3.1.2.
 *
 * Release, then build, tell which version is the most recent (the release never goes
 * back to zero). The protocol range tells which peers it can talk to: client and server
 * each have their own release and build, only the protocol range must overlap.
 * The four numbers are set by hand.
 *
 * Shared by the client and the server (protocol module).
 */
class ProgramVersion(
    val release: Int,
    val build: Int,
    val protocolMin: Int,
    val protocolMax: Int,
) {

    /** The highest protocol both sides speak, or 0 when their ranges do not overlap. */
    fun negotiate(other: ProgramVersion): Int {
        val lMax = min(protocolMax, other.protocolMax)
        val lMin = max(protocolMin, other.protocolMin)

        return if (lMax >= lMin) lMax else 0
    }

    fun write(writer: DataWriter) {
        writer.writeInt(release)
        writer.writeInt(build)
        writer.writeInt(protocolMin)
        writer.writeInt(protocolMax)
    }

    /** "7.3.1.2" */
    override fun toString(): String = "$release.$build.$protocolMin.$protocolMax"

    /** "7.3.1.2 (protocol 2, compatible 1 to 2)" */
    fun describe(): String =
        "${toString()} (protocol $protocolMax, compatible $protocolMin to $protocolMax)"

    companion object {
        @JvmStatic
        @Throws(IOException::class)
        fun parse(reader: DataReader): ProgramVersion =
            ProgramVersion(reader.readInt(), reader.readInt(), reader.readInt(), reader.readInt())
    }
}
