# Installing the server on Linux

The DRISS server runs on the computer you want to drive. On Linux, it types and moves the mouse
through the kernel (`/dev/uinput`): it works under X11 and Wayland alike, on any desktop.

## 1. Java

The server needs **Java 17 or later**. Check:

```bash
java -version
```

If the command is missing, or says a version below 17, install Java from your distribution. On
Debian, Ubuntu and Raspberry Pi OS:

```bash
sudo apt install default-jre
```

## 2. The server

Download `driss-server-<version>.zip` from the
[Releases](https://github.com/boolgasoft/driss-remote-control-keyboard-mouse/releases) page (the app on the phone must come
from the same release), then unpack it where you like, for example in your home folder:

```bash
unzip driss-server-<version>.zip
mv driss-server-<version> ~/driss
```

Keep the folder as it is: `driss.jar` needs `lib/` next to it.

## 3. Access to `/dev/uinput`

By default, only root can open `/dev/uinput`. Without access, the server starts but **types
nothing and does not move the mouse**; its log (button **Log** in its window) says so.

**Before you do it: what you are granting.** Members of the `uinput` group can create a virtual
keyboard and mouse. That is what DRISS needs, but the right is yours, not DRISS's: **any
program you run** gets it too, and could type in any window, a terminal where you ran `sudo`
included. It does **not** let a program read what you type, nor become root. ydotool, Steam
Input or input-remapper ask for the same access.

Give it once, with a group of its own:

```bash
echo uinput | sudo tee /etc/modules-load.d/uinput.conf
echo 'KERNEL=="uinput", SUBSYSTEM=="misc", GROUP="uinput", MODE="0660", OPTIONS+="static_node=uinput"' | sudo tee /etc/udev/rules.d/99-uinput.rules
sudo groupadd -f uinput && sudo usermod -aG uinput "$USER"
```

Then **restart the computer** (`sudo reboot`), or at least log out and in again, for the group
to apply.
Check:

```bash
ls -l /dev/uinput     # crw-rw---- 1 root uinput ...
id                    # the list includes uinput
```

What these lines do:

1. load the `uinput` module at every startup;
2. give `/dev/uinput` to the `uinput` group, each time it is created
   (`static_node=uinput` covers the one created at startup, before the module is loaded);
3. create that group and put you in it.

Things to know:

- **Copy the rule exactly.** A single typo (`=` instead of `==`, `OPTION` instead of
  `OPTIONS`) makes udev ignore the whole line, without any message.
- **Keep your own rule in `/etc/udev/rules.d/`**, even if access already seems to work: a rule
  that comes with a package can disappear with an update.
- **Do not use the `input` group** for this: it also lets its members *read* every keyboard and
  mouse, that is, record what is typed.

Anyone who can write to `/dev/uinput` can type anything in any session, and the DRISS server
opens that to the network: change its password (see [Security](security.md)).

### Undoing it

```bash
sudo gpasswd -d "$USER" uinput
sudo rm /etc/udev/rules.d/99-uinput.rules /etc/modules-load.d/uinput.conf
sudo groupdel uinput
```

Then restart the computer: `sudo reboot`.

## 4. Start the server

```bash
java -jar ~/driss/driss.jar
```

Its icon appears in the notification area of the panel: a double click opens its window, which
shows the address to type in the app. Closing that window stops the server.

**GNOME has no notification area**: the server then runs without an icon. Its window opens from
the app, once connected (menu ⋮ > Bring server to front).

## 5. Start it with the session

On a computer without a keyboard, the server should start on its own.

**Copy each block below whole, and paste it into a terminal**: the commands write the file
themselves. Do not open the file in an editor to type or paste the lines into it: the terminal
replaces `$HOME` and `$(command -v java)` by full paths as it writes the file; the session that
reads the file later does not, and then finds nothing to start.

**LXDE** (Raspberry Pi OS, LXDE on Debian): a line in the session's `autostart` file. Its
folder is `LXDE-pi` on Raspberry Pi OS, `LXDE` elsewhere: set `d` accordingly.

```bash
d=LXDE-pi        # Raspberry Pi OS; LXDE on Debian: d=LXDE
mkdir -p ~/.config/lxsession/$d
[ -f ~/.config/lxsession/$d/autostart ] || cp /etc/xdg/lxsession/$d/autostart ~/.config/lxsession/$d/
echo "@$(command -v java) -jar $HOME/driss/driss.jar" >> ~/.config/lxsession/$d/autostart
```

Check: `tail -1 ~/.config/lxsession/$d/autostart` shows full paths, without `$`, such as

```
@/usr/lib/jvm/java-17-openjdk-amd64/bin/java -jar /home/you/driss/driss.jar
```

The copy matters: a new, empty `autostart` file would replace the system one, and the panel and
the desktop would no longer start.

**GNOME, and most other desktops**:

```bash
mkdir -p ~/.config/autostart
cat > ~/.config/autostart/driss.desktop <<EOF
[Desktop Entry]
Type=Application
Name=DRISS server
Exec=$(command -v java) -jar $HOME/driss/driss.jar
X-GNOME-Autostart-enabled=true
EOF
```

Check: `grep Exec ~/.config/autostart/driss.desktop` shows full paths, without `$`, such as

```
Exec=/usr/lib/jvm/java-17-openjdk-amd64/bin/java -jar /home/you/driss/driss.jar
```

These commands write the **full path** of the `java` your terminal finds (`$(command -v java)`):
the session that starts the server does not read `~/.bashrc`, and may not find `java` on its own.
Run them in the terminal where `java -version` gives 17 or later; if it gives an older one,
replace `$(command -v java)` by the full path of a newer one.

Run these commands only once: a second line, or a second server, finds its port taken and says
so in its window ("Port 64788 unavailable").

## What DRISS follows on Linux

- **The active layout** is read under X11 (any desktop) and under GNOME (X11 and Wayland): when
  you switch it on the computer, the phone offers the matching keyboard. Under Wayland outside
  GNOME (KDE…), it is not read: the phone keeps the layout chosen on it.
- **The Korean input method** (hangul or Latin) is followed through **IBus** only; fcitx5 is not.

Something does not work: see [Troubleshooting](troubleshooting.md).
