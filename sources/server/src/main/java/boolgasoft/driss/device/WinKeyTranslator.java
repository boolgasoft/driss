package boolgasoft.driss.device;

import boolgasoft.driss.device.uinput.UInputEventCode;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;

/**
 * Windows: what a key produces in a layout, by ToUnicodeEx. The evdev codes of the character
 * block are the PC scancodes.
 *
 * A dead key stays armed in this thread's keyboard state between two calls: emptied by
 * Space before each translation.
 */
final class WinKeyTranslator implements KeyTranslator {

    private static final int MAPVK_VSC_TO_VK = 1;
    private static final int MAPVK_VSC_TO_VK_EX = 3;
    private static final int VK_SHIFT = 0x10;
    private static final int VK_CONTROL = 0x11;
    private static final int VK_MENU = 0x12;
    private static final int VK_LSHIFT = 0xA0;
    private static final int VK_LCONTROL = 0xA2;
    private static final int VK_RMENU = 0xA5;

    private final WinDef.HKL mHkl;

    private WinKeyTranslator(WinDef.HKL pHkl) {
        mHkl = pHkl;
    }

    /**
     * A layout by its id (the HKL in hex, as layoutId() writes it): computed without being
     * active -- ToUnicodeEx takes the HKL.
     */
    static WinKeyTranslator forLayout(String pId) {
        // the HKL is a handle: its 32 bits, sign-extended as Windows does on 64 bits
        long lValue = (int) Long.parseLong(pId, 16);
        return new WinKeyTranslator(new WinDef.HKL(new Pointer(lValue)));
    }

    @Override
    public String layoutId() {
        return String.format("%08x", Pointer.nativeValue(mHkl.getPointer()) & 0xffffffffL);
    }

    @Override
    public String osName() {
        return "windows";
    }

    /**
     * Shortcuts go by virtual key, not by character: the VK of a key is 'A'..'Z' in every
     * layout, Arabic included (Ctrl + the key of ؤ is Ctrl + C).
     */
    @Override
    public int[] shortcutKeys() {
        int[] lKeys = new int[26];
        for (int lKey : LETTER_KEYS) {
            int lVk = User32.INSTANCE.MapVirtualKeyEx(lKey, MAPVK_VSC_TO_VK, mHkl);
            if ((lVk >= 'A') && (lVk <= 'Z') && (lKeys[lVk - 'A'] == 0)) {
                lKeys[lVk - 'A'] = lKey;
            }
        }
        return lKeys;
    }

    /**
     * The dead key state ToUnicodeEx arms is SHARED with the foreground application -- the
     * known trouble of programs calling it in the background. Emptied before AND after each
     * translation: left armed (a dead key followed by a key producing nothing), the user's
     * next dead key came out doubled ("¨¨e" for ë, the first time after the server started).
     */
    @Override
    public String translate(Combo pDead, Combo pKey) {
        clearDead();
        try {
            if (pDead != null) {
                if (toUnicode(pDead) >= 0) {
                    return NOTHING;     // not a dead key in this state
                }
            }
            char[] lBuf = new char[8];
            int lCount = toUnicode(pKey, lBuf);
            if (lCount < 0) {
                return DEAD;
            }
            return new String(lBuf, 0, lCount);
        } finally {
            clearDead();
        }
    }

    private int toUnicode(Combo pCombo) {
        return toUnicode(pCombo, new char[8]);
    }

    /** ToUnicodeEx's count: characters written, -1 for a dead key, 0 for nothing. */
    private int toUnicode(Combo pCombo, char[] pBuf) {
        int lVk = User32.INSTANCE.MapVirtualKeyEx(pCombo.key, MAPVK_VSC_TO_VK_EX, mHkl);
        if (lVk == 0) {
            return 0;
        }
        byte[] lState = new byte[256];
        if (pCombo.shift) {
            lState[VK_SHIFT] = lState[VK_LSHIFT] = (byte) 0x80;
        }
        if (pCombo.altGr) {
            // AltGr = left Ctrl + right Alt, as Windows produces it itself
            lState[VK_CONTROL] = lState[VK_LCONTROL] = (byte) 0x80;
            lState[VK_MENU] = lState[VK_RMENU] = (byte) 0x80;
        }
        int lCount = User32.INSTANCE.ToUnicodeEx(lVk, pCombo.key, lState, pBuf, pBuf.length, 0, mHkl);
        return Math.min(lCount, pBuf.length);
    }

    /** A dead key left armed is emptied by Space (which then gives its own character). */
    private void clearDead() {
        Combo lSpace = new Combo(UInputEventCode.KEY_SPACE, false, false);
        for (int i = 0; i < 3; i++) {
            if (toUnicode(lSpace) >= 0) {
                return;
            }
        }
    }
}
