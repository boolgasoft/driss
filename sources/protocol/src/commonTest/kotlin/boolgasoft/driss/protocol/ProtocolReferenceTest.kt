package boolgasoft.driss.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * The bytes below were written by the Java protocol (client 1.10.6.6) before it
 * moved to Kotlin. The server still reads and writes them in Java: every command must give
 * exactly these bytes, and read them back.
 */
class ProtocolReferenceTest {

    private val mClient = ProgramVersion(1, 10, 6, 6)
    private val mServer = ProgramVersion(1, 12, 6, 6)

    private fun references(): List<Pair<BaseCommand, String>> {
        val lList = mutableListOf<Pair<BaseCommand, String>>(
            AuthenticationCommand(mClient, "azerty") to
                    "00000000010000000a00000006000000060006617a65727479",
            AuthenticationCommand(mClient, "") to
                    "00000000010000000a00000006000000060000",
            // é: 2 bytes, €: 3 bytes, the emoji: two halves of 3 bytes each, NUL: 2 bytes
            AuthenticationCommand(mClient, "pé€😀\u0000x") to
                    "00000000010000000a0000000600000006000f70c3a9e282aceda0bdedb880c08078",
            AuthenticationCommandResponse(AuthenticationCommandResponse.STATUS_OK, mServer, 6,
                AuthenticationCommandResponse.PLATFORM_WINDOWS) to
                    "0100000000010000000c00000006000000060000000601",
            AuthenticationCommandResponse(AuthenticationCommandResponse.STATUS_BAD_PASSWORD,
                mServer, 6, AuthenticationCommandResponse.PLATFORM_MACINTOSH) to
                    "0101000000010000000c00000006000000060000000602",
            AuthenticationCommandResponse(AuthenticationCommandResponse.STATUS_INCOMPATIBLE,
                ProgramVersion(2, 0, 7, 9), 0, AuthenticationCommandResponse.PLATFORM_LINUX) to
                    "0102000000020000000000000007000000090000000003",
            MouseMoveCommand(0, 0) to "050000000000000000",
            MouseMoveCommand(-5, 12) to "05fffffffb0000000c",
            MouseMoveCommand(Int.MIN_VALUE, Int.MAX_VALUE) to "05800000007fffffff",
            MouseWheelCommand(-3) to "06fd00",
            MouseWheelCommand(127, KeyboardCommand.MOD_CTRL) to "067f01",
            MouseButtonCommand(MouseButtonCommand.BUTTON_LEFT, MouseButtonCommand.STATE_CLICK,
                KeyboardCommand.MOD_CTRL or KeyboardCommand.MOD_SHIFT) to "0a000209",
            KeyboardCommand(0, 'a'.code) to "0f0000000061",
            KeyboardCommand(KeyboardCommand.MOD_CTRL, 'c'.code) to "0f0100000063",
            KeyboardCommand(0, KeyboardCommand.BACKSPACE) to "0f00ffffffff",
            KeyboardCommand(KeyboardCommand.MOD_SHIFT, KeyboardCommand.TAB) to "0f08fffffffe",
            KeyboardCommand(0, 0x1F600) to "0f000001f600",
            KeyboardCommand(KeyboardCommand.MOD_ALT or KeyboardCommand.MOD_META,
                KeyboardCommand.F12) to "0f06ffffffe1",
            KeyboardCommand(KeyboardCommand.MOD_CTRL or KeyboardCommand.MOD_ALT,
                KeyboardCommand.NO_KEY) to "0f0300000000",
            KeyboardCommand(0, KeyboardCommand.IME_SWITCH) to "0f00ffffffd4",
            ServerUIVisibilityCommand(true) to "1401",
            ServerUIVisibilityCommand(false) to "1400",
            CharsetRequestCommand() to "19",
            CharsetCommand(7, CharsetCommand.IME_NATIVE, intArrayOf(0x61, 0xE9, 0x1F600),
                intArrayOf(30, 0, 65535)) to
                    "1a00000007020000000300000061001e000000e900000001f600ffff",
            CharsetCommand(0, CharsetCommand.IME_NONE, IntArray(0), IntArray(0)) to
                    "1a000000000000000000",
            KeyboardStatusCommand(KeyboardStatusCommand.CODE_TABLE_CHANGED, 0) to "1b0000000000",
            KeyboardStatusCommand(5, -1) to "1b05ffffffff",
        )
        // every button in every state, as the Java generator wrote them
        for (lButton in 0..2) {
            for (lState in 0..3) {
                lList.add(MouseButtonCommand(lButton.toByte(), lState.toByte()) to
                        "0a0${lButton}0${lState}00")
            }
        }
        return lList
    }

    private fun hex(pBytes: ByteArray): String =
        pBytes.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    private fun bytes(pHex: String): ByteArray =
        ByteArray(pHex.length / 2) { pHex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    private fun reader(pBytes: ByteArray): DataReader {
        var lPos = 0
        return DataReader { if (lPos < pBytes.size) pBytes[lPos++].toInt() and 0xFF else -1 }
    }

    private fun written(pCommand: BaseCommand): String {
        val lWriter = DataWriter()
        pCommand.write(lWriter)
        return hex(lWriter.toByteArray())
    }

    @Test
    fun writesTheJavaBytes() {
        for ((lCommand, lHex) in references()) {
            assertEquals(lHex, written(lCommand), lCommand::class.simpleName)
        }
    }

    @Test
    fun readsTheJavaBytesBack() {
        for ((lCommand, lHex) in references()) {
            val lReader = reader(bytes(lHex))
            val lRead = BaseCommand.parse(lReader)!!
            assertEquals(lCommand::class, lRead::class)
            assertEquals(lHex, written(lRead), lCommand::class.simpleName)
            // nothing left over: the command used exactly its bytes
            assertNull(BaseCommand.parse(lReader))
        }
    }

    @Test
    fun readsThePasswordBack() {
        val lPassword = "pé€😀\u0000x"
        val lRead = BaseCommand.parse(reader(bytes(written(AuthenticationCommand(mClient, lPassword)))))
        assertEquals(lPassword, (lRead as AuthenticationCommand).password)
    }

    @Test
    fun endOfStreamBeforeACommandIsNull() {
        assertNull(BaseCommand.parse(reader(ByteArray(0))))
    }

    @Test
    fun endOfStreamInsideACommandFails() {
        assertFailsWith<EndOfStreamException> { BaseCommand.parse(reader(bytes("0f0000"))) }
    }

    @Test
    fun unknownCommandFails() {
        assertFailsWith<ProtocolException> { BaseCommand.parse(reader(bytes("63"))) }
    }

    @Test
    fun negotiatesTheProtocol() {
        assertEquals(6, mClient.negotiate(mServer))
        assertEquals(0, mClient.negotiate(ProgramVersion(2, 0, 7, 9)))
        assertEquals("1.10.6.6 (protocol 6, compatible 6 to 6)", mClient.describe())
    }
}
