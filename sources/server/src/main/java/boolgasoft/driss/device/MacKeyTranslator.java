package boolgasoft.driss.device;

import com.sun.jna.Library;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.NativeLong;
import com.sun.jna.Pointer;
import com.sun.jna.platform.mac.CoreFoundation;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.NativeLongByReference;

/**
 * macOS: what a key produces in a layout, by UCKeyTranslate on the layout's 'uchr' data.
 *
 * The data is read on the main thread (input source services: see MacMainThread) and
 * COPIED; UCKeyTranslate then works on the copy, from any thread. The dead key state is
 * explicit: nothing to clean between two calls.
 */
final class MacKeyTranslator implements KeyTranslator {

    private interface TextInputSources extends Library {

        TextInputSources INSTANCE = Native.load("Carbon", TextInputSources.class);

        Pointer TISCopyCurrentKeyboardLayoutInputSource();

        Pointer TISGetInputSourceProperty(Pointer pSource, Pointer pKey);
    }

    private interface KeyLayout extends Library {

        KeyLayout INSTANCE = Native.load("Carbon", KeyLayout.class);

        byte LMGetKbdType();

        int UCKeyTranslate(Pointer pLayout, short pVirtualKeyCode, short pKeyAction, int pModifierKeyState,
                int pKeyboardType, int pOptions, IntByReference pDeadKeyState, NativeLong pMaxLength,
                NativeLongByReference pActualLength, char[] pChars);
    }

    /** kUCKeyActionDown */
    private static final short KEY_DOWN = 0;

    /** Carbon modifier state >> 8. */
    private static final int MOD_COMMAND = 0x01;
    private static final int MOD_SHIFT = 0x02;
    private static final int MOD_OPTION = 0x08;

    private final Memory mLayout;
    private final int mKbdType;
    private final String mId;

    private MacKeyTranslator(Memory pLayout, int pKbdType, String pId) {
        mLayout = pLayout;
        mKbdType = pKbdType;
        mId = pId;
    }

    // filled on the main thread by forActiveLayout()
    private static Memory sLayout;
    private static int sKbdType;
    private static String sId;

    /** The keyboard layout under the current input source (under an IME, its layout); null if none. */
    static synchronized MacKeyTranslator forActiveLayout() {
        String lStatus = MacMainThread.call(MacKeyTranslator::readOnMain, 5000);
        if (!"ok".equals(lStatus)) {
            System.out.println("computed keyboard map: macOS layout not read (" + lStatus + ")");
            return null;
        }
        return new MacKeyTranslator(sLayout, sKbdType, sId);
    }

    /** On the main thread only. */
    private static String readOnMain() {
        Pointer lSource = TextInputSources.INSTANCE.TISCopyCurrentKeyboardLayoutInputSource();
        if (lSource == null) {
            return "nosource";
        }
        try {
            Pointer lData = TextInputSources.INSTANCE.TISGetInputSourceProperty(lSource, constant("kTISPropertyUnicodeKeyLayoutData"));
            if (lData == null) {
                return "nolayoutdata";
            }
            CoreFoundation.CFDataRef lRef = new CoreFoundation.CFDataRef(lData);
            int lLength = CoreFoundation.INSTANCE.CFDataGetLength(lRef).intValue();
            Memory lCopy = new Memory(lLength);
            lCopy.write(0, CoreFoundation.INSTANCE.CFDataGetBytePtr(lRef).getByteArray(0, lLength), 0, lLength);
            Pointer lIdRef = TextInputSources.INSTANCE.TISGetInputSourceProperty(lSource, constant("kTISPropertyInputSourceID"));
            sId = (lIdRef == null) ? "?" : new CoreFoundation.CFStringRef(lIdRef).stringValue();
            sKbdType = KeyLayout.INSTANCE.LMGetKbdType() & 0xff;
            sLayout = lCopy;
            return "ok";
        } finally {
            CoreFoundation.INSTANCE.CFRelease(new CoreFoundation.CFTypeRef(lSource));
        }
    }

    private static Pointer constant(String pName) {
        return NativeLibrary.getInstance("Carbon").getGlobalVariableAddress(pName).getPointer(0);
    }

    @Override
    public String layoutId() {
        return mId;
    }

    @Override
    public String osName() {
        return "macos";
    }

    @Override
    public String translate(Combo pDead, Combo pKey) {
        IntByReference lState = new IntByReference(0);
        if (pDead != null) {
            if (!key(pDead, lState).isEmpty() || (lState.getValue() == 0)) {
                return NOTHING;     // not a dead key
            }
        }
        String lText = key(pKey, lState);
        if (lText.isEmpty() && (lState.getValue() != 0)) {
            return DEAD;
        }
        return lText;
    }

    /**
     * With Command, many non latin layouts give latin letters (their 'uchr' has a Command
     * table): what the key gives with Command is what a shortcut reads.
     */
    @Override
    public int[] shortcutKeys() {
        int[] lKeys = new int[26];
        for (int lKey : LETTER_KEYS) {
            String lText = key(new Combo(lKey, false, false), new IntByReference(0), MOD_COMMAND);
            if ((lText.length() == 1) && (lText.charAt(0) >= 'a') && (lText.charAt(0) <= 'z')
                    && (lKeys[lText.charAt(0) - 'a'] == 0)) {
                lKeys[lText.charAt(0) - 'a'] = lKey;
            }
        }
        return lKeys;
    }

    private String key(Combo pCombo, IntByReference pState) {
        return key(pCombo, pState, 0);
    }

    private String key(Combo pCombo, IntByReference pState, int pExtraMods) {
        int lKvk = MacKeyboard.kvkOf(pCombo.key);
        if (lKvk < 0) {
            return NOTHING;
        }
        int lMods = (pCombo.shift ? MOD_SHIFT : 0) | (pCombo.altGr ? MOD_OPTION : 0) | pExtraMods;
        char[] lBuf = new char[8];
        NativeLongByReference lLen = new NativeLongByReference();
        int lStatus = KeyLayout.INSTANCE.UCKeyTranslate(mLayout, (short) lKvk, KEY_DOWN, lMods, mKbdType,
                0, pState, new NativeLong(lBuf.length), lLen, lBuf);
        if (lStatus != 0) {
            return NOTHING;
        }
        return new String(lBuf, 0, (int) lLen.getValue().longValue());
    }
}
