# Troubleshooting

Find your case by what you see. The server's **log** (button **Log** in its window) often says
what is wrong.

## The server does not start

- **Nothing happens on a double click on `driss.jar`** (Windows): the double click uses the Java
  associated with `.jar` files, often too old. Start it as described in
  [Installing on Windows](install-windows.md).
- **`UnsupportedClassVersionError`**: the Java that runs it is older than 17. `java -version`
  says which one; install Java 17 or later, or give the full path of a newer `java`.
- **"JNA could not be loaded"** in the log: `lib/` is not next to `driss.jar`. Unpack the zip
  again and keep its folder as it is.

## No icon

- **GNOME** has no notification area: the server runs without an icon. Open its window from the
  app: **menu ⋮ > Bring server to front**.
- **Windows** may hide it behind the **^** arrow of the notification area.

## The app cannot connect

The app says **Connection refused**, or nothing happens.

1. **Is the server listening?** Its window says *Listening*. *Port … unavailable*: another
   program uses the port, often a second DRISS server; stop it. *No network found*: the computer
   is not connected.
2. **The address**: type the one shown in the server's window. If it shows several, take the one
   of the network the phone is on.
3. **The port**: the same in the server's window and in the app (`64788` by default).
4. **The same network**: the phone and the computer must be on the same network. A **guest
   Wi-Fi** often keeps its devices from seeing each other; so may a **VPN** on the phone.
5. **A firewall** on the computer:
   - **Windows**: allow Java on private networks, and set your network as private (see
     [Installing on Windows](install-windows.md)). Typical sign: the server says *Listening*, and
     the app never connects;
   - **Linux** with a firewall (ufw…): open the port, for example `sudo ufw allow 64788/tcp`;
   - **macOS**: if the firewall is on, allow incoming connections for java.
6. **Android 17 and later**: the app needs access to the local network; a banner above the
   touchpad offers to **Allow** it.

Other messages:

| Message | What to do |
|---|---|
| Wrong password | type the server's password in the app (menu ⋮ > Remote computers, long press > Edit) |
| The server is too old | update the server, from the same release as the app |
| This app is too old | update the app, from the same release as the server |

## Connected, but nothing is typed and the pointer does not move

- **Linux**: the server has no access to `/dev/uinput`; its log says so. See
  [Installing on Linux](install-linux.md).
- **macOS**: the **Accessibility** permission is missing; its log says so. See
  [Installing on macOS](install-macos.md).
- **Windows**: a window **running as administrator** is in front, possibly one that raised
  itself without asking. **Menu ⋮ > Bring server to front** takes back control; to reach such
  windows, run the server as administrator. See [Installing on Windows](install-windows.md).
- **Windows**: the **lock screen** or a **UAC prompt** is shown. Windows does not let simulated
  input reach them, as administrator or not.

## Wrong characters

- **Check the layouts.** The computer types each character with its active layout: what is
  typed is right whatever the phone's layout, *if* the computer's layout can type it. Keys it
  cannot type are **dimmed** on the phone.
- **"The remote computer could not tell what its keyboard types"**: the server cannot read the
  computer's layout. It happens through a **remote desktop**, in a **virtual machine**, under
  **Wayland outside GNOME** (KDE…). There, the server keeps the last layout it knew: set the
  computer's layout before, or choose the phone's layout by hand (menu ⋮ > My layouts).
- **Korean**: the input method has two modes, hangul and Latin; check which one is on. Switch it
  from the phone with a long press on the space bar. On Linux, only **IBus** is followed, not
  fcitx5.
- To check a layout completely: **Log > File > Check the keyboard…** in the server (see
  [The server](server.md)).

## Some keys or combinations do nothing

The system or the desktop keeps them for itself; they never reach the application:

- **Windows**: Ctrl + Alt + Del, ⊞ + L;
- **macOS**: F11 (Show Desktop); Macs have no Insert key;
- **GNOME**: Meta + F12, and other shortcuts of the desktop;
- your own desktop shortcuts, wherever they are set.

## A remote desktop, a virtual machine

A server running on the host does not drive a **virtual machine's window**: the virtual machine
ignores simulated input. **Run the server inside the virtual machine.** The same goes for a
remote desktop window: run the server on the remote computer. A **VNC client** (TigerVNC…), on
the other hand, takes what DRISS types; the layout is then the remote computer's.

## Still stuck

Open an [issue](https://github.com/boolgasoft/driss-remote-control-keyboard-mouse/issues) with: the versions (the app: Settings >
About; the server: its window), the computer's system and desktop, the phone and its Android
version, what you did, what happened, and the server's log (Log > File > Copy all).
