package boolgasoft.driss.device;

import com.sun.jna.Callback;
import com.sun.jna.CallbackThreadInitializer;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Runs a task on macOS's MAIN thread (thread 0, AppKit's) and waits for it. The input source
 * services (TIS..., TSM...) must be called there: macOS 14 kills the process otherwise (seen:
 * SIGILL in _dispatch_assert_queue_fail, under TSMGetInputSourceProperty). The task
 * goes to the main queue -- serviced by AWT's event loop, or by the Java launcher's run loop.
 *
 * One task at a time (synchronized): callers wait for theirs.
 */
final class MacMainThread {

    private interface Dispatch extends Library {

        Dispatch INSTANCE = Native.load("System", Dispatch.class);

        void dispatch_async_f(Pointer pQueue, Pointer pContext, DispatchFunction pWork);
    }

    private interface DispatchFunction extends Callback {

        void invoke(Pointer pContext);
    }

    /** dispatch_get_main_queue() is a macro: the address of this symbol. */
    private static final Pointer MAIN_QUEUE =
            NativeLibrary.getInstance("System").getGlobalVariableAddress("_dispatch_main_q");

    private static volatile Supplier<String> sTask;
    private static volatile String sResult;
    private static volatile CountDownLatch sDone;

    /** Kept in a field: the native side may call it after a timeout, it must not be collected. */
    private static final DispatchFunction RUN = pContext -> {
        try {
            sResult = sTask.get();
        } catch (Throwable e) {
            sResult = "error:" + e.getClass().getSimpleName();
        }
        CountDownLatch lDone = sDone;
        if (lDone != null) {
            lDone.countDown();
        }
    };

    /*
     * JNA attaches the main thread to the JVM to run the callback, then DETACHES it by
     * default. If AWT has not attached that thread itself yet, it may use it while JNA's
     * attachment lasts, and crash once detached (seen on macOS 14: SIGSEGV in AWT's setBusy,
     * "current thread is native thread" -- without Robot, AWT starts later). Never
     * detach.
     */
    static {
        Native.setCallbackThreadInitializer(RUN, new CallbackThreadInitializer(true, false, null));
    }

    private MacMainThread() {
    }

    /** The task's result, or "timeout" if the main thread did not run it in time. */
    static synchronized String call(Supplier<String> pTask, long pTimeoutMs) {
        try {
            CountDownLatch lDone = new CountDownLatch(1);
            sTask = pTask;
            sDone = lDone;
            Dispatch.INSTANCE.dispatch_async_f(MAIN_QUEUE, null, RUN);
            if (!lDone.await(pTimeoutMs, TimeUnit.MILLISECONDS)) {
                return "timeout";
            }
            return sResult;
        } catch (Throwable e) {
            return "error:" + e.getClass().getSimpleName();
        }
    }
}
