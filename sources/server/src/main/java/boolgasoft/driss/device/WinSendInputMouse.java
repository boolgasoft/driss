package boolgasoft.driss.device;

import boolgasoft.driss.protocol.MouseButtonCommand;

import com.sun.jna.platform.win32.BaseTSD;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;

/**
 * Windows mouse through SendInput, via JNA — like the keyboard (WinScanCodeKeyboard).
 *
 * Moves are RELATIVE, as a real mouse and as uinput under Linux. java.awt.Robot, used
 * before, READ the pointer position (MouseInfo.getPointerInfo()), added the offset and
 * SET the absolute position; when that reading failed, the move was silently dropped —
 * a suspect for the mouse that sometimes stopped answering on the Windows desktop.
 *
 * Relative moves go through Windows pointer speed and "Enhance pointer precision", like
 * a real mouse.
 */
public final class WinSendInputMouse {

    private static final int MOUSEEVENTF_MOVE = 0x0001;
    private static final int MOUSEEVENTF_LEFTDOWN = 0x0002;
    private static final int MOUSEEVENTF_LEFTUP = 0x0004;
    private static final int MOUSEEVENTF_RIGHTDOWN = 0x0008;
    private static final int MOUSEEVENTF_RIGHTUP = 0x0010;
    private static final int MOUSEEVENTF_MIDDLEDOWN = 0x0020;
    private static final int MOUSEEVENTF_MIDDLEUP = 0x0040;
    private static final int MOUSEEVENTF_WHEEL = 0x0800;

    /** One notch of the wheel. */
    private static final int WHEEL_DELTA = 120;

    /**
     * Loads JNA and checks that User32 answers. Throws (or a linkage error if JNA is
     * missing): the caller says so in the log, there is no other mouse.
     */
    public WinSendInputMouse() {
        User32.INSTANCE.GetKeyboardLayout(0);
    }

    /**
     * Buttons currently held. The foreground is checked only when none is: never between
     * a press and its release (a click that activates a window goes through an instant
     * with no foreground window at all; acting then stole the activation from the very
     * window being clicked — its close button and menus stopped answering).
     */
    private int mButtonsDown;

    /** SendInput refused the last event: the next refusals are not logged. */
    private boolean mRefusing;

    public void move(int pDx, int pDy) {
        if (mButtonsDown == 0) {
            WinForeground.ensure();
        }
        send(pDx, pDy, 0, MOUSEEVENTF_MOVE);
    }

    /** pButton: MouseButtonCommand.BUTTON_LEFT / RIGHT / MIDDLE. */
    public void buttonDown(byte pButton) {
        int lFlag = downFlag(pButton);
        if (lFlag != 0) {
            if (mButtonsDown == 0) {
                WinForeground.ensure();
            }
            mButtonsDown++;
            send(0, 0, 0, lFlag);
        }
    }

    public void buttonUp(byte pButton) {
        int lFlag = upFlag(pButton);
        if (lFlag != 0) {
            mButtonsDown = Math.max(0, mButtonsDown - 1);
            send(0, 0, 0, lFlag);
        }
    }

    /**
     * Same sign as java.awt.Robot.mouseWheel(), which this replaces: positive = towards
     * the user (scroll down). SendInput counts the other way.
     */
    public void wheel(int pRobotAmount) {
        if (mButtonsDown == 0) {
            WinForeground.ensure();
        }
        send(0, 0, -pRobotAmount * WHEEL_DELTA, MOUSEEVENTF_WHEEL);
    }

    private static int downFlag(byte pButton) {
        switch (pButton) {
            case MouseButtonCommand.BUTTON_LEFT:
                return MOUSEEVENTF_LEFTDOWN;
            case MouseButtonCommand.BUTTON_RIGHT:
                return MOUSEEVENTF_RIGHTDOWN;
            case MouseButtonCommand.BUTTON_MIDDLE:
                return MOUSEEVENTF_MIDDLEDOWN;
            default:
                return 0;
        }
    }

    private static int upFlag(byte pButton) {
        switch (pButton) {
            case MouseButtonCommand.BUTTON_LEFT:
                return MOUSEEVENTF_LEFTUP;
            case MouseButtonCommand.BUTTON_RIGHT:
                return MOUSEEVENTF_RIGHTUP;
            case MouseButtonCommand.BUTTON_MIDDLE:
                return MOUSEEVENTF_MIDDLEUP;
            default:
                return 0;
        }
    }

    private void send(int pDx, int pDy, int pMouseData, int pFlags) {
        WinUser.INPUT lInput = new WinUser.INPUT();
        lInput.type = new WinDef.DWORD(WinUser.INPUT.INPUT_MOUSE);
        lInput.input.setType("mi");
        lInput.input.mi.dx = new WinDef.LONG(pDx);
        lInput.input.mi.dy = new WinDef.LONG(pDy);
        // DWORD is unsigned: a negative wheel delta goes as its two's complement, as in C.
        lInput.input.mi.mouseData = new WinDef.DWORD(pMouseData & 0xFFFFFFFFL);
        lInput.input.mi.dwFlags = new WinDef.DWORD(pFlags);
        lInput.input.mi.time = new WinDef.DWORD(0);
        lInput.input.mi.dwExtraInfo = new BaseTSD.ULONG_PTR(0);

        WinDef.DWORD lSent = User32.INSTANCE.SendInput(new WinDef.DWORD(1),
                (WinUser.INPUT[]) lInput.toArray(1), lInput.size());
        if (lSent.intValue() != 1) {
            // Typically: the foreground window runs as administrator (UIPI), or a secure
            // desktop (lock screen, UAC). Logged once per series of refusals, as the keyboard
            // does: a moving finger sends dozens of events a second.
            if (!mRefusing) {
                mRefusing = true;
                System.out.println("SendInput (mouse) refused, error "
                        + Kernel32.INSTANCE.GetLastError()
                        + "; further refusals are not logged until the mouse goes through");
            }
        } else {
            mRefusing = false;
        }
    }
}
