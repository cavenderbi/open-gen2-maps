#!/usr/bin/env python3
"""
Reusable CERF navigation test harness for open-gen2-maps.

Features:
  - Updates device route.json with a start GPS fix.
  - Launches or connects to CERF via its built-in cerf_automation API
    (--automation=<unique-name>).
  - Drives guest 800x480 touch taps and drags directly via pointer.press /
    pointer.move / pointer.release (no X11 / libXtst dependency).
  - Captures PNG screenshots and performs pixel checks via cerf.frame() and
    Frame.save_png (no ImageMagick import / compare dependency).
  - Supports --save-state / --load-state, --swap-sd, and vehicle_speed.set.
"""

import argparse
import json
import math
import sys
import time
from pathlib import Path
from typing import Any, List, Optional, Tuple

try:
    from PIL import Image, ImageChops, ImageStat
except ImportError:  # pragma: no cover - optional fallback
    Image = None
    ImageChops = None
    ImageStat = None

GUEST_W = 800
GUEST_H = 480

QWERTY_COORDS = {
    "Q": (45, 215), "W": (117, 215), "E": (189, 215), "R": (261, 215), "T": (333, 215),
    "Y": (405, 215), "U": (477, 215), "I": (549, 215), "O": (621, 215), "P": (693, 215),
    "A": (80, 265), "S": (152, 265), "D": (224, 265), "F": (296, 265), "G": (368, 265),
    "H": (440, 265), "J": (512, 265), "K": (584, 265), "L": (656, 265),
    "Z": (115, 315), "X": (187, 315), "C": (259, 315), "V": (331, 315), "B": (403, 315),
    "N": (475, 315), "M": (547, 315), " ": (360, 365),
}


def import_cerf_automation(cerf_bin: Path):
    """Add <cerf_bin_dir>/tools or bundled tools to sys.path and import cerf_automation."""
    candidates = [
        cerf_bin.parent / "tools",
        Path("/home/cavenderbi/cerf/bundled/tools"),
    ]
    for tools_dir in candidates:
        if (tools_dir / "cerf_automation").is_dir():
            tools_str = str(tools_dir)
            if tools_str not in sys.path:
                sys.path.insert(0, tools_str)
            break
    from cerf_automation import Cerf, CerfError, Frame
    return Cerf, CerfError, Frame


def write_route_json(device_dir: Path, lat: float, lon: float, course: int = 0) -> None:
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


def capture_frame(cerf: Any, out_path: Path):
    frame = cerf.frame()
    frame.save_png(str(out_path))
    return frame


def _frame_to_pil(frame: Any):
    return Image.frombytes("RGBA", (frame.width, frame.height), frame.data, "raw", "BGRA")


def images_differ(frame_a: Any, frame_b: Any, threshold: float = 0.02) -> bool:
    if frame_a is None or frame_b is None:
        return True
    if (frame_a.width, frame_a.height) != (frame_b.width, frame_b.height):
        return True
    if Image is not None:
        diff = ImageChops.difference(_frame_to_pil(frame_a).convert("RGB"),
                                      _frame_to_pil(frame_b).convert("RGB"))
        rms = ImageStat.Stat(diff).rms
        norm = math.sqrt(sum(c * c for c in rms) / 3.0) / 255.0
        return norm > threshold
    sq_sum = 0
    a_data, b_data = frame_a.data, frame_b.data
    for i in range(0, len(a_data), 4):
        db = a_data[i] - b_data[i]
        dg = a_data[i + 1] - b_data[i + 1]
        dr = a_data[i + 2] - b_data[i + 2]
        sq_sum += db * db + dg * dg + dr * dr
    norm = math.sqrt(sq_sum / (3.0 * frame_a.width * frame_a.height)) / 255.0
    return norm > threshold


def _region_mean_normalized(frame: Any, x: int, y: int, w: int, h: int) -> float:
    reg = frame.region(x, y, w, h)
    if Image is not None:
        stat = ImageStat.Stat(_frame_to_pil(reg).convert("RGB"))
        return sum(stat.mean) / (3.0 * 255.0)
    total = 0
    data = reg.data
    for i in range(0, len(data), 4):
        total += data[i] + data[i + 1] + data[i + 2]
    return total / (3.0 * w * h * 255.0)


def is_map_black(frame: Any) -> bool:
    """Returns True if the center map canvas is still black (loading)."""
    return _region_mean_normalized(frame, 250, 140, 300, 200) < 0.03


def is_splash_screen(frame: Any) -> bool:
    """Returns True if the top HMI bar (Phone/clock/Navigation) is still black (splash/maintenance)."""
    return _region_mean_normalized(frame, 100, 4, 600, 40) < 0.03


def tap_guest(cerf: Any, gx: int, gy: int, hold_sec: float = 0.60) -> None:
    print(f"  -> CERF tap guest=({gx},{gy}) hold={hold_sec:.2f}s")
    cerf.tap(gx, gy, hold=hold_sec)


def drag_guest(cerf: Any, gx1: int, gy1: int, gx2: int, gy2: int, steps: int = 12) -> None:
    points: List[Tuple[int, int]] = [
        (int(round(gx1 + (gx2 - gx1) * i / steps)), int(round(gy1 + (gy2 - gy1) * i / steps)))
        for i in range(steps + 1)
    ]
    print(f"  -> CERF drag guest=({gx1},{gy1})->({gx2},{gy2}) steps={steps}")
    cerf.drag(points, step=0.03)


def _find_sd_socket(cerf: Any, socket_arg: Optional[str]) -> Tuple[List[str], dict]:
    objs = cerf.objects.list()
    if socket_arg:
        target = socket_arg.split("/")
        for obj in objs:
            if obj.get("path") == target:
                return target, obj
        return target, {}
    for obj in objs:
        if obj.get("kind") == "socket":
            accepts = obj.get("accepts") or obj.get("state", {}).get("accepts") or []
            path = obj.get("path", [])
            if any("sd" in str(a).lower() for a in accepts) or any("sd" in str(p).lower() for p in path):
                return path, obj
    for obj in objs:
        if obj.get("kind") == "socket":
            return obj.get("path", []), obj
    raise RuntimeError("No socket object found in CERF instance")


def swap_sd_card(cerf: Any, image_path: str, socket_arg: Optional[str] = None) -> None:
    path, obj = _find_sd_socket(cerf, socket_arg)
    abs_img = str(Path(image_path).resolve())
    print(f"Swapping SD card on socket {'/'.join(path)} -> {abs_img}")
    try:
        cerf.socket.eject(path=path)
    except Exception:
        pass
    accepts = obj.get("accepts") or obj.get("state", {}).get("accepts") or []
    card_type = next((a for a in accepts if "sd" in str(a).lower()), accepts[0] if accepts else "sd")
    cerf.socket.insert(path=path, type=card_type, command="open", argument=abs_img)


def main() -> int:
    ap = argparse.ArgumentParser(description="CERF Navigation Test Harness")
    ap.add_argument("--cerf-bin", default="/home/cavenderbi/cerf/build/Release/linux-amd64/cerf")
    ap.add_argument("--device", default="nav-nc-test")
    ap.add_argument("--connect", default=None,
                    help="Connect to an already-running CERF automation endpoint instead of spawning")
    ap.add_argument("--lat", type=float, default=None)
    ap.add_argument("--lon", type=float, default=None)
    ap.add_argument("--boot", default="cold", choices=["cold", "warm", "resume"])
    ap.add_argument("--timeout", type=int, default=120)
    ap.add_argument("--boot-wait", type=int, default=35, help="Seconds to wait for WinCE + Nav boot before taps")
    ap.add_argument("--exit-after-taps", action="store_true", help="Exit CERF cleanly right after taps finish")
    ap.add_argument("--hold-sec", type=float, default=0.60, help="Pointer hold duration in seconds per tap")
    ap.add_argument("--vehicle-speed", type=float, default=0.0,
                    help="Initial vehicle speed (kph) set via vehicle_speed.set if supported")
    ap.add_argument("--save-state", default=None,
                    help="Save machine state to <path> (relative to device folder, or 'default') after taps")
    ap.add_argument("--load-state", default=None,
                    help="Load machine state from <path> (relative to device folder, or 'default') after start")
    ap.add_argument("--swap-sd", default=None, help="Eject and insert SD image path via socket.eject/insert")
    ap.add_argument("--sd-socket", default=None, help="Slash-separated socket object path for --swap-sd")
    ap.add_argument("--no-focus", action="store_true", help="Pass --no-focus when spawning CERF")
    ap.add_argument("--log-cats", default="CERF,CAUTION,NKDBG,GUEST,TRACE")
    ap.add_argument("--log-file", default="/tmp/cerf-harness.log")
    ap.add_argument("--screenshot-dir", default="/tmp/cerf-shots")
    ap.add_argument("--tap", action="append", default=[],
                    help="Tap spec: x,y[:wait_sec][:retry], sleep:sec, wait_map[:max_sec], "
                         "drag:x1,y1,x2,y2[:wait_sec], type:TEXT[:wait_sec], or swap_sd:PATH[:wait_sec]")
    args = ap.parse_args()

    cerf_bin = Path(args.cerf_bin).resolve()
    Cerf, CerfError, _ = import_cerf_automation(cerf_bin)

    device_dir = cerf_bin.parent / "devices" / args.device
    if args.lat is not None and args.lon is not None:
        write_route_json(device_dir, args.lat, args.lon)
        print(f"Wrote {device_dir / 'route.json'} -> ({args.lat}, {args.lon})")

    shot_dir = Path(args.screenshot_dir)
    shot_dir.mkdir(parents=True, exist_ok=True)

    cerf = None
    try:
        if args.connect:
            print(f"Connecting to CERF endpoint: {args.connect}")
            cerf = Cerf.connect(endpoint=args.connect, cerf=str(cerf_bin), wait=30.0, log_file=args.log_file)
        else:
            spawn_args = [
                f"--boot={args.boot}",
                "--tab=fb",
                f"--log={args.log_cats}",
                "--flush-outputs",
                f"--timeout={args.timeout}",
            ]
            if args.no_focus:
                spawn_args.append("--no-focus")
            print(f"Spawning CERF: {cerf_bin} --device={args.device} {' '.join(spawn_args)}")
            cerf = Cerf.spawn(
                args.device,
                cerf=str(cerf_bin),
                args=spawn_args,
                log_file=args.log_file,
                wait=60.0,
            )

        cerf.wait_for(lambda: cerf.status().get("has_frame", False), timeout=60.0)
        if "vehicle_speed.set" in cerf.methods:
            vs_objs = [o.get("path") for o in cerf.objects.list() if o.get("kind") == "vehicle_speed"]
            vs_path = vs_objs[0] if vs_objs and vs_objs[0] else ["car", "vehicle_speed"]
            speed_kph = int(round(args.vehicle_speed))
            cerf.call("vehicle_speed.set", path=vs_path, speed_kph=speed_kph)
            print(f"Set vehicle_speed.set ({'/'.join(vs_path)}) -> {speed_kph} kph")

        boot_png = shot_dir / "00_booted.png"
        if args.load_state:
            load_params = {} if args.load_state == "default" else {"path": args.load_state}
            res = cerf.state.load(**load_params)
            print(f"Loaded state ({args.load_state}): {res}")
            time.sleep(1.0)
            boot_frame = capture_frame(cerf, boot_png)
        else:
            print(f"CERF connected, waiting up to {args.boot_wait}s for Nav UI...")
            deadline = time.time() + args.boot_wait
            time.sleep(min(20, args.boot_wait))
            boot_frame = capture_frame(cerf, boot_png)
            while time.time() < deadline:
                boot_frame = capture_frame(cerf, boot_png)
                if not is_splash_screen(boot_frame):
                    time.sleep(5)  # settle after splash clears
                    boot_frame = capture_frame(cerf, boot_png)
                    break
                time.sleep(5)

        if args.swap_sd:
            swap_sd_card(cerf, args.swap_sd, args.sd_socket)

        prev_frame = boot_frame
        for idx, spec in enumerate(args.tap, 1):
            parts = spec.split(":")
            if parts[0] == "sleep":
                wait_s = float(parts[1]) if len(parts) > 1 and parts[1] else 5.0
                out_png = shot_dir / f"{idx:02d}_sleep_{int(round(wait_s))}.png"
                print(f"Sleep {idx}: {wait_s}s")
                time.sleep(wait_s)
                prev_frame = capture_frame(cerf, out_png)
                continue
            if parts[0] == "wait_map":
                max_wait = float(parts[1]) if len(parts) > 1 and parts[1] else 45.0
                out_png = shot_dir / f"{idx:02d}_wait_map.png"
                print(f"Wait {idx}: map render (up to {max_wait}s)")
                dl = time.time() + max_wait
                while time.time() < dl:
                    prev_frame = capture_frame(cerf, out_png)
                    if not is_map_black(prev_frame):
                        time.sleep(15.0)
                        prev_frame = capture_frame(cerf, out_png)
                        break
                    time.sleep(2.0)
                continue
            if parts[0] == "drag":
                x1, y1, x2, y2 = map(int, parts[1].split(","))
                wait_s = float(parts[2]) if len(parts) > 2 and parts[2] else 3.0
                out_png = shot_dir / f"{idx:02d}_drag_{x1}_{y1}_to_{x2}_{y2}.png"
                print(f"Drag {idx}: ({x1},{y1})->({x2},{y2}), wait {wait_s}s")
                drag_guest(cerf, x1, y1, x2, y2)
                time.sleep(wait_s)
                prev_frame = capture_frame(cerf, out_png)
                continue
            if parts[0] == "type":
                text = parts[1].upper()
                wait_s = float(parts[2]) if len(parts) > 2 and parts[2] else 2.0
                out_png = shot_dir / f"{idx:02d}_type_{text.replace(' ', '_')}.png"
                print(f"Type {idx}: '{text}', wait {wait_s}s")
                for ch in text:
                    if ch in QWERTY_COORDS:
                        gx, gy = QWERTY_COORDS[ch]
                        tap_guest(cerf, gx, gy, hold_sec=args.hold_sec)
                        time.sleep(0.4)
                time.sleep(wait_s)
                prev_frame = capture_frame(cerf, out_png)
                continue
            if parts[0] == "swap_sd":
                img_path = parts[1]
                wait_s = float(parts[2]) if len(parts) > 2 and parts[2] else 2.0
                out_png = shot_dir / f"{idx:02d}_swap_sd.png"
                swap_sd_card(cerf, img_path, args.sd_socket)
                time.sleep(wait_s)
                prev_frame = capture_frame(cerf, out_png)
                continue

            gx, gy = map(int, parts[0].split(","))
            wait_s = float(parts[1]) if len(parts) > 1 and parts[1] else 2.0
            do_retry = len(parts) > 2 and parts[2] == "retry"
            out_png = shot_dir / f"{idx:02d}_tap_{gx}_{gy}.png"
            attempts = 8 if do_retry else 1
            cur_frame = prev_frame
            for attempt in range(1, attempts + 1):
                print(f"Tap {idx} (attempt {attempt}/{attempts}): ({gx}, {gy}), wait {wait_s}s")
                tap_guest(cerf, gx, gy, hold_sec=args.hold_sec)
                time.sleep(wait_s)
                cur_frame = capture_frame(cerf, out_png)
                if not do_retry or images_differ(prev_frame, cur_frame):
                    break
                print("  Screen unchanged, retrying tap...")
            prev_frame = cur_frame

        if args.save_state:
            save_params = {} if args.save_state == "default" else {"path": args.save_state}
            cerf.state.save(**save_params)
            print(f"Saved state ({args.save_state})")

        if args.exit_after_taps or cerf.process is None:
            if args.exit_after_taps:
                time.sleep(2.0)
            print(f"Taps finished. Log: {args.log_file}, Screenshots: {shot_dir}")
            return 0

        rc = cerf.process.wait(timeout=args.timeout + 15)
        print(f"CERF exited with code {rc}. Log: {args.log_file}, Screenshots: {shot_dir}")
        return 0
    finally:
        if cerf is not None:
            if cerf.process is not None and cerf.process.poll() is None:
                try:
                    cerf.call("shutdown.run", action="exit", _timeout=10.0)
                except (CerfError, ConnectionError, TimeoutError, OSError):
                    pass
                cerf.close()
                try:
                    cerf.process.wait(timeout=15)
                except Exception:
                    cerf.process.terminate()
                    cerf.process.wait(timeout=5)
            else:
                cerf.close()


if __name__ == "__main__":
    sys.exit(main())
