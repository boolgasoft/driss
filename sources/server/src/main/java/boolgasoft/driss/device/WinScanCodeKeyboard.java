package boolgasoft.driss.device;

import boolgasoft.driss.device.uinput.UInputEventCode;

import com.sun.jna.platform.win32.BaseTSD;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;

import java.util.HashMap;
import java.util.Map;

/**
 * Windows keyboard by scancodes: SendInput with KEYEVENTF_SCANCODE, through JNA.
 *
 * A real keyboard sends physical POSITIONS, never characters: the active Windows layout
 * decides which character comes out. java.awt.Robot, on the other hand, names the
 * punctuation keys by a "character" code (VK_OPEN_BRACKET = "the key that gives [") that
 * Java works out from the active layout: in Arabic, no key gives [, and Robot no longer
 * knew which key to press (8 Arabic letters impossible). By scancodes, every physical key
 * can be reached, and AltGr is the real right Alt, as on a keyboard.
 *
 * The codes received are evdev's (UInputEventCode), those of the uinput backend: on the
 * main block (1 to 88) they are IDENTICAL to the PC scancodes of set 1 (Esc = 1,
 * A = 30 = 0x1E, F12 = 88 = 0x58). Linux and Windows thus share the same code space, the
 * same key list for the auto configuration and the same handling of sequences; only the
 * "extended" keys (E0 prefix) are translated.
 */
public final class WinScanCodeKeyboard {

    private static final int KEYEVENTF_EXTENDEDKEY = 0x0001;
    private static final int KEYEVENTF_KEYUP = 0x0002;
    private static final int KEYEVENTF_SCANCODE = 0x0008;

    /** Mark of an extended key in the translated code: 0xE000 | scancode. */
    private static final int EXTENDED = 0xE000;

    /** evdev keys outside the main block: extended scancode (E0 xx). */
    private static final Map<Integer, Integer> EXTENDED_KEYS = new HashMap<>();
    static {
        EXTENDED_KEYS.put(UInputEventCode.KEY_KPENTER, EXTENDED | 0x1C);
        EXTENDED_KEYS.put(UInputEventCode.KEY_RIGHTCTRL, EXTENDED | 0x1D);
        EXTENDED_KEYS.put(UInputEventCode.KEY_KPSLASH, EXTENDED | 0x35);
        EXTENDED_KEYS.put(UInputEventCode.KEY_SYSRQ, EXTENDED | 0x37);
        EXTENDED_KEYS.put(UInputEventCode.KEY_RIGHTALT, EXTENDED | 0x38);   // AltGr
        EXTENDED_KEYS.put(UInputEventCode.KEY_HOME, EXTENDED | 0x47);
        EXTENDED_KEYS.put(UInputEventCode.KEY_UP, EXTENDED | 0x48);
        EXTENDED_KEYS.put(UInputEventCode.KEY_PAGEUP, EXTENDED | 0x49);
        EXTENDED_KEYS.put(UInputEventCode.KEY_LEFT, EXTENDED | 0x4B);
        EXTENDED_KEYS.put(UInputEventCode.KEY_RIGHT, EXTENDED | 0x4D);
        EXTENDED_KEYS.put(UInputEventCode.KEY_END, EXTENDED | 0x4F);
        EXTENDED_KEYS.put(UInputEventCode.KEY_DOWN, EXTENDED | 0x50);
        EXTENDED_KEYS.put(UInputEventCode.KEY_PAGEDOWN, EXTENDED | 0x51);
        EXTENDED_KEYS.put(UInputEventCode.KEY_INSERT, EXTENDED | 0x52);
        EXTENDED_KEYS.put(UInputEventCode.KEY_DELETE, EXTENDED | 0x53);
        EXTENDED_KEYS.put(UInputEventCode.KEY_LEFTMETA, EXTENDED | 0x5B);
        EXTENDED_KEYS.put(UInputEventCode.KEY_RIGHTMETA, EXTENDED | 0x5C);
        EXTENDED_KEYS.put(UInputEventCode.KEY_COMPOSE, EXTENDED | 0x5D);
    }

    /** Numeric keypad for the Alt + code input: KP0 to KP9, not extended. */
    private static final int[] KEYPAD_DIGITS = {
        UInputEventCode.KEY_KP0, UInputEventCode.KEY_KP1, UInputEventCode.KEY_KP2,
        UInputEventCode.KEY_KP3, UInputEventCode.KEY_KP4, UInputEventCode.KEY_KP5,
        UInputEventCode.KEY_KP6, UInputEventCode.KEY_KP7, UInputEventCode.KEY_KP8,
        UInputEventCode.KEY_KP9
    };

    /**
     * Loads JNA and checks that User32 answers. Throws (or a linkage error if JNA is
     * missing): the caller says so in the log, there is no other keyboard.
     */
    public WinScanCodeKeyboard() {
        User32.INSTANCE.GetKeyboardLayout(0);
    }

    public void keyDown(int pCode) {
        send(pCode, false);
    }

    public void keyUp(int pCode) {
        send(pCode, true);
    }

    /**
     * Fallback for a character missing from the map: Alt held + decimal code on the
     * numeric keypad. Coverage limited to the Windows code page, but it is a sequence of
     * real keys.
     */
    public void keyPressUnicode(int pCodePoint) {
        keyDown(UInputEventCode.KEY_LEFTALT);
        for (char lDigit : Integer.toString(pCodePoint).toCharArray()) {
            int lKey = KEYPAD_DIGITS[lDigit - '0'];
            keyDown(lKey);
            keyUp(lKey);
        }
        keyUp(UInputEventCode.KEY_LEFTALT);
    }

    /** SendInput refused the last key: the next refusals are not logged. */
    private boolean mRefusing;

    /** The scancode of an evdev code: the same on the main block, E0 xx otherwise. */
    static int toScanCode(int pEvdevCode) {
        Integer lExtended = EXTENDED_KEYS.get(pEvdevCode);
        if (lExtended != null) {
            return lExtended;
        }
        if (pEvdevCode >= 1 && pEvdevCode <= 88) {
            return pEvdevCode;
        }
        return -1;
    }

    private void send(int pEvdevCode, boolean pUp) {
        // Before a press only, never before a release (see WinSendInputMouse.mButtonsDown).
        if (!pUp) {
            WinForeground.ensure();
        }
        int lScanCode = toScanCode(pEvdevCode);
        if (lScanCode < 0) {
            // not the code: it tells which key was typed (see LogFile)
            System.out.println("a key of the keyboard map has no scancode");
            return;
        }

        int lFlags = KEYEVENTF_SCANCODE;
        if ((lScanCode & EXTENDED) == EXTENDED) {
            lFlags |= KEYEVENTF_EXTENDEDKEY;
        }
        if (pUp) {
            lFlags |= KEYEVENTF_KEYUP;
        }
        sendInput(0, lScanCode & 0xFF, lFlags);
    }

    /**
     * A key by its VIRTUAL code, not its position: only for a key no scancode reaches
     * reliably -- VK_HANGUL, the IME switch of a Korean keyboard.
     */
    public void keyPressVirtual(int pVk) {
        WinForeground.ensure();
        sendInput(pVk, 0, 0);
        sendInput(pVk, 0, KEYEVENTF_KEYUP);
    }

    private void sendInput(int pVk, int pScan, int pFlags) {
        WinUser.INPUT lInput = new WinUser.INPUT();
        lInput.type = new WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD);
        lInput.input.setType("ki");
        lInput.input.ki.wVk = new WinDef.WORD(pVk);
        lInput.input.ki.wScan = new WinDef.WORD(pScan);
        lInput.input.ki.dwFlags = new WinDef.DWORD(pFlags);
        lInput.input.ki.time = new WinDef.DWORD(0);
        lInput.input.ki.dwExtraInfo = new BaseTSD.ULONG_PTR(0);

        WinDef.DWORD lSent = User32.INSTANCE.SendInput(new WinDef.DWORD(1),
                (WinUser.INPUT[]) lInput.toArray(1), lInput.size());
        if (lSent.intValue() != 1) {
            // Typically: the foreground window runs as administrator (UIPI), or it is a
            // secure desktop (lock screen, UAC). Logged once per series of refusals, and
            // without the scancode: it tells which key was typed (see LogFile).
            if (!mRefusing) {
                mRefusing = true;
                System.out.println("SendInput (keyboard) refused, error "
                        + Kernel32.INSTANCE.GetLastError()
                        + "; further refusals are not logged until a key goes through");
            }
        } else {
            mRefusing = false;
        }
    }
}
