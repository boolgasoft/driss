package boolgasoft.driss.device;

import boolgasoft.driss.device.uinput.UInputEventCode;
import boolgasoft.driss.tools.Environnment;

import java.util.HashMap;
import java.util.Map;

/**
 * The keyboard map of each layout, computed on the first keystroke in that layout, then
 * kept: no system call at the next keystrokes (under Windows, computing touches the dead
 * key state shared with the foreground application).
 *
 * The map is asked of the system (KeyTranslator). Korean in hangul mode: the latin map of the same layout,
 * with the jamo of the standard dubeolsik in place of the letters -- the phone sends jamo,
 * the PC's IME composes the syllables, as with a physical Korean keyboard. Unknown layout:
 * the last map, never a guess.
 */
final class LayoutTables {

    private final Map<String, KeyboardMap> mCache = new HashMap<>();
    private KeyboardMap mCurrent;
    private String mCurrentKey;
    private LayoutDetector.Active mCurrentActive;

    /** Per layout (its id, the hangul mode included): the shortcut key of each latin letter. */
    private final Map<String, int[]> mShortcutKeys = new HashMap<>();

    /** The map for the active layout; the last one if it is unknown (null before any). */
    synchronized KeyboardMap forActive(LayoutDetector.Active pActive) {
        if (pActive.id == null) {
            return mCurrent;
        }
        String lKey = pActive.key();
        KeyboardMap lMap = mCache.get(lKey);
        if (lMap == null) {
            lMap = pActive.hangul ? hangulMap(pActive) : compute(pActive);
            if (lMap == null) {
                return mCurrent;    // not computable now: keep the last one
            }
            mCache.put(lKey, lMap);
        }
        mCurrent = lMap;
        mCurrentKey = lKey;
        mCurrentActive = pActive;
        return lMap;
    }

    /** The key of the map in use, to see when it changes. */
    synchronized String currentKey() {
        return mCurrentKey;
    }

    /** The layout of the map in use (null before any): still the last one when unknown. */
    synchronized LayoutDetector.Active currentActive() {
        return mCurrentActive;
    }

    /**
     * The key a shortcut with this latin letter (a..z) goes to in the layout of the map in
     * use, or -1: computed once per layout, by the system's own rule.
     *
     * A letter the system gives no key gets its QWERTY position, the evdev key of its name
     * (KEY_C for c). It is the latin group GNOME adds to a non latin layout for shortcuts,
     * and the usual one elsewhere.
     *
     * Hangul mode: the rule of the layout under the IME (Windows: 04120412, QWERTY; Linux:
     * the layout of the X11 group, kr under GNOME) -- but under macOS the QWERTY
     * positions, seen: Ctrl + A in the Terminal and Command + A in TextEdit both
     * on the QWERTY A key, though the user's latin source is French.
     */
    synchronized int shortcutKey(char pLetter) {
        if ((mCurrentActive == null) || (pLetter < 'a') || (pLetter > 'z')) {
            return -1;
        }
        String lId = mCurrentActive.key();
        int[] lKeys = mShortcutKeys.get(lId);
        if (lKeys == null) {
            boolean lQwerty = mCurrentActive.hangul && (Environnment.getOsFamily() == Environnment.OsFamily.MACINTOSH);
            KeyTranslator lTranslator = lQwerty ? null
                    : translatorFor(LayoutDetector.Active.known(mCurrentActive.id, false, mCurrentActive.xkbNames));
            lKeys = (lTranslator == null) ? new int[26] : lTranslator.shortcutKeys();
            for (int i = 0; i < 26; i++) {
                if (lKeys[i] == 0) {
                    lKeys[i] = qwertyKey((char) ('a' + i));
                }
            }
            mShortcutKeys.put(lId, lKeys);
            // the layout's data, not what is typed (see LogFile)
            System.out.println("shortcut keys for " + lId + ": a q z w m on " + lKeys['a' - 'a'] + "/"
                    + lKeys['q' - 'a'] + "/" + lKeys['z' - 'a'] + "/" + lKeys['w' - 'a'] + "/" + lKeys['m' - 'a']);
        }
        return lKeys[pLetter - 'a'];
    }

    private static final String[] QWERTY_ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    private static final int[] QWERTY_FIRST = {UInputEventCode.KEY_Q, UInputEventCode.KEY_A, UInputEventCode.KEY_Z};

    /** The evdev key named after the letter: its place on a QWERTY keyboard. */
    private static int qwertyKey(char pLetter) {
        for (int lRow = 0; lRow < QWERTY_ROWS.length; lRow++) {
            int lIdx = QWERTY_ROWS[lRow].indexOf(pLetter);
            if (lIdx >= 0) {
                return QWERTY_FIRST[lRow] + lIdx;
            }
        }
        return -1;
    }

    /** The map computed by the system for this layout, or null. */
    private static KeyboardMap compute(LayoutDetector.Active pActive) {
        KeyTranslator lTranslator = translatorFor(pActive);
        KeyboardMap lComputed = (lTranslator == null) ? null : TableBuilder.build(lTranslator);
        if (lComputed != null) {
            System.out.println("keyboard map for " + pActive.id + ": computed (" + lComputed.size() + " entries)");
        }
        return lComputed;
    }

    /** The system's translator for this layout, or null. */
    private static KeyTranslator translatorFor(LayoutDetector.Active pActive) {
        try {
            switch (Environnment.getOsFamily()) {
                case WINDOWS:
                    return WinKeyTranslator.forLayout(pActive.id);
                case MACINTOSH:
                    // only the active layout can be read: it must be the one detected
                    MacKeyTranslator lMac = MacKeyTranslator.forActiveLayout();
                    return ((lMac != null) && pActive.id.equals(lMac.layoutId())) ? lMac : null;
                case LINUX:
                    return (pActive.xkbNames == null) ? null : XkbKeyTranslator.forNames(pActive.xkbNames);
                default:
                    return null;
            }
        } catch (Throwable e) {
            System.out.println("computed keyboard map for " + pActive.id + ": not available (" + e + ")");
            return null;
        }
    }

    /**
     * Standard dubeolsik, the jamo of each letter key (evdev): plain, then with Shift where
     * Shift gives another jamo (the double consonants, ㅒ and ㅖ).
     */
    private static final Object[][] DUBEOLSIK = {
        {UInputEventCode.KEY_Q, "ㅂ", "ㅃ"}, {UInputEventCode.KEY_W, "ㅈ", "ㅉ"},
        {UInputEventCode.KEY_E, "ㄷ", "ㄸ"}, {UInputEventCode.KEY_R, "ㄱ", "ㄲ"},
        {UInputEventCode.KEY_T, "ㅅ", "ㅆ"}, {UInputEventCode.KEY_Y, "ㅛ", null},
        {UInputEventCode.KEY_U, "ㅕ", null}, {UInputEventCode.KEY_I, "ㅑ", null},
        {UInputEventCode.KEY_O, "ㅐ", "ㅒ"}, {UInputEventCode.KEY_P, "ㅔ", "ㅖ"},
        {UInputEventCode.KEY_A, "ㅁ", null}, {UInputEventCode.KEY_S, "ㄴ", null},
        {UInputEventCode.KEY_D, "ㅇ", null}, {UInputEventCode.KEY_F, "ㄹ", null},
        {UInputEventCode.KEY_G, "ㅎ", null}, {UInputEventCode.KEY_H, "ㅗ", null},
        {UInputEventCode.KEY_J, "ㅓ", null}, {UInputEventCode.KEY_K, "ㅏ", null},
        {UInputEventCode.KEY_L, "ㅣ", null},
        {UInputEventCode.KEY_Z, "ㅋ", null}, {UInputEventCode.KEY_X, "ㅌ", null},
        {UInputEventCode.KEY_C, "ㅊ", null}, {UInputEventCode.KEY_V, "ㅍ", null},
        {UInputEventCode.KEY_B, "ㅠ", null}, {UInputEventCode.KEY_N, "ㅜ", null},
        {UInputEventCode.KEY_M, "ㅡ", null},
    };

    /**
     * Hangul mode: the latin map of the layout under the IME, its letters replaced by the
     * jamo (in hangul mode the letter keys give jamo: the latin letters are not typable).
     */
    private KeyboardMap hangulMap(LayoutDetector.Active pActive) {
        LayoutDetector.Active lLatin = LayoutDetector.Active.known(pActive.id, false, pActive.xkbNames);
        KeyboardMap lBase = mCache.get(lLatin.key());
        if (lBase == null) {
            lBase = compute(lLatin);
            if (lBase == null) {
                return null;
            }
            mCache.put(lLatin.key(), lBase);
        }
        KeyboardMap lMap = lBase.clone();
        lMap.keySet().removeIf(pCp -> ((pCp >= 'a') && (pCp <= 'z')) || ((pCp >= 'A') && (pCp <= 'Z')));
        for (Object[] lRow : DUBEOLSIK) {
            int lKey = (Integer) lRow[0];
            put(lMap, (String) lRow[1], lKey, false);
            if (lRow[2] != null) {
                put(lMap, (String) lRow[2], lKey, true);
            }
        }
        lMap.setHeader(KeyboardMap.HEADER_LAYOUT, pActive.id + "#hangul");
        lMap.setHeader(KeyboardMap.HEADER_ORIGIN, "fixed");
        System.out.println("keyboard map for " + pActive.id + ", hangul mode: dubeolsik (" + lMap.size() + " entries)");
        return lMap;
    }

    private static void put(KeyboardMap pMap, String pJamo, int pKey, boolean pShift) {
        KeyboardActionSequence lSeq = new KeyboardActionSequence();
        if (pShift) {
            lSeq.add(new KeyboardAction(TableBuilder.SHIFT, KeyboardAction.State.Down));
        }
        lSeq.add(new KeyboardAction(pKey, KeyboardAction.State.Press));
        if (pShift) {
            lSeq.add(new KeyboardAction(TableBuilder.SHIFT, KeyboardAction.State.Up));
        }
        pMap.put(pJamo.codePointAt(0), lSeq);
    }
}
