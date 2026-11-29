package boolgasoft.driss.device;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.NativeLong;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;

import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Linux: what a key produces in a layout, by libxkbcommon -- the layout COMPILED FROM ITS
 * NAME (fr, ara, fr+oss), not read from the X keymap: that one is wrong without a physical
 * keyboard (seen on a Raspberry Pi) and through XWayland. Same method under X11 and Wayland.
 *
 * Shift and the right Alt are PRESSED in an xkb state, as a real key press; dead keys are
 * composed by xkb_compose, with the system's language (its Compose table).
 *
 * The active layout's name: under GNOME, its input sources (the first of mru-sources) -- right
 * under X11 and Wayland; otherwise, X11's _XKB_RULES_NAMES and the active XKB group.
 */
final class XkbKeyTranslator implements KeyTranslator {

    @Structure.FieldOrder({"rules", "model", "layout", "variant", "options"})
    public static class RuleNames extends Structure {

        public String rules;
        public String model;
        public String layout;
        public String variant;
        public String options;
    }

    private interface XkbCommon extends Library {

        XkbCommon INSTANCE = Native.load("xkbcommon", XkbCommon.class);

        Pointer xkb_context_new(int pFlags);

        Pointer xkb_keymap_new_from_names(Pointer pContext, RuleNames pNames, int pFlags);

        Pointer xkb_state_new(Pointer pKeymap);

        void xkb_state_unref(Pointer pState);

        /** pDirection: 0 up, 1 down. */
        int xkb_state_update_key(Pointer pState, int pKey, int pDirection);

        int xkb_state_key_get_one_sym(Pointer pState, int pKey);

        int xkb_keysym_to_utf32(int pKeysym);

        Pointer xkb_compose_table_new_from_locale(Pointer pContext, String pLocale, int pFlags);

        Pointer xkb_compose_state_new(Pointer pTable, int pFlags);

        void xkb_compose_state_reset(Pointer pState);

        int xkb_compose_state_feed(Pointer pState, int pKeysym);

        /** 0 nothing, 1 composing, 2 composed, 3 cancelled. */
        int xkb_compose_state_get_status(Pointer pState);

        int xkb_compose_state_get_utf8(Pointer pState, byte[] pBuffer, NativeLong pSize);
    }

    /** evdev code + 8 = xkb key code. */
    private static final int EVDEV_OFFSET = 8;

    private static final int COMPOSED = 2;

    /** dead_grave .. dead_* keysyms. */
    private static final int DEAD_FIRST = 0xfe50;
    private static final int DEAD_LAST = 0xfe93;

    private final Pointer mKeymap;
    private final Pointer mCompose;
    private final String mId;

    private XkbKeyTranslator(Pointer pKeymap, Pointer pCompose, String pId) {
        mKeymap = pKeymap;
        mCompose = pCompose;
        mId = pId;
    }

    /** Compiled from rules, model, layout, variant, options (the detector's); null if not. */
    static XkbKeyTranslator forNames(String[] lNames) {
        RuleNames lRules = new RuleNames();
        lRules.rules = lNames[0];
        lRules.model = lNames[1];
        lRules.layout = lNames[2];
        lRules.variant = lNames[3];
        lRules.options = lNames[4];
        String lId = lNames[2] + (lNames[3].isEmpty() ? "" : "+" + lNames[3]);

        Pointer lContext = XkbCommon.INSTANCE.xkb_context_new(0);
        Pointer lKeymap = (lContext == null) ? null : XkbCommon.INSTANCE.xkb_keymap_new_from_names(lContext, lRules, 0);
        if (lKeymap == null) {
            System.out.println("computed keyboard map: layout " + lId + " not compiled by libxkbcommon");
            return null;
        }
        String lLocale = locale();
        Pointer lTable = XkbCommon.INSTANCE.xkb_compose_table_new_from_locale(lContext, lLocale, 0);
        Pointer lCompose = (lTable == null) ? null : XkbCommon.INSTANCE.xkb_compose_state_new(lTable, 0);
        if (lCompose == null) {
            System.out.println("computed keyboard map: no Compose table for " + lLocale + ", dead keys left out");
        }
        return new XkbKeyTranslator(lKeymap, lCompose, lId);
    }

    @Override
    public String layoutId() {
        return mId;
    }

    @Override
    public String osName() {
        return "linux";
    }

    @Override
    public String translate(Combo pDead, Combo pKey) {
        int lSym = keysym(pKey);
        if (pDead == null) {
            if (isDead(lSym)) {
                return DEAD;
            }
            return text(lSym);
        }
        int lDeadSym = keysym(pDead);
        if (!isDead(lDeadSym) || (mCompose == null) || isDead(lSym)) {
            return NOTHING;
        }
        XkbCommon.INSTANCE.xkb_compose_state_reset(mCompose);
        XkbCommon.INSTANCE.xkb_compose_state_feed(mCompose, lDeadSym);
        XkbCommon.INSTANCE.xkb_compose_state_feed(mCompose, lSym);
        if (XkbCommon.INSTANCE.xkb_compose_state_get_status(mCompose) != COMPOSED) {
            return NOTHING;
        }
        byte[] lBuf = new byte[16];
        int lLen = XkbCommon.INSTANCE.xkb_compose_state_get_utf8(mCompose, lBuf, new NativeLong(lBuf.length));
        if (lLen <= 0) {
            return NOTHING;
        }
        String lText = new String(lBuf, 0, Math.min(lLen, lBuf.length - 1), StandardCharsets.UTF_8);
        // The Compose table read is the UTF-8 one (see utf8()): on a system in another
        // encoding, its applications only receive what that encoding holds -- in Latin-9
        // (fr_FR@euro), dead keys give ê, not Ā nor a superscript 4.
        return SYSTEM_ENCODING.canEncode(lText) ? lText : NOTHING;
    }

    /** The system's own encoding (its locale's: ISO-8859-15 for fr_FR@euro, UTF-8 mostly). */
    private static final CharsetEncoder SYSTEM_ENCODING = systemEncoding();

    private static CharsetEncoder systemEncoding() {
        String lName = System.getProperty("native.encoding");
        try {
            if (lName != null) {
                return Charset.forName(lName).newEncoder();
            }
        } catch (RuntimeException e) {
            // unknown name: UTF-8, which holds everything
        }
        return StandardCharsets.UTF_8.newEncoder();
    }

    /** The key's keysym, Shift and the right Alt pressed in a fresh state as asked. */
    private int keysym(Combo pCombo) {
        Pointer lState = XkbCommon.INSTANCE.xkb_state_new(mKeymap);
        try {
            if (pCombo.shift) {
                XkbCommon.INSTANCE.xkb_state_update_key(lState, TableBuilder.SHIFT + EVDEV_OFFSET, 1);
            }
            if (pCombo.altGr) {
                XkbCommon.INSTANCE.xkb_state_update_key(lState, TableBuilder.ALTGR + EVDEV_OFFSET, 1);
            }
            return XkbCommon.INSTANCE.xkb_state_key_get_one_sym(lState, pCombo.key + EVDEV_OFFSET);
        } finally {
            XkbCommon.INSTANCE.xkb_state_unref(lState);
        }
    }

    private static boolean isDead(int pSym) {
        return (pSym >= DEAD_FIRST) && (pSym <= DEAD_LAST);
    }

    private static String text(int pSym) {
        if (pSym == 0) {
            return NOTHING;
        }
        int lCp = XkbCommon.INSTANCE.xkb_keysym_to_utf32(pSym);
        return (lCp <= 0) ? NOTHING : new String(Character.toChars(lCp));
    }

    private static String locale() {
        for (String lVar : new String[] {"LC_ALL", "LC_CTYPE", "LANG"}) {
            String lValue = System.getenv(lVar);
            if ((lValue != null) && !lValue.isEmpty()) {
                return utf8(lValue);
            }
        }
        return "C.UTF-8";
    }

    /**
     * The UTF-8 variant of a locale: libxkbcommon reads Compose files in UTF-8 only, and the
     * one of a Latin-9 locale (fr_FR@euro, seen on Raspberry Pi OS) is rejected line by line
     * -- the dead keys were lost. Same language, same sequences: fr_FR@euro -> fr_FR.UTF-8.
     */
    static String utf8(String pLocale) {
        int lEnd = pLocale.length();
        for (char lSeparator : new char[] {'.', '@'}) {
            int lAt = pLocale.indexOf(lSeparator);
            if (lAt >= 0) {
                lEnd = Math.min(lEnd, lAt);
            }
        }
        String lBase = pLocale.substring(0, lEnd);
        if (lBase.isEmpty() || lBase.equals("C") || lBase.equals("POSIX")) {
            return "C.UTF-8";
        }
        return lBase + ".UTF-8";
    }
}
