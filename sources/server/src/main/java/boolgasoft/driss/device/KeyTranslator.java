package boolgasoft.driss.device;

/**
 * What the keys of one keyboard layout produce, asked to the system without typing anything
 *: the only part of the table computation that differs per system --
 * ToUnicodeEx under Windows, UCKeyTranslate under macOS, libxkbcommon under Linux.
 * TableBuilder does the rest, the same everywhere.
 */
interface KeyTranslator {

    /** A key (evdev code) with its modifiers. */
    final class Combo {

        final int key;
        final boolean shift;
        final boolean altGr;

        Combo(int pKey, boolean pShift, boolean pAltGr) {
            key = pKey;
            shift = pShift;
            altGr = pAltGr;
        }
    }

    /** Nothing produced. */
    String NOTHING = "";

    /** Marks a dead key: it produces nothing by itself, it changes the next key. */
    String DEAD = "\u0000dead";

    /**
     * What pKey produces, after pDead if it is not null (pDead being a dead key, as told by
     * a previous call): some text, NOTHING, or DEAD. Each call starts from a clean state.
     */
    String translate(KeyTranslator.Combo pDead, KeyTranslator.Combo pKey);

    /** The layout as the system names it: written in the table header. */
    String layoutId();

    /** The system, for the table header: windows, macos, linux. */
    String osName();

    /** The keys that may carry a latin letter, whatever the layout (evdev). */
    int[] LETTER_KEYS = {
        16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27,
        30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 43,
        44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 86,
    };

    /**
     * For each latin letter a..z, the key a shortcut with that letter goes to in this layout
     * (Ctrl + C on a PC in Arabic: the key the system reads as C), or 0 if none. By default,
     * the key giving the letter itself: right for a latin layout.
     */
    default int[] shortcutKeys() {
        int[] lKeys = new int[26];
        for (int lKey : LETTER_KEYS) {
            String lText = translate(null, new Combo(lKey, false, false));
            if ((lText.length() == 1) && (lText.charAt(0) >= 'a') && (lText.charAt(0) <= 'z')
                    && (lKeys[lText.charAt(0) - 'a'] == 0)) {
                lKeys[lText.charAt(0) - 'a'] = lKey;
            }
        }
        return lKeys;
    }
}
