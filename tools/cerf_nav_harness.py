#!/usr/bin/env python3
"""
Reusable CERF navigation test harness for open-gen2-maps.

Features:
  - Updates device route.json with a start GPS fix or timed route.
  - Launches CERF with --log-file, --flush-outputs, --tab=fb, and --timeout.
  - Locates the "Ford MyFord Touch" X11 window via libX11, maps 800x480 guest
    touch coordinates into window coordinates (accounting for Qt scaling and
    the top menu bar), and drives taps via libXtst.
  - Captures PNG screenshots via ImageMagick `import` at each step/end.
"""

import argparse
import ctypes
import json
import os
import signal
import subprocess
import sys
import time
from pathlib import Path

GUEST_W = 800
GUEST_H = 480


class XWindowAttributes(ctypes.Structure):
    _fields_ = [
        ("x", ctypes.c_int), ("y", ctypes.c_int),
        ("width", ctypes.c_int), ("height", ctypes.c_int),
        ("border_width", ctypes.c_int), ("depth", ctypes.c_int),
        ("visual", ctypes.c_void_p), ("root", ctypes.c_ulong),
        ("c_class", ctypes.c_int), ("bit_gravity", ctypes.c_int),
        ("win_gravity", ctypes.c_int), ("backing_store", ctypes.c_int),
        ("backing_planes", ctypes.c_ulong), ("backing_pixel", ctypes.c_ulong),
        ("save_under", ctypes.c_int), ("colormap", ctypes.c_ulong),
        ("map_installed", ctypes.c_int), ("map_state", ctypes.c_int),
        ("all_event_masks", ctypes.c_long), ("your_event_mask", ctypes.c_long),
        ("do_not_propagate_mask", ctypes.c_long), ("override_redirect", ctypes.c_int),
        ("screen", ctypes.c_void_p),
    ]


class X11Driver:
    def __init__(self):
        self.x11 = ctypes.CDLL("libX11.so.6")
        self.xtst = ctypes.CDLL("libXtst.so.6")
        self.x11.XOpenDisplay.restype = ctypes.c_void_p
        self.x11.XDefaultRootWindow.restype = ctypes.c_ulong
        self.x11.XFetchName.argtypes = [ctypes.c_void_p, ctypes.c_ulong, ctypes.POINTER(ctypes.c_char_p)]
        self.x11.XQueryTree.argtypes = [
            ctypes.c_void_p, ctypes.c_ulong,
            ctypes.POINTER(ctypes.c_ulong), ctypes.POINTER(ctypes.c_ulong),
            ctypes.POINTER(ctypes.POINTER(ctypes.c_ulong)), ctypes.POINTER(ctypes.c_uint),
        ]
        self.x11.XTranslateCoordinates.argtypes = [
            ctypes.c_void_p, ctypes.c_ulong, ctypes.c_ulong,
            ctypes.c_int, ctypes.c_int,
            ctypes.POINTER(ctypes.c_int), ctypes.POINTER(ctypes.c_int),
            ctypes.POINTER(ctypes.c_ulong),
        ]
        self.dpy = self.x11.XOpenDisplay(None)
        if not self.dpy:
            raise RuntimeError("Failed to open X11 display (set DISPLAY or use xvfb-run)")
        self.root = self.x11.XDefaultRootWindow(self.dpy)

    def find_cerf_window(self, title_substr="Ford MyFord Touch"):
        # Use xwininfo -root -tree (handles UTF-8 _NET_WM_NAME cleanly on XWayland/X11)
        out = subprocess.run(["xwininfo", "-root", "-tree"], capture_output=True, text=True, check=False).stdout
        for line in out.splitlines():
            if title_substr in line or "CERF" in line:
                tok = line.strip().split()[0]
                if tok.startswith("0x"):
                    return int(tok, 16)
        return None

    def get_window_rect(self, win):
        attrs = XWindowAttributes()
        self.x11.XGetWindowAttributes(self.dpy, win, ctypes.byref(attrs))
        rx, ry = ctypes.c_int(), ctypes.c_int()
        child = ctypes.c_ulong()
        self.x11.XTranslateCoordinates(self.dpy, win, self.root, 0, 0,
                                       ctypes.byref(rx), ctypes.byref(ry), ctypes.byref(child))
        return rx.value, ry.value, attrs.width, attrs.height

    def guest_to_screen(self, win, gx, gy, menu_bar_px=24, status_bar_px=24):
        rx, ry, w, h = self.get_window_rect(win)
        if w > GUEST_W and (h - GUEST_H) > 60:
            x_off = (w - GUEST_W) / 2.0
            y_off = 24.0 + (h - GUEST_H - 48.0) * 0.705
            sx = int(rx + x_off + gx)
            sy = int(ry + y_off + gy)
        else:
            scale = w / float(GUEST_W)
            top_px = int(menu_bar_px * scale)
            bot_px = int(status_bar_px * scale)
            fb_h = max(1, h - top_px - bot_px)
            sx = int(rx + (gx / GUEST_W) * w)
            sy = int(ry + top_px + (gy / GUEST_H) * fb_h)
        return rx, ry, w, h, sx, sy

    def tap_guest(self, win, gx, gy, menu_bar_px=24, status_bar_px=24, hold_sec=0.60):
        rx, ry, w, h, sx, sy = self.guest_to_screen(win, gx, gy, menu_bar_px, status_bar_px)
        print(f"  -> X11 tap win={hex(win)} rect=({rx},{ry},{w}x{h}) guest=({gx},{gy}) screen=({sx},{sy}) hold={hold_sec:.2f}s")
        self.xtst.XTestFakeMotionEvent(self.dpy, -1, sx - 2, sy - 2, 0)
        self.x11.XSync(self.dpy, False)
        time.sleep(0.05)
        self.xtst.XTestFakeMotionEvent(self.dpy, -1, sx, sy, 0)
        self.x11.XSync(self.dpy, False)
        time.sleep(0.15)
        self.xtst.XTestFakeButtonEvent(self.dpy, 1, True, 0)
        self.x11.XSync(self.dpy, False)
        time.sleep(hold_sec)
        self.xtst.XTestFakeButtonEvent(self.dpy, 1, False, 0)
        self.x11.XSync(self.dpy, False)
        time.sleep(0.15)

    def drag_guest(self, win, gx1, gy1, gx2, gy2, steps=12):
        _, _, _, _, sx1, sy1 = self.guest_to_screen(win, gx1, gy1)
        _, _, _, _, sx2, sy2 = self.guest_to_screen(win, gx2, gy2)
        print(f"  -> X11 drag win={hex(win)} guest=({gx1},{gy1})->({gx2},{gy2}) screen=({sx1},{sy1})->({sx2},{sy2})")
        self.xtst.XTestFakeMotionEvent(self.dpy, -1, sx1, sy1, 0)
        self.x11.XSync(self.dpy, False)
        time.sleep(0.1)
        self.xtst.XTestFakeButtonEvent(self.dpy, 1, True, 0)
        self.x11.XSync(self.dpy, False)
        time.sleep(0.1)
        for i in range(1, steps + 1):
            ix = int(sx1 + (sx2 - sx1) * i / steps)
            iy = int(sy1 + (sy2 - sy1) * i / steps)
            self.xtst.XTestFakeMotionEvent(self.dpy, -1, ix, iy, 0)
            self.x11.XSync(self.dpy, False)
            time.sleep(0.03)
        time.sleep(0.1)
        self.xtst.XTestFakeButtonEvent(self.dpy, 1, False, 0)
        self.x11.XSync(self.dpy, False)
        time.sleep(0.2)


def write_route_json(device_dir: Path, lat: float, lon: float, course: int = 0):
    payload = {
        "start_utc_unix_seconds": 1794834000,
        "samples": [
            {
                "at_seconds": 0,
                "fix": {
                    "latitude": lat,
                    "longitude": lon,
                    "speed_mps": 0,
                    "course_degrees": course,
                    "satellites": 8,
                },
            }
        ],
    }
    (device_dir / "route.json").write_text(json.dumps(payload, indent=2) + "\n")


def capture_window(win_id: int, out_path: Path):
    subprocess.run(["import", "-window", hex(win_id), str(out_path)], check=False)


QWERTY_COORDS = {
    "Q": (45, 215), "W": (117, 215), "E": (189, 215), "R": (261, 215), "T": (333, 215),
    "Y": (405, 215), "U": (477, 215), "I": (549, 215), "O": (621, 215), "P": (693, 215),
    "A": (80, 265), "S": (152, 265), "D": (224, 265), "F": (296, 265), "G": (368, 265),
    "H": (440, 265), "J": (512, 265), "K": (584, 265), "L": (656, 265),
    "Z": (115, 315), "X": (187, 315), "C": (259, 315), "V": (331, 315), "B": (403, 315),
    "N": (475, 315), "M": (547, 315), " ": (360, 365),
}


def images_differ(png_a: Path, png_b: Path, threshold: float = 0.02) -> bool:
    if not png_a.exists() or not png_b.exists():
        return True
    out = subprocess.run(
        ["compare", "-metric", "RMSE", str(png_a), str(png_b), "null:"],
        capture_output=True, text=True, check=False,
    ).stderr.strip()
    # Output looks like "1234.56 (0.0188)"
    if "(" in out and ")" in out:
        try:
            norm = float(out.split("(")[-1].split(")")[0])
            return norm > threshold
        except ValueError:
            pass
    return True


def is_map_black(png_path: Path) -> bool:
    """Returns True if the center map canvas is still black (loading)."""
    out = subprocess.run(
        ["convert", str(png_path), "-crop", "300x200+250+140", "+repage", "-format", "%[fx:mean]", "info:"],
        capture_output=True, text=True, check=False,
    ).stdout.strip()
    try:
        return float(out) < 0.03
    except ValueError:
        return False


def is_splash_screen(png_path: Path) -> bool:
    """Returns True if the top HMI bar (Phone/clock/Navigation) is still black (splash/maintenance)."""
    h_out = subprocess.run(
        ["convert", str(png_path), "-format", "%h", "info:"],
        capture_output=True, text=True, check=False,
    ).stdout.strip()
    try:
        crop_geo = "600x40+100+76" if int(h_out) > 550 else "600x40+100+28"
    except ValueError:
        crop_geo = "600x40+100+76"
    out = subprocess.run(
        ["convert", str(png_path), "-crop", crop_geo, "+repage", "-format", "%[fx:mean]", "info:"],
        capture_output=True, text=True, check=False,
    ).stdout.strip()
    try:
        return float(out) < 0.03
    except ValueError:
        return False


def main():
    ap = argparse.ArgumentParser(description="CERF Navigation Test Harness")
    ap.add_argument("--cerf-bin", default="/home/cavenderbi/cerf/build/Release/linux-amd64/cerf")
    ap.add_argument("--device", default="nav-nc-test")
    ap.add_argument("--lat", type=float, default=None)
    ap.add_argument("--lon", type=float, default=None)
    ap.add_argument("--boot", default="cold", choices=["cold", "warm", "resume"])
    ap.add_argument("--timeout", type=int, default=120)
    ap.add_argument("--boot-wait", type=int, default=35, help="Seconds to wait for WinCE + Nav boot before taps")
    ap.add_argument("--exit-after-taps", action="store_true", help="Exit CERF cleanly right after taps finish")
    ap.add_argument("--hold-sec", type=float, default=0.60, help="Mouse button hold duration in seconds per tap")
    ap.add_argument("--log-cats", default="CERF,CAUTION,NKDBG,GUEST,TRACE")
    ap.add_argument("--log-file", default="/tmp/cerf-harness.log")
    ap.add_argument("--screenshot-dir", default="/tmp/cerf-shots")
    ap.add_argument("--tap", action="append", default=[],
                    help="Tap spec: x,y[:wait_sec][:retry], sleep:sec, wait_map[:max_sec], or type:TEXT[:wait_sec]")
    args = ap.parse_args()

    cerf_bin = Path(args.cerf_bin).resolve()
    device_dir = cerf_bin.parent / "devices" / args.device
    if args.lat is not None and args.lon is not None:
        write_route_json(device_dir, args.lat, args.lon)
        print(f"Wrote {device_dir / 'route.json'} -> ({args.lat}, {args.lon})")

    shot_dir = Path(args.screenshot_dir)
    shot_dir.mkdir(parents=True, exist_ok=True)

    cmd = [
        str(cerf_bin),
        f"--device={args.device}",
        f"--boot={args.boot}",
        "--tab=fb",
        f"--log={args.log_cats}",
        f"--log-file={args.log_file}",
        "--flush-outputs",
        f"--timeout={args.timeout}",
    ]
    print("Launching:", " ".join(cmd))
    env = os.environ.copy()
    env.setdefault("QT_QPA_PLATFORM", "xcb")
    proc = subprocess.Popen(cmd, cwd=str(cerf_bin.parent), env=env)

    try:
        x11 = X11Driver()
        win = None
        for _ in range(30):
            win = x11.find_cerf_window()
            if win:
                break
            time.sleep(0.5)
        if not win:
            print("ERROR: CERF window not found", file=sys.stderr)
            return 1

        print(f"Found CERF window {hex(win)}, waiting up to {args.boot_wait}s for Nav UI...")
        deadline = time.time() + args.boot_wait
        boot_png = shot_dir / "00_booted.png"
        time.sleep(min(20, args.boot_wait))
        while time.time() < deadline:
            capture_window(win, boot_png)
            if not is_splash_screen(boot_png):
                time.sleep(5)  # settle after splash clears
                capture_window(win, boot_png)
                break
            time.sleep(5)

        prev_png = boot_png
        for idx, spec in enumerate(args.tap, 1):
            parts = spec.split(":")
            if parts[0] == "sleep":
                wait_s = float(parts[1]) if len(parts) > 1 and parts[1] else 5.0
                out_png = shot_dir / f"{idx:02d}_sleep_{int(round(wait_s))}.png"
                print(f"Sleep {idx}: {wait_s}s")
                time.sleep(wait_s)
                capture_window(win, out_png)
                prev_png = out_png
                continue
            if parts[0] == "wait_map":
                max_wait = float(parts[1]) if len(parts) > 1 and parts[1] else 45.0
                out_png = shot_dir / f"{idx:02d}_wait_map.png"
                print(f"Wait {idx}: map render (up to {max_wait}s)")
                dl = time.time() + max_wait
                while time.time() < dl:
                    capture_window(win, out_png)
                    if not is_map_black(out_png):
                        time.sleep(15.0)
                        capture_window(win, out_png)
                        break
                    time.sleep(2.0)
                prev_png = out_png
                continue
            if parts[0] == "drag":
                x1, y1, x2, y2 = map(int, parts[1].split(","))
                wait_s = float(parts[2]) if len(parts) > 2 and parts[2] else 3.0
                out_png = shot_dir / f"{idx:02d}_drag_{x1}_{y1}_to_{x2}_{y2}.png"
                print(f"Drag {idx}: ({x1},{y1})->({x2},{y2}), wait {wait_s}s")
                x11.drag_guest(win, x1, y1, x2, y2)
                time.sleep(wait_s)
                capture_window(win, out_png)
                prev_png = out_png
                continue
            if parts[0] == "type":
                text = parts[1].upper()
                wait_s = float(parts[2]) if len(parts) > 2 and parts[2] else 2.0
                out_png = shot_dir / f"{idx:02d}_type_{text.replace(' ', '_')}.png"
                print(f"Type {idx}: '{text}', wait {wait_s}s")
                for ch in text:
                    if ch in QWERTY_COORDS:
                        gx, gy = QWERTY_COORDS[ch]
                        x11.tap_guest(win, gx, gy, hold_sec=args.hold_sec)
                        time.sleep(0.4)
                time.sleep(wait_s)
                capture_window(win, out_png)
                prev_png = out_png
                continue
            gx, gy = map(int, parts[0].split(","))
            wait_s = float(parts[1]) if len(parts) > 1 and parts[1] else 2.0
            do_retry = len(parts) > 2 and parts[2] == "retry"
            out_png = shot_dir / f"{idx:02d}_tap_{gx}_{gy}.png"
            attempts = 8 if do_retry else 1
            for attempt in range(1, attempts + 1):
                print(f"Tap {idx} (attempt {attempt}/{attempts}): ({gx}, {gy}), wait {wait_s}s")
                x11.tap_guest(win, gx, gy, hold_sec=args.hold_sec)
                time.sleep(wait_s)
                capture_window(win, out_png)
                if not do_retry or images_differ(prev_png, out_png):
                    break
                print("  Screen unchanged, retrying tap...")
            prev_png = out_png

        if args.exit_after_taps:
            time.sleep(2.0)
            print(f"Taps finished (--exit-after-taps). Log: {args.log_file}, Screenshots: {shot_dir}")
            return 0
        rc = proc.wait(timeout=args.timeout + 15)
        print(f"CERF exited with code {rc}. Log: {args.log_file}, Screenshots: {shot_dir}")
        return 0
    finally:
        if proc.poll() is None:
            proc.send_signal(signal.SIGTERM)
            proc.wait(timeout=10)


if __name__ == "__main__":
    sys.exit(main())
