# Installing the server on macOS

The DRISS server runs on the computer you want to drive. On macOS, it types and moves the mouse
through system events, which needs the **Accessibility** permission.

## 1. Java

The server needs **Java 17 or later**. Check, in Terminal:

```bash
java -version
```

If the command offers to install Java, or says a version below 17, install a recent Java, for
example [Eclipse Temurin](https://adoptium.net/) (the `.pkg` installer, JRE or JDK).

## 2. The server

Download `driss-server-<version>.zip` from the
[Releases](https://github.com/boolgasoft/driss-remote-control-keyboard-mouse/releases) page (the app on the phone must come
from the same release), then unpack it (a double click on the zip in the Finder) and move the
folder where you like, for example into your home folder, renamed `driss`.

Keep the folder as it is: `driss.jar` needs `lib/` next to it.

## 3. Start the server

In Terminal:

```bash
java -jar ~/driss/driss.jar
```

Its icon appears in the **menu bar**: a double click opens its window, which shows the address
to type in the app. Closing that window stops the server. The server has no icon in the Dock.

## 4. The Accessibility permission

Without it, macOS **silently drops** what the server types and the mouse moves; the server's
log (button **Log** in its window) says the permission is missing.

Open **System Settings > Privacy & Security > Accessibility**, and allow the application that
starts the server: **Terminal** when you start it from Terminal, **java** when it starts on its
own (see below). If it is not in the list, add it with the **+** button. Then restart the
server.

**Where java is**: not `/usr/bin/java`, which only launches it, but the one inside the installed
Java. Terminal gives its path:

```bash
echo "$(/usr/libexec/java_home)/bin/java"
```

It depends on how Java was installed, for example:

- `/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home/bin/java` (Temurin installer);
- `/usr/local/Cellar/openjdk@17/17.0.12/libexec/openjdk.jdk/Contents/Home/bin/java` (Homebrew;
  `/opt/homebrew/Cellar/…` on Apple silicon).

The **+** button's window hides these folders. Two ways to reach it:

- the simplest: open its folder in the Finder, then **drag `java`** from there into the
  Accessibility list:
  ```bash
  open "$(/usr/libexec/java_home)/bin"
  ```
- or, in the window of the **+** button, press **Cmd + Shift + G**, paste the path, then
  **Open**.

## 5. Start it with the session

**Copy the block below whole, and paste it into Terminal**: the commands write the file
themselves. Do not type or paste its lines into the file with an editor: Terminal replaces
`$HOME` and `$(/usr/libexec/java_home)` by full paths as it writes the file; macOS, which reads
it at login, does not.

```bash
mkdir -p ~/Library/LaunchAgents
cat > ~/Library/LaunchAgents/drissserver.plist <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>Label</key>
    <string>drissserver</string>
    <key>ProgramArguments</key>
    <array>
        <string>$(/usr/libexec/java_home)/bin/java</string>
        <string>-jar</string>
        <string>$HOME/driss/driss.jar</string>
    </array>
    <key>RunAtLoad</key>
    <true/>
</dict>
</plist>
EOF
launchctl load ~/Library/LaunchAgents/drissserver.plist
```

`launchctl load` starts it once; it starts at each login afterwards.

Check: `grep -A2 ProgramArguments ~/Library/LaunchAgents/drissserver.plist` shows full paths,
without `$`, such as

```
        <string>/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home/bin/java</string>
```

Started this way, the server runs as that **java**: give it the Accessibility permission, at
the same path (see *Where java is* above). To stop starting it: `launchctl unload` with the
same path, then delete the file.

**After an update of Java**, its path may change (it holds the version number, with Homebrew for
instance): the server then no longer starts. Run `launchctl unload` as above, run the block
again, and give the new **java** the Accessibility permission.

Start it only once: a second server finds its port taken and says so in its window
("Port 64788 unavailable").

## On a Mac

- The phone shows **⌘** in place of Ctrl in its bottom row, when the server runs on a Mac.
- macOS keeps **F11** for itself (Show Desktop): it never reaches the application.
- Macs have no **Insert** key: the phone's Insert does nothing there.
- **The input source**: when you switch it on the Mac, the phone offers the matching keyboard.

Something does not work: see [Troubleshooting](troubleshooting.md).
