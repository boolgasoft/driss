#!/usr/bin/env python3
"""
Screenshot sheet: every layout of the DRISS keyboard, without touching the phone.

Goes through each layout on the phone plugged in by USB (debug build), takes a
screenshot, and puts them all together in an HTML page to browse. For each layout: the
letters, and the letters with Shift if the layout has its own Shift layer; for each
locale: the symbols panel, pages 1 and 2.

Requirements: adb in the PATH (or ANDROID_HOME), the debug APK installed, and Pillow
(pip install pillow) to crop the screenshots to the keyboard.

Usage:
    python capture.py                   # everything
    python capture.py hindi-hi thai-th  # a few layouts (without "layout-")
    python capture.py --out FOLDER      # elsewhere than build/ next to this script
"""

import argparse
import hashlib
import html
import io
import json
import os
import shutil
import subprocess
import sys
import time

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
CLIENT = os.path.normpath(os.path.join(HERE, "..", ".."))
# The layouts are Funcboard's (github.com/boolgasoft/funcboard-android-keyboard-library),
# cloned next to this repository in a folder named funcboard.
LAYOUTS = os.path.normpath(os.path.join(CLIENT, "..", "..", "..", "funcboard", "sources",
                                        "funcboard-compose", "src", "commonMain",
                                        "composeResources", "files", "layouts"))
if not os.path.isdir(LAYOUTS):
    sys.exit("capture.py: Funcboard's layouts are not at %s; clone funcboard next to this "
             "repository" % LAYOUTS)
DEFAULT_OUT = os.path.join(HERE, "build")
ACTIVITY = "boolgasoft.driss/.ui.activity.ControlActivity"

# The keyboard takes the bottom of the screen: only that part is kept.
KEEP_BOTTOM_RATIO = 0.42
# The time for the view to redraw after the layout changes.
SETTLE_S = 0.9


def find_adb():
    adb = shutil.which("adb")
    if adb:
        return adb
    for base in (os.environ.get("ANDROID_HOME"), os.environ.get("LOCALAPPDATA")):
        if base:
            for sub in (("platform-tools",), ("Android", "Sdk", "platform-tools")):
                candidate = os.path.join(base, *sub, "adb.exe" if os.name == "nt" else "adb")
                if os.path.exists(candidate):
                    return candidate
    sys.exit("adb not found: add it to the PATH or set ANDROID_HOME")


# A fixed wait sometimes caught the previous screen: now the capture is kept once two
# successive ones are identical and differ from the previous shot, within this limit.
MAX_TRIES = 8

_previous = None


def _grab(adb):
    png = subprocess.run([adb, "exec-out", "screencap", "-p"], check=True,
                         stdout=subprocess.PIPE).stdout
    image = Image.open(io.BytesIO(png))
    width, height = image.size
    return image.crop((0, int(height * (1 - KEEP_BOTTOM_RATIO)), width, height)).convert("RGB")


def shoot(adb, extras, path):
    """Shows a layout through the debug start parameters, then captures it."""
    global _previous
    subprocess.run([adb, "shell", "am", "start", "--activity-single-top", "-n", ACTIVITY]
                   + extras, check=True, stdout=subprocess.DEVNULL)
    time.sleep(SETTLE_S)
    image = _grab(adb)
    for _ in range(MAX_TRIES):
        # Long enough to outlast a frozen frame while the keys are being built.
        time.sleep(0.7)
        again = _grab(adb)
        stable = again.tobytes() == image.tobytes()
        image = again
        # Two identical layouts in a row are possible (qwerty in several languages):
        # after MAX_TRIES, the stable image is kept even if it equals the previous one.
        if stable and (_previous is None or image.tobytes() != _previous):
            break
    _previous = image.tobytes()
    image.save(path, "JPEG", quality=80)


def _keys(row):
    """The keys of a row; a conditional row (platformMac) gives those of all its variants."""
    if "keys" in row:
        return row["keys"]
    return [key for variant in row["variants"] for key in variant["keys"]]


def has_own_shift_layer(layout_id):
    with open(os.path.join(LAYOUTS, layout_id + ".json"), encoding="utf-8") as stream:
        document = json.load(stream)
    return any("shift" in key for row in document["rows"] for key in _keys(row))


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("layouts", nargs="*", help="layout ids, without 'layout-'")
    parser.add_argument("--out", default=DEFAULT_OUT)
    args = parser.parse_args(argv)

    with open(os.path.join(LAYOUTS, "layouts-index.json"), encoding="utf-8") as stream:
        index = json.load(stream)
    if args.layouts:
        wanted = {"layout-" + name for name in args.layouts}
        index = [entry for entry in index if entry["id"] in wanted]

    adb = find_adb()
    os.makedirs(args.out, exist_ok=True)
    cards, symbols_done = [], set()
    for number, entry in enumerate(index, 1):
        layout_id, locale = entry["id"], entry["locale"]
        print("[%d/%d] %s" % (number, len(index), layout_id))
        shots = [("letters", [])]
        if has_own_shift_layer(layout_id):
            shots.append(("Shift", ["--ez", "shift", "true"]))
        if locale not in symbols_done:
            symbols_done.add(locale)
            shots.append(("symbols", ["--es", "show", "symbols"]))
            shots.append(("symbols 2/2", ["--es", "show", "symbols", "--ez", "shift", "true"]))
        images = []
        for title, extra in shots:
            name = "%s_%s.jpg" % (layout_id, title.replace(" ", "_").replace("/", "-"))
            shoot(adb, ["--es", "layout", layout_id] + extra, os.path.join(args.out, name))
            images.append((title, name))
        cards.append((entry, images))

    write_page(args.out, cards)
    print("sheet: " + os.path.join(args.out, "index.html"))
    return 0


def _digest(path):
    with open(path, "rb") as stream:
        return hashlib.md5(stream.read()).hexdigest()


def _variants(layout_id):
    """The content of the long presses, read in the file: that is where the differences
    between languages show, invisible on a screenshot at rest."""
    with open(os.path.join(LAYOUTS, layout_id + ".json"), encoding="utf-8") as stream:
        document = json.load(stream)

    def chars(entries):
        return " ".join(e if isinstance(e, str) else e.get("label", e.get("c", ""))
                        for e in entries)

    lines = []
    for row in document["rows"]:
        for key in _keys(row):
            if "c" not in key:
                continue
            if key.get("more"):
                lines.append("%s: %s" % (key["c"], chars(key["more"])))
            shifted = key.get("shift")
            if isinstance(shifted, dict) and shifted.get("more"):
                lines.append("%s (Shift): %s" % (shifted["c"], chars(shifted["more"])))
    return lines


def write_page(out_dir, cards):
    """One card per layout. A screenshot already shown higher up is not repeated: it
    points to the first one, which lists the identical layouts."""
    first_of = {}      # digest -> (layout, title)
    same_as = {}       # digest -> layouts identical to the first one
    for entry, images in cards:
        for title, name in images:
            digest = _digest(os.path.join(out_dir, name))
            if digest in first_of:
                same_as.setdefault(digest, []).append(entry["id"][len("layout-"):])
            else:
                first_of[digest] = (entry["id"], title)

    parts = ["""<!doctype html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Layout sheet</title>
<style>
body { font-family: system-ui, sans-serif; margin: 16px; background: #f4f5f7; color: #1c1e21; }
h1 { font-size: 1.3rem; }
.card { background: #fff; border-radius: 8px; padding: 12px; margin: 0 0 16px; }
.card h2 { font-size: 1rem; margin: 0 0 8px; }
.card h2 small { color: #666; font-weight: normal; }
.shots { display: flex; flex-wrap: wrap; gap: 12px; }
figure { margin: 0; }
figure img { width: 360px; max-width: 100%; border: 1px solid #ddd; display: block; }
figcaption { font-size: .8rem; color: #666; max-width: 360px; }
.same { font-size: .85rem; color: #666; padding: 6px 0; }
details { margin-top: 8px; }
pre { font-size: .85rem; white-space: pre-wrap; background: #f7f7f9; padding: 8px; margin: 4px 0 0; }
</style></head><body>""", "<h1>Layout sheet (%d)</h1>" % len(cards)]
    for entry, images in cards:
        parts.append('<div class="card"><h2>%s <small>%s &middot; %s</small></h2><div class="shots">'
                     % (html.escape(entry["id"]), html.escape(entry["locale"]),
                        html.escape(entry.get("layoutName", ""))))
        for title, name in images:
            digest = _digest(os.path.join(out_dir, name))
            first_id, first_title = first_of[digest]
            if first_id != entry["id"] or first_title != title:
                parts.append('<div class="same">%s: same as %s (%s)</div>'
                             % (html.escape(title), html.escape(first_id[len("layout-"):]),
                                html.escape(first_title)))
                continue
            caption = title
            if digest in same_as:
                caption += " — same for: " + ", ".join(same_as[digest])
            parts.append('<figure><img loading="lazy" src="%s" alt="%s"><figcaption>%s</figcaption></figure>'
                         % (name, html.escape(title), html.escape(caption)))
        parts.append("</div>")
        variants = _variants(entry["id"])
        if variants:
            parts.append("<details><summary>Long presses (%d keys)</summary><pre>%s</pre></details>"
                         % (len(variants), html.escape("\n".join(variants))))
        parts.append("</div>")
    parts.append("</body></html>")
    with open(os.path.join(out_dir, "index.html"), "w", encoding="utf-8") as stream:
        stream.write("\n".join(parts))


if __name__ == "__main__":
    sys.exit(main())
