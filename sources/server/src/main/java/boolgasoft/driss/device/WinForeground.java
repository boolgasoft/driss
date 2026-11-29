package boolgasoft.driss.device;

import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;

/**
 * Gives the foreground back to the desktop when no USABLE window has it: none at all, or
 * a "ghost" window (zero size, or on no screen).
 *
 * Observed (Windows 10, mouse through Robot as well as SendInput): once the last window
 * is closed, Windows can be left with no foreground window at all, not even the desktop;
 * the injected mouse then stops working until a real click on the desktop. This does
 * what that click does. Allowed: a background process may set the foreground window
 * precisely when there is none.
 *
 * Ghost window, observed: closing Firefox left the foreground to a dialog "Switch USB"
 * of SwUSB.exe (Realtek, Wi-Fi USB key manager), visible for Windows but of ZERO size
 * (a point at the centre of the screen): injected mouse without effect until a real
 * click. An unreachable window should not keep the foreground. Here Windows normally
 * refuses a background process the foreground; if SetForegroundWindow fails, the thread
 * is attached to the one of the foreground window (AttachThreadInput): Windows then
 * treats them as one and lets it through — the method used by our VB6 applications.
 */
final class WinForeground {

    /** The desktop window (Explorer's "Program Manager"). */
    private static final String DESKTOP_CLASS = "Progman";

    /** Logged once per lapse, not at every mouse move. */
    private static boolean sReported;

    private WinForeground() {
    }

    /**
     * AttachThreadInput at once, systematically, for now — rather than only when
     * SetForegroundWindow alone is refused (it was never refused so far): this way the
     * method keeps being exercised during other tests. False: direct attempt first.
     */
    private static final boolean FORCE_ATTACH_THREAD_INPUT = true;

    /**
     * How long "no usable foreground window" must last before acting. While a window gets
     * activated, Windows goes through a few milliseconds with no foreground window at all:
     * only a state that lasts is the real lock-up.
     */
    private static final long SETTLE_MS = 100;

    /**
     * To call before a press or a move without any button held — never before a release.
     * Cheap (a few calls) while a usable window has the foreground.
     */
    static void ensure() {
        WinDef.HWND lForeground = User32.INSTANCE.GetForegroundWindow();
        if (isUsable(lForeground)) {
            sReported = false;
            return;
        }
        try {
            Thread.sleep(SETTLE_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        lForeground = User32.INSTANCE.GetForegroundWindow();
        if (isUsable(lForeground)) {
            // It was a passing state (a window being activated): leave it alone.
            return;
        }
        WinDef.HWND lDesktop = User32.INSTANCE.FindWindow(DESKTOP_CLASS, null);
        if (lDesktop == null || lDesktop.equals(lForeground)) {
            return;
        }
        String lHow = "directly";
        boolean lDone = !FORCE_ATTACH_THREAD_INPUT && User32.INSTANCE.SetForegroundWindow(lDesktop);
        if (!lDone) {
            lDone = setForegroundAttached(lForeground, lDesktop);
            lHow = "through AttachThreadInput";
        }
        if (!sReported) {
            System.out.println(((lForeground == null) ? "no foreground window" : "ghost foreground window")
                    + " : desktop " + (lDone ? "brought to the foreground " + lHow
                                              : "NOT brought to the foreground"));
            sReported = true;
        }
    }

    private static boolean isUsable(WinDef.HWND pWindow) {
        return (pWindow != null) && !isGhost(pWindow);
    }

    /** A window the user can neither see nor click: zero size, or on no screen. */
    private static boolean isGhost(WinDef.HWND pWindow) {
        WinDef.RECT lRect = new WinDef.RECT();
        if (!User32.INSTANCE.GetWindowRect(pWindow, lRect)) {
            return false;
        }
        if ((lRect.right - lRect.left) <= 0 || (lRect.bottom - lRect.top) <= 0) {
            return true;
        }
        // MONITOR_DEFAULTTONULL (0): null when the window is on no screen at all.
        return User32.INSTANCE.MonitorFromWindow(pWindow, 0) == null;
    }

    /**
     * SetForegroundWindow with this thread attached to the thread of the current foreground
     * window, then detached. Without foreground window, there is nothing to attach to.
     */
    private static boolean setForegroundAttached(WinDef.HWND pForeground, WinDef.HWND pTarget) {
        if (pForeground == null) {
            return User32.INSTANCE.SetForegroundWindow(pTarget);
        }
        int lForegroundThread = User32.INSTANCE.GetWindowThreadProcessId(pForeground, null);
        int lThisThread = Kernel32.INSTANCE.GetCurrentThreadId();
        if (lForegroundThread == 0 || lForegroundThread == lThisThread) {
            return User32.INSTANCE.SetForegroundWindow(pTarget);
        }
        boolean lAttached = User32.INSTANCE.AttachThreadInput(new WinDef.DWORD(lForegroundThread)
                , new WinDef.DWORD(lThisThread), true);
        try {
            return User32.INSTANCE.SetForegroundWindow(pTarget);
        } finally {
            if (lAttached) {
                User32.INSTANCE.AttachThreadInput(new WinDef.DWORD(lForegroundThread)
                        , new WinDef.DWORD(lThisThread), false);
            }
        }
    }

}
