# Installing the server on Windows

The DRISS server runs on the computer you want to drive. On Windows 10 and 11, it types and moves
the mouse as a physical keyboard and mouse would.

## 1. Java

The server needs **Java 17 or later**. Check, in a command prompt (Windows key, type `cmd`,
Enter):

```
java -version
```

This shows only the Java found by default. A computer often holds several (Android Studio,
NetBeans… bring their own), and the one found by default may be old. To list them all, with
their version, in **PowerShell** (Windows key, type `PowerShell`, Enter):

```powershell
Get-ChildItem "C:\Program Files", "C:\Program Files (x86)", "$env:LOCALAPPDATA" -Filter java.exe -Recurse -ErrorAction SilentlyContinue | ForEach-Object { "{0,-16} {1}" -f $_.VersionInfo.ProductVersion, $_.FullName }
```

Choose one of version 17 or later, and note its folder: its `javaw.exe`, used in section 3, is
in the same `bin` folder as the `java.exe` listed.

If there is none, install a recent Java, for example [Eclipse Temurin](https://adoptium.net/)
(the JRE is enough).

## 2. The server

Download `driss-server-<version>.zip` from the
[Releases](https://github.com/boolgasoft/driss-remote-control-keyboard-mouse/releases) page (the app on the phone must come
from the same release), extract it (right click > Extract all), then move the folder that holds
`driss.jar` into `C:\Program Files`, named `DRISS`: `C:\Program Files\DRISS\driss.jar`.
Windows asks for an administrator's confirmation, once.

Keep the folder as it is: `driss.jar` needs `lib\` next to it.

Why `Program Files`: only an administrator can change what is there. That matters as soon as
the server runs as administrator (see below): started from a folder you can write to, any
program running with your ordinary rights could replace one of its files, and run as
administrator at your next logon. The server writes nothing in its folder (its log goes to the
temporary folder, its settings to your user registry), so it runs there as it is. To update
it, replace the folder the same way.

## 3. Start the server

**Do not double-click `driss.jar`**: Windows then uses the Java associated with `.jar` files,
often an old one, and the server fails without a word.

Make a shortcut instead (right click on the desktop > New > Shortcut), with this target:

```
"C:\Path\To\Java\bin\javaw.exe" -jar "C:\Program Files\DRISS\driss.jar"
```

`C:\Path\To\Java\bin` is the `bin` folder of the Java chosen in section 1. `javaw` is the Java
without a console window.

At the first start, **Windows Defender Firewall** asks whether Java may communicate on networks:
allow it on **private networks**. Your home network must be set as private (Settings > Network
& internet > your connection > Private network).

The server's icon appears in the notification area (it may be hidden behind the ^ arrow): a
double click opens its window, which shows the address to type in the app. Closing that window
stops the server.

## 4. Start it with the session

Put the shortcut in the **Startup** folder: Windows key + R, type `shell:startup`, Enter, then
copy the shortcut there. The server will start each time you log in.

Start it only once: a second server finds its port taken and says so in its window
("Port 64788 unavailable").

## Windows running as administrator

Windows does not let a program type into a window that runs with higher rights than its own.
Started normally, the DRISS server therefore **cannot reach windows running as administrator**:
the keyboard and the mouse stop there, without a message.

**Some of these windows raise themselves, without asking.** No UAC prompt appears, nothing says
the window runs as administrator: Windows elevates it on its own. For example, right click >
Properties on a network connection, in the network connections of the Control Panel. As long as
such a window is in front, **DRISS seems frozen**: the pointer no longer moves, the keys do
nothing. Close it with the physical mouse if there is one.

Without a physical keyboard or mouse, take back control from the app: **menu ⋮ > Bring server
to front**. The server's window comes in front of the raised one, and DRISS works again. This
does not close the raised window, but it lets you go on: open a command prompt, for example, or
restart the server as administrator. A window that raises itself
is the sign that the server should run as administrator.

The way out: **run the server as administrator** too (right click on the shortcut > Run as
administrator; or, for every start, the shortcut's Properties > Advanced > Run as
administrator).

To start it as administrator with the session, the Startup folder does not do: Windows does not
start a program that asks for administrator rights at logon. Use the **Task Scheduler** instead
(Windows key, type `Task Scheduler`): Create Task…, then

- **General**: tick *Run with highest privileges*;
- **Triggers**: New… > *At log on*, your account;
- **Actions**: New… > *Start a program*: the path of `javaw.exe`, arguments
  `-jar "C:\Program Files\DRISS\driss.jar"`;
- **Conditions**: untick *Start the task only if the computer is on AC power* (on a laptop).

Then remove the shortcut from the Startup folder, to keep a single server.

Even then, some things stay out of reach, by Windows' own design:

- the **secure desktop**: the UAC prompt ("Do you want to allow this app…") and the lock screen;
- **Ctrl + Alt + Del** and **⊞ + L**: Windows keeps them for itself; DRISS cannot send them.

## What DRISS follows on Windows

**The input language**: when you switch it on the computer, the phone offers the matching
keyboard. **The Korean input method** (hangul or Latin) is followed too, and can be switched
from the phone.

Something does not work: see [Troubleshooting](troubleshooting.md).
