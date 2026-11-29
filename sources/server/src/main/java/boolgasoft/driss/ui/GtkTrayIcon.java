package boolgasoft.driss.ui;

import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

import javax.swing.SwingUtilities;

import com.sun.jna.Callback;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.NativeLong;
import com.sun.jna.Pointer;
import com.sun.jna.platform.unix.LibCAPI;

/**
 * The icon in the notification area under Linux, through GtkStatusIcon (GTK 3, by JNA).
 *
 * Java's own tray icon (XEmbed) fixes its window at 24 x 24, whatever the slot the panel
 * gives: the image is drawn small, in the top left corner of a larger slot. GtkStatusIcon
 * is what panels such as LXDE's expect: GTK tells the size of the slot (size-changed), and
 * the image is drawn at that size.
 *
 * GTK runs on a thread of its own, in its own main loop; nothing else in the server uses GTK
 * (Swing stays in Metal). Every GTK call is made on that thread: from another one, through
 * g_idle_add. What the user does comes back to Swing through invokeLater.
 *
 * Deprecated in GTK 3 and gone from GTK 4, but present in the distributions the server runs
 * on (Debian 12, Raspberry Pi OS). Without it, create() fails and the caller falls back on
 * Java's tray icon.
 */
final class GtkTrayIcon {

    /** Time given to GTK to start, before falling back on Java's tray icon. */
    private static final long START_TIMEOUT_S = 5;

    /** Before the panel says the size of its slot. */
    private static final int DEFAULT_SIZE = 24;

    /** GdkEventType of a double click (GDK_2BUTTON_PRESS). */
    private static final int GDK_2BUTTON_PRESS = 5;

    private static final int GDK_COLORSPACE_RGB = 0;

    /**
     * GTK takes UTF-8 only; JNA's default is the system's encoding -- Latin-9 on a system
     * (fr_FR@euro), where the "à" of the tooltip was refused.
     */
    private static final Map<String, Object> UTF8 = Map.of(Library.OPTION_STRING_ENCODING, "UTF-8");

    // ------------------------------------------------------------------------------------
    // GTK, GDK, GObject, GLib, Xlib: what is used of them. gboolean is an int (0 or 1):
    // JNA's boolean would give -1.

    private interface Gtk extends Library {

        Gtk INSTANCE = Native.load("gtk-3", Gtk.class, UTF8);

        void gtk_disable_setlocale();

        int gtk_init_check(Pointer pArgc, Pointer pArgv);

        void gtk_main();

        void gtk_main_quit();

        Pointer gtk_status_icon_new();

        void gtk_status_icon_set_from_pixbuf(Pointer pIcon, Pointer pPixbuf);

        void gtk_status_icon_set_title(Pointer pIcon, String pTitle);

        void gtk_status_icon_set_tooltip_text(Pointer pIcon, String pText);

        void gtk_status_icon_set_visible(Pointer pIcon, int pVisible);
    }

    private interface Gdk extends Library {

        Gdk INSTANCE = Native.load("gdk-3", Gdk.class, UTF8);

        void gdk_set_allowed_backends(String pBackends);
    }

    private interface GdkPixbuf extends Library {

        GdkPixbuf INSTANCE = Native.load("gdk_pixbuf-2.0", GdkPixbuf.class, UTF8);

        Pointer gdk_pixbuf_new_from_bytes(Pointer pData, int pColorspace, int pHasAlpha, int pBitsPerSample,
                int pWidth, int pHeight, int pRowstride);
    }

    private interface GObject extends Library {

        GObject INSTANCE = Native.load("gobject-2.0", GObject.class, UTF8);

        NativeLong g_signal_connect_data(Pointer pInstance, String pSignal, Callback pHandler, Pointer pData,
                Pointer pDestroyData, int pFlags);

        void g_object_unref(Pointer pObject);
    }

    private interface GLib extends Library {

        GLib INSTANCE = Native.load("glib-2.0", GLib.class, UTF8);

        Pointer g_bytes_new(byte[] pData, LibCAPI.size_t pSize);

        void g_bytes_unref(Pointer pBytes);

        int g_idle_add(SourceFunc pFunction, Pointer pData);

        int g_setenv(String pName, String pValue, int pOverwrite);
    }

    private interface Xlib extends Library {

        Xlib INSTANCE = Native.load("X11", Xlib.class);

        /** Both take and return a function pointer: kept as such, never called from Java. */
        Pointer XSetErrorHandler(Pointer pHandler);

        Pointer XSetIOErrorHandler(Pointer pHandler);
    }

    private interface SourceFunc extends Callback {
        int invoke(Pointer pData);
    }

    private interface SizeChanged extends Callback {
        int invoke(Pointer pIcon, int pSize, Pointer pData);
    }

    private interface ButtonPress extends Callback {
        int invoke(Pointer pIcon, Pointer pEvent, Pointer pData);
    }

    // ------------------------------------------------------------------------------------

    /** The image at a given size in pixels, square. */
    private final IntFunction<BufferedImage> mImages;
    private final String mTitle;
    private final String mTooltip;
    private final Runnable mOnDoubleClick;

    /** Touched on the GTK thread only. */
    private Pointer mIcon;
    private int mSize;

    // Held here: GTK keeps only their address, and JNA frees a callback no longer referenced.
    private final SizeChanged mSizeChanged = (pIcon, pSize, pData) -> {
        if (pSize > 0 && pSize != mSize) {
            setImage(pSize);
        }
        return 1;
    };
    private final ButtonPress mButtonPress;
    private final SourceFunc mClose = pData -> {
        if (mIcon != null) {
            Gtk.INSTANCE.gtk_status_icon_set_visible(mIcon, 0);
            GObject.INSTANCE.g_object_unref(mIcon);
            mIcon = null;
        }
        Gtk.INSTANCE.gtk_main_quit();
        return 0;
    };

    private GtkTrayIcon(IntFunction<BufferedImage> pImages, String pTitle, String pTooltip, Runnable pOnDoubleClick) {
        mImages = pImages;
        mTitle = pTitle;
        mTooltip = pTooltip;
        mOnDoubleClick = pOnDoubleClick;
        mButtonPress = (pIcon, pEvent, pData) -> {
            // GdkEventButton begins with its type
            if (pEvent != null && pEvent.getInt(0) == GDK_2BUTTON_PRESS) {
                SwingUtilities.invokeLater(mOnDoubleClick);
            }
            return 0;
        };
    }

    /**
     * Starts GTK and shows the icon. AWT must be started first: its X error handlers are kept.
     *
     * @param pImages the image at a size in pixels
     * @param pOnDoubleClick run on Swing's thread
     * @return null when GTK 3 cannot be used: the caller falls back on Java's tray icon
     */
    static GtkTrayIcon create(IntFunction<BufferedImage> pImages, String pTitle, String pTooltip,
            Runnable pOnDoubleClick) {
        GtkTrayIcon lTray = new GtkTrayIcon(pImages, pTitle, pTooltip, pOnDoubleClick);
        CountDownLatch lStarted = new CountDownLatch(1);
        boolean[] lOk = new boolean[1];

        Thread lThread = new Thread(() -> {
            try {
                lOk[0] = lTray.start();
            } catch (Throwable e) {
                // a library missing (UnsatisfiedLinkError), a function missing: no GTK 3 here
                System.out.println("GTK tray icon unavailable: " + e);
            }
            lStarted.countDown();
            if (lOk[0]) {
                Gtk.INSTANCE.gtk_main();
            }
        }, "GTK tray icon");
        lThread.setDaemon(true);
        lThread.start();

        try {
            if (!lStarted.await(START_TIMEOUT_S, TimeUnit.SECONDS)) {
                System.out.println("GTK tray icon: GTK did not start in time");
                return null;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
        return lOk[0] ? lTray : null;
    }

    /** On the GTK thread. */
    private boolean start() {
        // GtkStatusIcon is X11 only; the server runs on X11 (or XWayland, as AWT).
        Gdk.INSTANCE.gdk_set_allowed_backends("x11");
        // The locale of the process is the JVM's: GTK must not change it.
        Gtk.INSTANCE.gtk_disable_setlocale();
        // No accessibility bridge for this GTK: it serves an icon only (the windows are
        // Swing's), and under GNOME the bridge wrote "atk-bridge: get_device_events_reply:
        // unknown signature" on the console.
        GLib.INSTANCE.g_setenv("NO_AT_BRIDGE", "1", 1);

        // GDK installs its own X error handlers, for the whole process: AWT's are given back,
        // as Java itself does when it loads GTK.
        Pointer lErrorHandler = Xlib.INSTANCE.XSetErrorHandler(null);
        Pointer lIoErrorHandler = Xlib.INSTANCE.XSetIOErrorHandler(null);
        int lInit;
        try {
            lInit = Gtk.INSTANCE.gtk_init_check(null, null);
        } finally {
            Xlib.INSTANCE.XSetErrorHandler(lErrorHandler);
            Xlib.INSTANCE.XSetIOErrorHandler(lIoErrorHandler);
        }
        if (lInit == 0) {
            System.out.println("GTK tray icon: gtk_init_check failed");
            return false;
        }

        mIcon = Gtk.INSTANCE.gtk_status_icon_new();
        if (mIcon == null) {
            return false;
        }
        Gtk.INSTANCE.gtk_status_icon_set_title(mIcon, mTitle);
        Gtk.INSTANCE.gtk_status_icon_set_tooltip_text(mIcon, mTooltip);
        GObject.INSTANCE.g_signal_connect_data(mIcon, "size-changed", mSizeChanged, null, null, 0);
        GObject.INSTANCE.g_signal_connect_data(mIcon, "button-press-event", mButtonPress, null, null, 0);
        setImage(DEFAULT_SIZE);
        Gtk.INSTANCE.gtk_status_icon_set_visible(mIcon, 1);
        return true;
    }

    /** On the GTK thread: the image drawn at the size of the slot, as GTK wants it. */
    private void setImage(int pSize) {
        BufferedImage lImage = mImages.apply(pSize);
        int lWidth = lImage.getWidth();
        int lHeight = lImage.getHeight();

        // GdkPixbuf: RGBA, 8 bits each, not premultiplied, rows packed
        byte[] lData = new byte[lWidth * lHeight * 4];
        int lIdx = 0;
        for (int lY = 0; lY < lHeight; lY++) {
            for (int lX = 0; lX < lWidth; lX++) {
                int lArgb = lImage.getRGB(lX, lY);
                lData[lIdx++] = (byte) (lArgb >> 16);
                lData[lIdx++] = (byte) (lArgb >> 8);
                lData[lIdx++] = (byte) lArgb;
                lData[lIdx++] = (byte) (lArgb >>> 24);
            }
        }

        // g_bytes_new copies the data: nothing to keep alive on the Java side
        Pointer lBytes = GLib.INSTANCE.g_bytes_new(lData, new LibCAPI.size_t(lData.length));
        Pointer lPixbuf = GdkPixbuf.INSTANCE.gdk_pixbuf_new_from_bytes(lBytes, GDK_COLORSPACE_RGB, 1, 8,
                lWidth, lHeight, lWidth * 4);
        GLib.INSTANCE.g_bytes_unref(lBytes);
        Gtk.INSTANCE.gtk_status_icon_set_from_pixbuf(mIcon, lPixbuf);
        GObject.INSTANCE.g_object_unref(lPixbuf);
        mSize = pSize;
    }

    /** Hides the icon and ends GTK's loop. From any thread. */
    void close() {
        GLib.INSTANCE.g_idle_add(mClose, null);
    }
}
