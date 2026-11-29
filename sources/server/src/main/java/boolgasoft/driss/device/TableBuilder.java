package boolgasoft.driss.device;

import boolgasoft.driss.device.uinput.UInputEventCode;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Computes a keyboard map without typing, the same way on the three systems, the system part
 * being a KeyTranslator.
 *
 * Each character key (KEYS), with nothing / Shift / AltGr / Shift + AltGr; then each dead
 * key followed by each key; for a character, the shortest sequence. A sequence: AltGr down,
 * Shift down, the key, Shift up, AltGr up; a dead key's sequence, then the letter's.
 */
public final class TableBuilder {

    /** The character keys of a keyboard, evdev codes. */
    public static final int[] KEYS = {
        UInputEventCode.KEY_A, UInputEventCode.KEY_B, UInputEventCode.KEY_C, UInputEventCode.KEY_D,
        UInputEventCode.KEY_E, UInputEventCode.KEY_F, UInputEventCode.KEY_G, UInputEventCode.KEY_H,
        UInputEventCode.KEY_I, UInputEventCode.KEY_J, UInputEventCode.KEY_K, UInputEventCode.KEY_L,
        UInputEventCode.KEY_M, UInputEventCode.KEY_N, UInputEventCode.KEY_O, UInputEventCode.KEY_P,
        UInputEventCode.KEY_Q, UInputEventCode.KEY_R, UInputEventCode.KEY_S, UInputEventCode.KEY_T,
        UInputEventCode.KEY_U, UInputEventCode.KEY_V, UInputEventCode.KEY_W, UInputEventCode.KEY_X,
        UInputEventCode.KEY_Y, UInputEventCode.KEY_Z,
        UInputEventCode.KEY_0, UInputEventCode.KEY_1, UInputEventCode.KEY_2, UInputEventCode.KEY_3,
        UInputEventCode.KEY_4, UInputEventCode.KEY_5, UInputEventCode.KEY_6, UInputEventCode.KEY_7,
        UInputEventCode.KEY_8, UInputEventCode.KEY_9,
        UInputEventCode.KEY_MINUS, UInputEventCode.KEY_EQUAL, UInputEventCode.KEY_LEFTBRACE,
        UInputEventCode.KEY_RIGHTBRACE, UInputEventCode.KEY_SEMICOLON, UInputEventCode.KEY_APOSTROPHE,
        UInputEventCode.KEY_GRAVE, UInputEventCode.KEY_BACKSLASH, UInputEventCode.KEY_COMMA,
        UInputEventCode.KEY_DOT, UInputEventCode.KEY_SLASH, UInputEventCode.KEY_SPACE,
        UInputEventCode.KEY_102ND,
    };

    /** The modifiers of the sequences: left Shift, right Alt (AltGr, Option). */
    static final int SHIFT = UInputEventCode.KEY_LEFTSHIFT;
    static final int ALTGR = UInputEventCode.KEY_RIGHTALT;

    private TableBuilder() {
    }

    /** The computed map, with its header (origin "computed"). */
    public static KeyboardMap build(KeyTranslator pTranslator) {
        List<KeyTranslator.Combo> lCombos = new ArrayList<>();
        for (int lKey : KEYS) {
            lCombos.add(new KeyTranslator.Combo(lKey, false, false));
            lCombos.add(new KeyTranslator.Combo(lKey, true, false));
            lCombos.add(new KeyTranslator.Combo(lKey, false, true));
            lCombos.add(new KeyTranslator.Combo(lKey, true, true));
        }

        KeyboardMap lMap = new KeyboardMap();
        List<KeyTranslator.Combo> lDeads = new ArrayList<>();

        // Phase 1: each key alone.
        for (KeyTranslator.Combo lCombo : lCombos) {
            String lText = pTranslator.translate(null, lCombo);
            if (KeyTranslator.DEAD.equals(lText)) {
                lDeads.add(lCombo);
            } else {
                keep(lMap, lText, sequence(lCombo));
            }
        }

        // Phase 2: a dead key, then each key.
        for (KeyTranslator.Combo lDead : lDeads) {
            for (KeyTranslator.Combo lCombo : lCombos) {
                String lText = pTranslator.translate(lDead, lCombo);
                if (!KeyTranslator.DEAD.equals(lText)) {
                    KeyboardActionSequence lSeq = sequence(lDead);
                    lSeq.addAll(sequence(lCombo));
                    keep(lMap, lText, lSeq);
                }
            }
        }

        lMap.setHeader(KeyboardMap.HEADER_OS, pTranslator.osName());
        lMap.setHeader(KeyboardMap.HEADER_LAYOUT, pTranslator.layoutId());
        lMap.setHeader(KeyboardMap.HEADER_ORIGIN, KeyboardMap.ORIGIN_COMPUTED);
        lMap.setHeader(KeyboardMap.HEADER_DATE, today());
        return lMap;
    }

    public static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());
    }

    /** One printable character only; the shortest sequence wins. */
    private static void keep(KeyboardMap pMap, String pText, KeyboardActionSequence pSeq) {
        if ((pText == null) || (pText.codePointCount(0, pText.length()) != 1)) {
            return;
        }
        int lCp = pText.codePointAt(0);
        if ((lCp < 0x20) || (lCp == 0x7f) || Character.isISOControl(lCp)) {
            return;
        }
        KeyboardActionSequence lKnown = pMap.get(lCp);
        if ((lKnown == null) || (pSeq.size() < lKnown.size())) {
            pMap.put(lCp, pSeq);
        }
    }

    /** AltGr, Shift, the key, then Shift and AltGr released. */
    private static KeyboardActionSequence sequence(KeyTranslator.Combo pCombo) {
        KeyboardActionSequence lSeq = new KeyboardActionSequence();
        if (pCombo.altGr) {
            lSeq.add(new KeyboardAction(ALTGR, KeyboardAction.State.Down));
        }
        if (pCombo.shift) {
            lSeq.add(new KeyboardAction(SHIFT, KeyboardAction.State.Down));
        }
        lSeq.add(new KeyboardAction(pCombo.key, KeyboardAction.State.Press));
        if (pCombo.shift) {
            lSeq.add(new KeyboardAction(SHIFT, KeyboardAction.State.Up));
        }
        if (pCombo.altGr) {
            lSeq.add(new KeyboardAction(ALTGR, KeyboardAction.State.Up));
        }
        return lSeq;
    }
}
