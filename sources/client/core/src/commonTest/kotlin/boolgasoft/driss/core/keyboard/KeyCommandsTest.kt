package boolgasoft.driss.core.keyboard

import boolgasoft.driss.protocol.CharsetCommand
import boolgasoft.driss.protocol.KeyboardCommand
import boolgasoft.driss.protocol.KeyboardStatusCommand
import boolgasoft.funcboard.KeyModifiers
import boolgasoft.funcboard.KeyboardEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The keyboard's output into the protocol, and the server's keyboard, as
 * scenarios written from the Java code they came from (ControlActivity and App, client
 * 1.10.6.6).
 */
class KeyCommandsTest {

    @Test
    fun everyKeyNameHasItsSentinel() {
        val lExpected = mapOf(
            "backspace" to -1, "tab" to -2, "enter" to -3, "left" to -4, "up" to -5,
            "right" to -6, "down" to -7, "esc" to -8, "insert" to -9, "delete" to -10,
            "home" to -11, "end" to -12, "pageUp" to -13, "pageDown" to -14, "space" to 32,
            KeyboardEngine.IME_SWITCH to -44,
            "f1" to -20, "f2" to -21, "f3" to -22, "f4" to -23, "f5" to -24, "f6" to -25,
            "f7" to -26, "f8" to -27, "f9" to -28, "f10" to -29, "f11" to -30, "f12" to -31)
        for ((lName, lSentinel) in lExpected) {
            assertEquals(lSentinel, KeyCommands.sentinelOf(lName), lName)
        }
        // keys that never reach the server, or unknown
        for (lName in listOf("shift", "ctrl", "alt", "meta", "page", "panel", "symbols", "letters", "f13")) {
            assertNull(KeyCommands.sentinelOf(lName), lName)
            assertNull(KeyCommands.special(lName, 0), lName)
        }
    }

    @Test
    fun theModifiersAreTranslatedOneByOne() {
        assertEquals(KeyboardCommand.MOD_CTRL, KeyCommands.protocolModifiers(KeyModifiers.CTRL))
        assertEquals(KeyboardCommand.MOD_ALT, KeyCommands.protocolModifiers(KeyModifiers.ALT))
        assertEquals(KeyboardCommand.MOD_META, KeyCommands.protocolModifiers(KeyModifiers.META))
        assertEquals(KeyboardCommand.MOD_SHIFT, KeyCommands.protocolModifiers(KeyModifiers.SHIFT))
        assertEquals(0, KeyCommands.protocolModifiers(0))
        assertEquals(0x0F, KeyCommands.protocolModifiers(0x0F))
        // a flag the keyboard does not define does not reach the protocol
        assertEquals(0, KeyCommands.protocolModifiers(0x10))
    }

    @Test
    fun theCommands() {
        val lChar = KeyCommands.character('c'.code, KeyModifiers.CTRL)
        assertEquals(KeyboardCommand.MOD_CTRL, lChar.modifiers)
        assertEquals('c'.code, lChar.code)
        val lTab = KeyCommands.special("tab", KeyModifiers.SHIFT)!!
        assertEquals(KeyboardCommand.MOD_SHIFT, lTab.modifiers)
        assertEquals(KeyboardCommand.TAB, lTab.code)
        val lAlone = KeyCommands.modifiersAlone(KeyModifiers.ALT or KeyModifiers.CTRL)
        assertEquals(KeyboardCommand.MOD_ALT or KeyboardCommand.MOD_CTRL, lAlone.modifiers)
        assertEquals(KeyboardCommand.NO_KEY, lAlone.code)
    }

    @Test
    fun theServerKeyboard() {
        val lServer = ServerKeyboard()
        assertNull(lServer.getCharset())
        assertTrue(lServer.getKeys().isEmpty())
        assertEquals(CharsetCommand.IME_NONE, lServer.getImeMode())

        lServer.receive(CharsetCommand(3, CharsetCommand.IME_LATIN,
            intArrayOf('a'.code, 'é'.code, 'a'.code), intArrayOf(30, 0, 31)))
        assertEquals(setOf('a'.code, 'é'.code), lServer.getCharset())
        // the same character twice: the last key wins, as in the Java map
        assertEquals(mapOf('a'.code to 31, 'é'.code to 0), lServer.getKeys())
        assertEquals(CharsetCommand.IME_LATIN, lServer.getImeMode())

        // fewer keys than characters: the characters all count, the keys known only
        lServer.receive(CharsetCommand(4, CharsetCommand.IME_NONE,
            intArrayOf('x'.code, 'y'.code), intArrayOf(45)))
        assertEquals(setOf('x'.code, 'y'.code), lServer.getCharset())
        assertEquals(mapOf('x'.code to 45), lServer.getKeys())

        lServer.reset()
        assertNull(lServer.getCharset())
        assertTrue(lServer.getKeys().isEmpty())
        assertEquals(CharsetCommand.IME_NONE, lServer.getImeMode())
    }

    @Test
    fun aChangedMapCallsForTheCharactersAgain() {
        val lServer = ServerKeyboard()
        assertTrue(lServer.needsCharset(KeyboardStatusCommand(KeyboardStatusCommand.CODE_TABLE_CHANGED, 0)))
        assertFalse(lServer.needsCharset(KeyboardStatusCommand(5, 0)))
    }

    @Test
    fun theSignOfTheInputMethodSwitch() {
        assertEquals("가", ServerKeyboard.imeSwitchSign(CharsetCommand.IME_LATIN))
        assertEquals("A", ServerKeyboard.imeSwitchSign(CharsetCommand.IME_NATIVE))
        assertEquals("가/A", ServerKeyboard.imeSwitchSign(CharsetCommand.IME_UNKNOWN))
        assertNull(ServerKeyboard.imeSwitchSign(CharsetCommand.IME_NONE))
        assertNull(ServerKeyboard.imeSwitchSign(9))
    }
}
