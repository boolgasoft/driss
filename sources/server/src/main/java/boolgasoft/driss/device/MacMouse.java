package boolgasoft.driss.device;

import boolgasoft.driss.protocol.MouseButtonCommand;

import com.sun.jna.Pointer;

/**
 * macOS mouse through Quartz events (CGEventPost), via JNA. Replaces java.awt.Robot.
 *
 * A move is the current position plus the offset, posted as an absolute position (with the
 * offset also in the delta fields, read by the applications that capture the mouse): macOS
 * adds no acceleration to it, as with Robot before. With a button held, the
 * move is a drag, so that drag and drop works.
 *
 * Clicks carry their number (1, then 2 for the second click of a double click): macOS does
 * not count them by itself for posted events, and without it a double click is seen as two
 * single clicks.
 */
final class MacMouse {

    private final Pointer mSource;

    /** MouseButtonCommand.BUTTON_... held, or -1. */
    private int mHeldButton = -1;

    /** Loads CoreGraphics through JNA: throws if it cannot (the caller says so in the log). */
    MacMouse() {
        mSource = MacEvents.CoreGraphics.INSTANCE.CGEventSourceCreate(MacEvents.SOURCE_STATE_HID);
    }

    synchronized void move(int pDx, int pDy) {
        MacEvents.CGPoint.ByValue lPosition = location();
        lPosition.x += pDx;
        lPosition.y += pDy;
        int lType;
        switch (mHeldButton) {
            case MouseButtonCommand.BUTTON_LEFT:
                lType = MacEvents.LEFT_MOUSE_DRAGGED;
                break;
            case MouseButtonCommand.BUTTON_RIGHT:
                lType = MacEvents.RIGHT_MOUSE_DRAGGED;
                break;
            case MouseButtonCommand.BUTTON_MIDDLE:
                lType = MacEvents.OTHER_MOUSE_DRAGGED;
                break;
            default:
                lType = MacEvents.MOUSE_MOVED;
        }
        Pointer lEvent = MacEvents.CoreGraphics.INSTANCE.CGEventCreateMouseEvent(mSource, lType, lPosition,
                cgButton(mHeldButton < 0 ? MouseButtonCommand.BUTTON_LEFT : mHeldButton));
        if (lEvent == null) {
            return;
        }
        MacEvents.CoreGraphics.INSTANCE.CGEventSetIntegerValueField(lEvent, MacEvents.FIELD_DELTA_X, pDx);
        MacEvents.CoreGraphics.INSTANCE.CGEventSetIntegerValueField(lEvent, MacEvents.FIELD_DELTA_Y, pDy);
        MacEvents.post(lEvent);
    }

    /** pClickCount: 1, or 2 for the second click of a double click. */
    synchronized void button(byte pButton, boolean pDown, int pClickCount) {
        int lType;
        switch (pButton) {
            case MouseButtonCommand.BUTTON_LEFT:
                lType = pDown ? MacEvents.LEFT_MOUSE_DOWN : MacEvents.LEFT_MOUSE_UP;
                break;
            case MouseButtonCommand.BUTTON_RIGHT:
                lType = pDown ? MacEvents.RIGHT_MOUSE_DOWN : MacEvents.RIGHT_MOUSE_UP;
                break;
            case MouseButtonCommand.BUTTON_MIDDLE:
                lType = pDown ? MacEvents.OTHER_MOUSE_DOWN : MacEvents.OTHER_MOUSE_UP;
                break;
            default:
                return;
        }
        mHeldButton = pDown ? pButton : -1;
        Pointer lEvent = MacEvents.CoreGraphics.INSTANCE.CGEventCreateMouseEvent(mSource, lType, location(),
                cgButton(pButton));
        if (lEvent == null) {
            return;
        }
        MacEvents.CoreGraphics.INSTANCE.CGEventSetIntegerValueField(lEvent, MacEvents.FIELD_CLICK_STATE,
                pClickCount);
        MacEvents.post(lEvent);
    }

    /**
     * Same sign as java.awt.Robot.mouseWheel(), which this replaces: positive = towards the
     * user (scroll down); Quartz counts the other way.
     */
    synchronized void wheel(int pRobotAmount) {
        Pointer lEvent = MacEvents.CoreGraphics.INSTANCE.CGEventCreate(mSource);
        if (lEvent == null) {
            return;
        }
        MacEvents.CoreGraphics.INSTANCE.CGEventSetType(lEvent, MacEvents.SCROLL_WHEEL);
        MacEvents.CoreGraphics.INSTANCE.CGEventSetIntegerValueField(lEvent, MacEvents.FIELD_SCROLL_DELTA_AXIS_1,
                -pRobotAmount);
        MacEvents.post(lEvent);
    }

    /** The pointer position, read from an empty event (global display coordinates). */
    private MacEvents.CGPoint.ByValue location() {
        Pointer lEvent = MacEvents.CoreGraphics.INSTANCE.CGEventCreate(null);
        MacEvents.CGPoint.ByValue lPosition = MacEvents.CoreGraphics.INSTANCE.CGEventGetLocation(lEvent);
        com.sun.jna.platform.mac.CoreFoundation.INSTANCE.CFRelease(
                new com.sun.jna.platform.mac.CoreFoundation.CFTypeRef(lEvent));
        return lPosition;
    }

    private static int cgButton(int pButton) {
        switch (pButton) {
            case MouseButtonCommand.BUTTON_RIGHT:
                return MacEvents.BUTTON_RIGHT;
            case MouseButtonCommand.BUTTON_MIDDLE:
                return MacEvents.BUTTON_CENTER;
            default:
                return MacEvents.BUTTON_LEFT;
        }
    }
}
