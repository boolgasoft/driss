package boolgasoft.driss.device;

import boolgasoft.driss.device.uinput.UInputEventCode;

import com.sun.jna.Pointer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * macOS keyboard through Quartz events (CGEventPost), via JNA -- the twin of
 * WinScanCodeKeyboard: it takes the same evdev codes (physical positions), so keyboard maps
 * and sentinels are the same on the three systems, and turns them into macOS virtual key
 * codes (kVK_..., also physical positions).
 *
 * Replaces java.awt.Robot, which took Java key codes (VK_...): another code space, its own
 * keyboard maps.
 *
 * The modifiers are real key presses, as on a real keyboard; their state is also set as
 * flags on every event, since a modifier posted alone does not always reach the next key --
 * the modifier bits only, the others are left as macOS sets them.
 */
final class MacKeyboard {

    /** evdev code -> kVK code, ANSI positions (Events.h, HIToolbox). */
    private static final Map<Integer, Integer> KVK = new HashMap<>();

    /**
     * ISO keyboards: macOS swaps kVK_ISO_Section (10) and kVK_ANSI_Grave (50) depending on
     * the keyboard type. KEY_102ND (between left Shift and W) -> 10, KEY_GRAVE -> 50 is the
     * ANSI reading: the keyboard check tells whether a swap is needed.
     */
    static {
        int[][] lPairs = {
            {UInputEventCode.KEY_ESC, 53},
            {UInputEventCode.KEY_1, 18}, {UInputEventCode.KEY_2, 19}, {UInputEventCode.KEY_3, 20},
            {UInputEventCode.KEY_4, 21}, {UInputEventCode.KEY_5, 23}, {UInputEventCode.KEY_6, 22},
            {UInputEventCode.KEY_7, 26}, {UInputEventCode.KEY_8, 28}, {UInputEventCode.KEY_9, 25},
            {UInputEventCode.KEY_0, 29},
            {UInputEventCode.KEY_MINUS, 27}, {UInputEventCode.KEY_EQUAL, 24},
            {UInputEventCode.KEY_BACKSPACE, 51}, {UInputEventCode.KEY_TAB, 48},
            {UInputEventCode.KEY_Q, 12}, {UInputEventCode.KEY_W, 13}, {UInputEventCode.KEY_E, 14},
            {UInputEventCode.KEY_R, 15}, {UInputEventCode.KEY_T, 17}, {UInputEventCode.KEY_Y, 16},
            {UInputEventCode.KEY_U, 32}, {UInputEventCode.KEY_I, 34}, {UInputEventCode.KEY_O, 31},
            {UInputEventCode.KEY_P, 35},
            {UInputEventCode.KEY_LEFTBRACE, 33}, {UInputEventCode.KEY_RIGHTBRACE, 30},
            {UInputEventCode.KEY_ENTER, 36}, {UInputEventCode.KEY_LEFTCTRL, 59},
            {UInputEventCode.KEY_A, 0}, {UInputEventCode.KEY_S, 1}, {UInputEventCode.KEY_D, 2},
            {UInputEventCode.KEY_F, 3}, {UInputEventCode.KEY_G, 5}, {UInputEventCode.KEY_H, 4},
            {UInputEventCode.KEY_J, 38}, {UInputEventCode.KEY_K, 40}, {UInputEventCode.KEY_L, 37},
            {UInputEventCode.KEY_SEMICOLON, 41}, {UInputEventCode.KEY_APOSTROPHE, 39},
            {UInputEventCode.KEY_GRAVE, 50}, {UInputEventCode.KEY_LEFTSHIFT, 56},
            {UInputEventCode.KEY_BACKSLASH, 42},
            {UInputEventCode.KEY_Z, 6}, {UInputEventCode.KEY_X, 7}, {UInputEventCode.KEY_C, 8},
            {UInputEventCode.KEY_V, 9}, {UInputEventCode.KEY_B, 11}, {UInputEventCode.KEY_N, 45},
            {UInputEventCode.KEY_M, 46},
            {UInputEventCode.KEY_COMMA, 43}, {UInputEventCode.KEY_DOT, 47},
            {UInputEventCode.KEY_SLASH, 44}, {UInputEventCode.KEY_RIGHTSHIFT, 60},
            {UInputEventCode.KEY_KPASTERISK, 67}, {UInputEventCode.KEY_LEFTALT, 58},
            {UInputEventCode.KEY_SPACE, 49}, {UInputEventCode.KEY_CAPSLOCK, 57},
            // function keys: explicit, never arithmetic (neither suite is contiguous)
            {UInputEventCode.KEY_F1, 122}, {UInputEventCode.KEY_F2, 120}, {UInputEventCode.KEY_F3, 99},
            {UInputEventCode.KEY_F4, 118}, {UInputEventCode.KEY_F5, 96}, {UInputEventCode.KEY_F6, 97},
            {UInputEventCode.KEY_F7, 98}, {UInputEventCode.KEY_F8, 100}, {UInputEventCode.KEY_F9, 101},
            {UInputEventCode.KEY_F10, 109}, {UInputEventCode.KEY_F11, 103}, {UInputEventCode.KEY_F12, 111},
            {UInputEventCode.KEY_KP7, 89}, {UInputEventCode.KEY_KP8, 91}, {UInputEventCode.KEY_KP9, 92},
            {UInputEventCode.KEY_KPMINUS, 78}, {UInputEventCode.KEY_KP4, 86}, {UInputEventCode.KEY_KP5, 87},
            {UInputEventCode.KEY_KP6, 88}, {UInputEventCode.KEY_KPPLUS, 69}, {UInputEventCode.KEY_KP1, 83},
            {UInputEventCode.KEY_KP2, 84}, {UInputEventCode.KEY_KP3, 85}, {UInputEventCode.KEY_KP0, 82},
            {UInputEventCode.KEY_KPDOT, 65}, {UInputEventCode.KEY_KPENTER, 76},
            {UInputEventCode.KEY_KPSLASH, 75},
            {UInputEventCode.KEY_102ND, 10},
            {UInputEventCode.KEY_RIGHTCTRL, 62}, {UInputEventCode.KEY_RIGHTALT, 61},
            {UInputEventCode.KEY_HOME, 115}, {UInputEventCode.KEY_UP, 126},
            {UInputEventCode.KEY_PAGEUP, 116}, {UInputEventCode.KEY_LEFT, 123},
            {UInputEventCode.KEY_RIGHT, 124}, {UInputEventCode.KEY_END, 119},
            {UInputEventCode.KEY_DOWN, 125}, {UInputEventCode.KEY_PAGEDOWN, 121},
            // Insert: the Help key of Apple keyboards, at the same place
            {UInputEventCode.KEY_INSERT, 114}, {UInputEventCode.KEY_DELETE, 117},
            {UInputEventCode.KEY_LEFTMETA, 55}, {UInputEventCode.KEY_RIGHTMETA, 54},
        };
        for (int[] lPair : lPairs) {
            KVK.put(lPair[0], lPair[1]);
        }
    }

    /** The kVK code of an evdev code, or -1: shared with the table computation. */
    static int kvkOf(int pEvdevCode) {
        Integer lKvk = KVK.get(pEvdevCode);
        return (lKvk == null) ? -1 : lKvk;
    }

    /** kVK of a modifier -> its flag. */
    private static final Map<Integer, Long> MODIFIER_FLAGS = new HashMap<>();

    static {
        MODIFIER_FLAGS.put(56, MacEvents.FLAG_SHIFT);
        MODIFIER_FLAGS.put(60, MacEvents.FLAG_SHIFT);
        MODIFIER_FLAGS.put(59, MacEvents.FLAG_CONTROL);
        MODIFIER_FLAGS.put(62, MacEvents.FLAG_CONTROL);
        MODIFIER_FLAGS.put(58, MacEvents.FLAG_OPTION);
        MODIFIER_FLAGS.put(61, MacEvents.FLAG_OPTION);
        MODIFIER_FLAGS.put(55, MacEvents.FLAG_COMMAND);
        MODIFIER_FLAGS.put(54, MacEvents.FLAG_COMMAND);
    }

    /** kVK of the keys a real Apple keyboard sends with "fn": function keys and navigation. */
    private static final Set<Integer> FN_KEYS = new HashSet<>(java.util.Arrays.asList(
            122, 120, 99, 118, 96, 97, 98, 100, 101, 109, 103, 111,     // F1..F12
            115, 119, 116, 121, 117, 114,                               // Home End PgUp PgDn Del Help
            123, 124, 125, 126));                                       // arrows

    /** The arrows also carry "keypad". */
    private static final Set<Integer> KEYPAD_KEYS = new HashSet<>(java.util.Arrays.asList(123, 124, 125, 126));

    /**
     * The flags a real Apple keyboard puts on this key, whatever macOS already set: its
     * shortcuts (F11 = Show Desktop) are matched with them.
     */
    private static long keyFlags(int pKvk) {
        long lFlags = 0;
        if (FN_KEYS.contains(pKvk)) {
            lFlags |= MacEvents.FLAG_SECONDARY_FN;
        }
        // the arrows, and the numeric keypad's own keys (kVK_ANSI_KeypadDecimal to
        // kVK_ANSI_Keypad9)
        if (KEYPAD_KEYS.contains(pKvk) || (pKvk >= 65 && pKvk <= 92)) {
            lFlags |= MacEvents.FLAG_NUMERIC_PAD;
        }
        return lFlags;
    }

    private final Pointer mSource;

    /** Modifier keys (kVK) held down by DRISS. */
    private final Set<Integer> mHeldModifiers = new HashSet<>();

    /** A key without kVK code: said once, not at each press. */
    private boolean mReported;

    /** Loads CoreGraphics through JNA: throws if it cannot (the caller says so in the log). */
    MacKeyboard() {
        mSource = MacEvents.CoreGraphics.INSTANCE.CGEventSourceCreate(MacEvents.SOURCE_STATE_HID);
        MacEvents.warnIfNotTrusted();
    }

    void keyDown(int pEvdevCode) {
        send(pEvdevCode, true);
    }

    void keyUp(int pEvdevCode) {
        send(pEvdevCode, false);
    }

    private synchronized void send(int pEvdevCode, boolean pDown) {
        Integer lKvk = KVK.get(pEvdevCode);
        if (lKvk == null) {
            if (!mReported) {
                mReported = true;
                // not the code: it tells which key was typed (see LogFile)
                System.out.println("a key of the keyboard map has no macOS key code");
            }
            return;
        }
        if (MODIFIER_FLAGS.containsKey(lKvk)) {
            if (pDown) {
                mHeldModifiers.add(lKvk);
            } else {
                mHeldModifiers.remove(lKvk);
            }
        }
        long lFlags = 0;
        for (int lHeld : mHeldModifiers) {
            lFlags |= MODIFIER_FLAGS.get(lHeld);
        }
        Pointer lEvent = MacEvents.CoreGraphics.INSTANCE.CGEventCreateKeyboardEvent(mSource,
                (short) lKvk.intValue(), pDown ? 1 : 0);
        if (lEvent == null) {
            return;
        }
        // The modifiers, fn (SecondaryFn) and keypad are ours, set from the key itself:
        // macOS's shortcuts need fn and keypad on function keys and arrows (without them, F11
        // reached the application instead of showing the desktop), but it may also leave them
        // on the keys after an arrow (Command + V then went with fn). Its other flags stay.
        long lAuto = MacEvents.CoreGraphics.INSTANCE.CGEventGetFlags(lEvent);
        MacEvents.CoreGraphics.INSTANCE.CGEventSetFlags(lEvent,
                (lAuto & ~MacEvents.FLAGS_SET_BY_DRISS) | lFlags | keyFlags(lKvk));
        MacEvents.post(lEvent);
    }
}
