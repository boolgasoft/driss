package boolgasoft.driss.device.uinput;

import com.sun.jna.Library;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLong;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.locks.LockSupport;
import java.util.Locale;

/**
 * Virtual mouse + keyboard through Linux uinput, called with JNA.
 *
 * Replaces the former UInputWrapper (C/JNI, one .so per architecture) with the very same
 * system calls — open, ioctl, write, close on /dev/uinput —, made straight into the libc:
 * no C to compile any more, and every architecture JNA knows (the 32-bit Raspberry Pi
 * included, which the .so did not cover). Same public API and same events as the former
 * class.
 */
public class UInputVirtualMouseKeyboardDevice {

    public enum UnicodeInputMethod {
        CTRL_SHIFT_U_HEX_ENTER
        , CTRL_SHIFT_U_HEX_SPACE
        , CTRL_SHIFT_U_HEX_RELEASE_SHIFT
    }

    /** The few libc functions uinput needs. */
    private interface LibC extends Library {
        LibC INSTANCE = Native.load("c", LibC.class);

        // Return values are checked, errno read with Native.getLastError() (kept by JNA
        // after each call).
        int open(String path, int flags);
        int ioctl(int fd, NativeLong request, Object... args);
        NativeLong write(int fd, byte[] buffer, NativeLong count);
        int close(int fd);
    }

    private static final int O_WRONLY = 0x0001;
    private static final int O_NONBLOCK = 0x0800;
    private static final int EACCES = 13;

    // ioctl requests of <linux/uinput.h>, generic Linux encoding
    // (dir << 30 | size << 16 | 'U' << 8 | nr): x86, x86-64, ARM, AArch64.
    private static final long UI_DEV_CREATE = 0x5501L;                 // _IO('U', 1)
    private static final long UI_DEV_DESTROY = 0x5502L;                // _IO('U', 2)
    private static final long UI_DEV_SETUP = 0x405C5503L;              // _IOW('U', 3, struct uinput_setup), 92 bytes
    private static final long UI_GET_VERSION = 0x8004552DL;            // _IOR('U', 45, unsigned int)
    private static final long UI_SET_EVBIT = 0x40045564L;              // _IOW('U', 100, int)
    private static final long UI_SET_KEYBIT = 0x40045565L;             // _IOW('U', 101, int)
    private static final long UI_SET_RELBIT = 0x40045566L;             // _IOW('U', 102, int)

    private static final int UINPUT_MAX_NAME_SIZE = 80;
    /** struct uinput_setup: struct input_id (4 x u16), char name[80], u32 ff_effects_max. */
    private static final int UINPUT_SETUP_SIZE = 8 + UINPUT_MAX_NAME_SIZE + 4;
    /** struct uinput_user_dev (interface before uinput 5): name, input_id, ff_effects_max, 4 x 64 x s32. */
    private static final int UINPUT_USER_DEV_SIZE = UINPUT_MAX_NAME_SIZE + 8 + 4 + 4 * 64 * 4;

    private static final int BUS_USB = 0x03;

    private static final int SYN_REPORT = 0;
    private static final int EV_SYN = 0x00;
    private static final int EV_KEY = 0x01;
    private static final int EV_REL = 0x02;
    private static final int REL_X = 0x00;
    private static final int REL_Y = 0x01;
    private static final int REL_HWHEEL = 0x06;
    private static final int REL_WHEEL = 0x08;

    /**
     * struct input_event: struct timeval (two C longs: 2 x 8 bytes in 64 bits, 2 x 4 in
     * 32 bits, also with a 64-bit time_t, the kernel keeps 32-bit fields there), then
     * u16 type, u16 code, s32 value. 24 bytes in 64 bits, 16 in 32 bits.
     */
    private static final int TIMEVAL_SIZE = 2 * Native.LONG_SIZE;
    private static final int INPUT_EVENT_SIZE = TIMEVAL_SIZE + 2 + 2 + 4;

    private final String mDeviceName;
    private int mFileDescr;
    private boolean mIsAzerty;
    private UnicodeInputMethod mUnicodeInputMethod;

    public UInputVirtualMouseKeyboardDevice(String deviceName) throws IOException {
        mDeviceName = deviceName;
        mIsAzerty = false;
        mUnicodeInputMethod = UnicodeInputMethod.CTRL_SHIFT_U_HEX_ENTER;

        mFileDescr = openDevice();
        try {
            createDevice();
        } catch (IOException e) {
            close();
            throw e;
        }
    }

    /** /dev/uinput, or /dev/input/uinput on older systems. */
    private static int openDevice() throws IOException {
        int lFd = LibC.INSTANCE.open("/dev/uinput", O_WRONLY | O_NONBLOCK);
        if (lFd >= 0) {
            return lFd;
        }
        if (Native.getLastError() == EACCES) {
            throw new IOException("uinput open failed : permission denied");
        }
        lFd = LibC.INSTANCE.open("/dev/input/uinput", O_WRONLY | O_NONBLOCK);
        if (lFd >= 0) {
            return lFd;
        }
        if (Native.getLastError() == EACCES) {
            throw new IOException("uinput open failed : permission denied");
        }
        throw new IOException("uinput open failed : device not found ?");
    }

    private void createDevice() throws IOException {
        // Synchronisation
        ioctl(UI_SET_EVBIT, EV_SYN);

        // Mouse
        ioctl(UI_SET_EVBIT, EV_REL);
        ioctl(UI_SET_KEYBIT, UInputEventCode.BTN_LEFT);
        ioctl(UI_SET_KEYBIT, UInputEventCode.BTN_RIGHT);
        ioctl(UI_SET_KEYBIT, UInputEventCode.BTN_MIDDLE);
        ioctl(UI_SET_RELBIT, REL_X);
        ioctl(UI_SET_RELBIT, REL_Y);
        ioctl(UI_SET_RELBIT, REL_WHEEL);
        ioctl(UI_SET_RELBIT, REL_HWHEEL);

        // Keyboard: every key code up to 247, but 84 (unused), as the former wrapper did
        ioctl(UI_SET_EVBIT, EV_KEY);
        for (int i = 1; i <= 247; i++) {
            if (i != 84) {
                ioctl(UI_SET_KEYBIT, i);
            }
        }

        // Register the device
        IntByReference lVersion = new IntByReference();
        int lRc = LibC.INSTANCE.ioctl(mFileDescr, request(UI_GET_VERSION), lVersion);
        if ((lRc == 0) && (lVersion.getValue() >= 5)) {
            Memory lSetup = new Memory(UINPUT_SETUP_SIZE);
            lSetup.clear();
            writeInputId(lSetup, 0);
            writeName(lSetup, 8);
            check(LibC.INSTANCE.ioctl(mFileDescr, request(UI_DEV_SETUP), lSetup), "UI_DEV_SETUP");
        } else {
            // old interface
            Memory lUserDev = new Memory(UINPUT_USER_DEV_SIZE);
            lUserDev.clear();
            writeName(lUserDev, 0);
            writeInputId(lUserDev, UINPUT_MAX_NAME_SIZE);
            byte[] lBytes = lUserDev.getByteArray(0, UINPUT_USER_DEV_SIZE);
            LibC.INSTANCE.write(mFileDescr, lBytes, new NativeLong(lBytes.length));
        }
        check(LibC.INSTANCE.ioctl(mFileDescr, request(UI_DEV_CREATE)), "UI_DEV_CREATE");

        // On UI_DEV_CREATE the kernel creates the device node: give userspace time to
        // detect and initialise the new device, otherwise it misses the first events.
        sleepMicros(1000000);
    }

    /** struct input_id: bustype, vendor, product, version (u16). */
    private static void writeInputId(Pointer pStruct, int pOffset) {
        pStruct.setShort(pOffset, (short) BUS_USB);
        pStruct.setShort(pOffset + 2, (short) 0x1234);
        pStruct.setShort(pOffset + 4, (short) 0x5678);
        pStruct.setShort(pOffset + 6, (short) 0x0001);
    }

    /** char name[80], NUL-terminated, truncated if needed. */
    private void writeName(Pointer pStruct, int pOffset) {
        byte[] lName = mDeviceName.getBytes(StandardCharsets.UTF_8);
        int lLength = Math.min(lName.length, UINPUT_MAX_NAME_SIZE - 1);
        pStruct.write(pOffset, lName, 0, lLength);
    }

    /**
     * An ioctl request: UNSIGNED, as C's unsigned long. In 32 bits, _IOR values such as
     * 0x8004552D do not fit a signed NativeLong.
     */
    private static NativeLong request(long pRequest) {
        return new NativeLong(pRequest, true);
    }

    private void ioctl(long pRequest, int pValue) throws IOException {
        check(LibC.INSTANCE.ioctl(mFileDescr, request(pRequest), pValue), "ioctl 0x"
                + Long.toHexString(pRequest));
    }

    private static void check(int pResult, String pWhat) throws IOException {
        if (pResult < 0) {
            throw new IOException("uinput " + pWhat + " failed : errno " + Native.getLastError());
        }
    }

    private void close() {
        LibC.INSTANCE.close(mFileDescr);
        mFileDescr = Integer.MIN_VALUE;
    }

    public void destroy() {
        if (mFileDescr < 0) {
            return;
        }

        LibC.INSTANCE.ioctl(mFileDescr, request(UI_DEV_DESTROY));
        close();
    }

    /** One input_event; the timestamp is left to 0, the kernel ignores it. */
    private void emit(int pType, int pCode, int pValue) {
        if (mFileDescr < 0) {
            return;
        }

        ByteBuffer lEvent = ByteBuffer.allocate(INPUT_EVENT_SIZE).order(ByteOrder.nativeOrder());
        lEvent.position(TIMEVAL_SIZE);
        lEvent.putShort((short) pType);
        lEvent.putShort((short) pCode);
        lEvent.putInt(pValue);
        if (LibC.INSTANCE.write(mFileDescr, lEvent.array(), new NativeLong(INPUT_EVENT_SIZE))
                .intValue() != INPUT_EVENT_SIZE) {
            System.out.println("uinput write failed : errno " + Native.getLastError());
        }
    }

    private static void sleepMicros(long pMicros) {
        LockSupport.parkNanos(pMicros * 1000L);
    }

    public void setAzerty(boolean azerty) {
        mIsAzerty = azerty;
    }
    public boolean isAzerty() {
        return mIsAzerty;
    }

    public void setUnicodeInputMethod(UnicodeInputMethod method) {
        mUnicodeInputMethod = method;
    }
    public UnicodeInputMethod getUnicodeInputMethod() {
        return mUnicodeInputMethod;
    }

    /** Same unit as the former wrapper (which slept pDelayMs * 100 microseconds). */
    public void delay(int pDelayMs) {
        sleepMicros(pDelayMs * 100L);
    }

    private void checkDeviceOk() {
        if (mFileDescr < 0) {
            throw new UnsupportedOperationException("Device not created");
        }
    }

    public void mouseMove(int relX, int relY) {
        checkDeviceOk();
        emit(EV_REL, REL_X, relX);
        emit(EV_REL, REL_Y, relY);
        emit(EV_SYN, SYN_REPORT, 0);
    }

    public void mouseWheel(int wheelAmt) {
        checkDeviceOk();
        emit(EV_REL, REL_WHEEL, wheelAmt);
        emit(EV_SYN, SYN_REPORT, 0);
    }

    public void mouseHWheel(int wheelAmt) {
        checkDeviceOk();
        emit(EV_REL, REL_HWHEEL, wheelAmt);
        emit(EV_SYN, SYN_REPORT, 0);
    }

    public void mouseDown(int uInputMouseButtonCode) {
        checkDeviceOk();
        emit(EV_KEY, uInputMouseButtonCode, 1);
        emit(EV_SYN, SYN_REPORT, 0);
    }

    public void mouseUp(int uInputMouseButtonCode) {
        checkDeviceOk();
        emit(EV_KEY, uInputMouseButtonCode, 0);
        emit(EV_SYN, SYN_REPORT, 0);
    }

    public void keyDown(int uInputKeyCode) {
        checkDeviceOk();
        emit(EV_KEY, uInputKeyCode, 1);
        emit(EV_SYN, SYN_REPORT, 0);
    }

    public void keyUp(int uInputKeyCode) {
        checkDeviceOk();
        emit(EV_KEY, uInputKeyCode, 0);
        emit(EV_SYN, SYN_REPORT, 0);
    }

    private void keyPress(int pKeyCode) {
        keyDown(pKeyCode);
        keyUp(pKeyCode);
    }

    /** Ctrl+Shift+U + hex code (IBus). Unchanged; disabled in InputSimulator for now. */
    public void keyPressUnicode(int unicodeChar) {
        checkDeviceOk();

        keyDown(UInputEventCode.KEY_LEFTCTRL);
        keyDown(UInputEventCode.KEY_LEFTSHIFT);
        keyPress(UInputEventCode.KEY_U);
        keyUp(UInputEventCode.KEY_LEFTSHIFT);
        keyUp(UInputEventCode.KEY_LEFTCTRL);

        if (mIsAzerty) {
            // "left shift" down again to reach the digits
            keyDown(UInputEventCode.KEY_LEFTSHIFT);
        }

        for (char lHexDigit : Integer.toHexString(unicodeChar).toUpperCase(Locale.ROOT).toCharArray()) {
            keyPress(hexDigitKey(lHexDigit));
        }

        if (mIsAzerty) {
            keyUp(UInputEventCode.KEY_LEFTSHIFT);
        }

        if (mUnicodeInputMethod == UnicodeInputMethod.CTRL_SHIFT_U_HEX_ENTER) {
            keyPress(UInputEventCode.KEY_ENTER);
        } else if (mUnicodeInputMethod == UnicodeInputMethod.CTRL_SHIFT_U_HEX_SPACE) {
            keyPress(UInputEventCode.KEY_SPACE);
        } else if (!mIsAzerty) {
            // CTRL_SHIFT_U_HEX_RELEASE_SHIFT: in AZERTY, releasing Shift above is enough
            keyPress(UInputEventCode.KEY_SPACE);
        }
    }

    private int hexDigitKey(char pHexDigit) {
        switch (pHexDigit) {
            case '0': return UInputEventCode.KEY_0;
            case '1': return UInputEventCode.KEY_1;
            case '2': return UInputEventCode.KEY_2;
            case '3': return UInputEventCode.KEY_3;
            case '4': return UInputEventCode.KEY_4;
            case '5': return UInputEventCode.KEY_5;
            case '6': return UInputEventCode.KEY_6;
            case '7': return UInputEventCode.KEY_7;
            case '8': return UInputEventCode.KEY_8;
            case '9': return UInputEventCode.KEY_9;
            case 'A': return mIsAzerty ? UInputEventCode.KEY_Q : UInputEventCode.KEY_A;
            case 'B': return UInputEventCode.KEY_B;
            case 'C': return UInputEventCode.KEY_C;
            case 'D': return UInputEventCode.KEY_D;
            case 'E': return UInputEventCode.KEY_E;
            default: return UInputEventCode.KEY_F;
        }
    }
}
