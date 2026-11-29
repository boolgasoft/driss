package boolgasoft.driss.device;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * A watching command (gsettings monitor, dbus-monitor) that must never outlive the server,
 * even killed outright (kill -9) or crashed.
 *
 * Started through a relay: sh -c '<command> & P=$!; read _; kill $P'. The relay's input is a
 * pipe held open by the server: when the server stops it -- or dies in any way, the system
 * then closing the pipe -- "read" returns and the relay kills the command. The command
 * itself runs in the background, its input from /dev/null: it cannot take the pipe.
 *
 * Unix only. The output is read line by line on a daemon thread.
 */
final class RelayedProcess {

    private final Process mRelay;
    private final OutputStream mPipe;

    private RelayedProcess(Process pRelay) {
        mRelay = pRelay;
        mPipe = pRelay.getOutputStream();
    }

    /**
     * Starts pShellCommand (a shell command line, quoted by the caller) and hands each line
     * of its output to pLines; null if it cannot start.
     */
    static RelayedProcess start(String pName, String pShellCommand, Consumer<String> pLines) {
        try {
            Process lRelay = new ProcessBuilder("sh", "-c", pShellCommand + " & P=$!; read _; kill $P")
                    .redirectErrorStream(true).start();
            RelayedProcess lResult = new RelayedProcess(lRelay);
            Thread lReader = new Thread(() -> {
                try (BufferedReader lIn = new BufferedReader(
                        new InputStreamReader(lRelay.getInputStream(), StandardCharsets.UTF_8))) {
                    String lLine;
                    while ((lLine = lIn.readLine()) != null) {
                        pLines.accept(lLine);
                    }
                } catch (Exception e) {
                    // the relay stopped
                }
            }, pName);
            lReader.setDaemon(true);
            lReader.start();
            return lResult;
        } catch (Exception e) {
            System.out.println(pName + ": not started (" + e + ")");
            return null;
        }
    }

    /**
     * Closes the pipe: the relay kills the command and ends. Never destroy the relay right
     * away: killed before its "kill $P", it would leave the command running (seen with
     * dbus-monitor) -- only the relay's own process is destroyed, not its children.
     */
    void stop() {
        try {
            mPipe.close();
        } catch (Exception e) {
            // already closed
        }
        try {
            if (!mRelay.waitFor(2, TimeUnit.SECONDS)) {
                System.out.println("a watching command's relay did not end: destroyed");
                mRelay.destroy();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            mRelay.destroy();
        }
    }
}
