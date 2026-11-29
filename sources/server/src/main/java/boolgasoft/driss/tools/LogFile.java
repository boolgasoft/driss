package boolgasoft.driss.tools;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The server log: everything written on System.out and System.err goes into
 * driss.log, in a folder of the temporary directory, each line starting with the time.
 * The size is capped by rotation: past MAX_SIZE, driss.log becomes driss.log.1 (the
 * previous one is deleted) and a new driss.log starts -- never more than twice MAX_SIZE.
 *
 * Privacy: a log is saved and sent for troubleshooting, so it must never hold what the
 * user types (a password character, a scancode): log the fact, not the character.
 */
public final class LogFile {

    private static final long MAX_SIZE = 512 * 1024;

    private static File mFile;
    private static File mPrevFile;
    private static OutputStream mOut;
    private static long mSize;
    private static boolean mLineStart = true;
    private static final Object LOCK = new Object();

    private LogFile() {
        //noop
    }

    /**
     * Sends System.out and System.err to the log, and only there: to call first thing in
     * main (after SingleInstance). If the log cannot be written, the console is kept.
     */
    public static void install() {
        File lDir = directory();
        try {
            Files.createDirectories(lDir.toPath());
            synchronized (LOCK) {
                mFile = new File(lDir, "driss.log");
                mPrevFile = new File(lDir, "driss.log.1");
                open();
            }
            PrintStream lStream = new PrintStream(new LineStream(), true, StandardCharsets.UTF_8);
            System.setOut(lStream);
            System.setErr(lStream);
        } catch (IOException e) {
            mFile = null;
            System.err.println("log file not available, console kept: " + e);
            return;
        }
        System.out.println("---- log started "
                + new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date()) + " ----");
    }

    /**
     * The server's folder for its log and its lock (SingleInstance), in the temporary
     * directory. Per user: on Linux, /tmp is shared by all the users. Not created here.
     */
    public static File directory() {
        String lUser = System.getProperty("user.name", "user").replaceAll("[^A-Za-z0-9._-]", "_");
        return new File(System.getProperty("java.io.tmpdir"), "driss-" + lUser);
    }

    /** The log file, or null if the console is used. */
    public static File getFile() {
        return mFile;
    }

    /** The whole log, the rotated part first; empty if there is none. */
    public static String read() throws IOException {
        if (mFile == null) {
            return "";
        }
        synchronized (LOCK) {
            ByteArrayOutputStream lBytes = new ByteArrayOutputStream();
            if (mPrevFile.isFile()) {
                lBytes.write(Files.readAllBytes(mPrevFile.toPath()));
            }
            if (mFile.isFile()) {
                lBytes.write(Files.readAllBytes(mFile.toPath()));
            }
            return lBytes.toString(StandardCharsets.UTF_8);
        }
    }

    /**
     * Empties the log, the rotated part too, to start a test on an empty log. A first line
     * says it was cleared, with the date (the following lines only carry the time).
     */
    public static void clear() throws IOException {
        if (mFile == null) {
            return;
        }
        synchronized (LOCK) {
            mOut.close();
            Files.deleteIfExists(mPrevFile.toPath());
            mOut = new FileOutputStream(mFile, false);
            mSize = 0;
            mLineStart = true;
        }
        System.out.println("---- log cleared "
                + new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date()) + " ----");
    }

    private static void open() throws IOException {
        mOut = new FileOutputStream(mFile, true);
        mSize = mFile.length();
    }

    /** Past MAX_SIZE, at a line start: driss.log becomes driss.log.1, and a new one starts. */
    private static void rotateIfNeeded() {
        if (mSize < MAX_SIZE) {
            return;
        }
        try {
            mOut.close();
            Files.deleteIfExists(mPrevFile.toPath());
            if (!mFile.renameTo(mPrevFile)) {
                Files.deleteIfExists(mFile.toPath());   // never above the cap
            }
            open();
        } catch (IOException e) {
            // nowhere to report it: the log goes on in the file as it is, if still open
        }
    }

    /** The bytes of the PrintStream, the time added at each line start. */
    private static final class LineStream extends OutputStream {

        private final SimpleDateFormat mTimeFormat = new SimpleDateFormat("HH:mm:ss ", Locale.ROOT);

        @Override
        public void write(int pByte) throws IOException {
            write(new byte[] { (byte) pByte }, 0, 1);
        }

        @Override
        public void write(byte[] pBytes, int pOff, int pLen) throws IOException {
            synchronized (LOCK) {
                int lEnd = pOff + pLen;
                int lStart = pOff;
                for (int i = pOff; i < lEnd; i++) {
                    if (mLineStart) {
                        rotateIfNeeded();
                        writeRaw(mTimeFormat.format(new Date()).getBytes(StandardCharsets.US_ASCII));
                        mLineStart = false;
                    }
                    if (pBytes[i] == '\n') {
                        writeRaw(pBytes, lStart, i + 1 - lStart);
                        lStart = i + 1;
                        mLineStart = true;
                    }
                }
                if (lStart < lEnd) {
                    writeRaw(pBytes, lStart, lEnd - lStart);
                }
            }
        }

        private void writeRaw(byte[] pBytes) throws IOException {
            writeRaw(pBytes, 0, pBytes.length);
        }

        private void writeRaw(byte[] pBytes, int pOff, int pLen) throws IOException {
            mOut.write(pBytes, pOff, pLen);
            mSize += pLen;
        }
    }
}
