#!/usr/bin/env python3
"""Push a QR value and/or an optimized logo to the connected Wear OS watch.

Requires adb in PATH. Logo optimization requires Pillow (python3-pil).
Run from anywhere; paths are resolved from the current directory.
"""
from __future__ import annotations

import argparse
import base64
import math
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

PACKAGE = "id.mustofa.app.qrtile"
RECEIVER = f"{PACKAGE}/.ConfigReceiver"
REMOTE_LOGO_DIR = f"/sdcard/Android/data/{PACKAGE}/files"
REMOTE_LOGO = f"{REMOTE_LOGO_DIR}/logo.png"

ACTION_SET_VALUE_B64 = f"{PACKAGE}.SET_VALUE_B64"
ACTION_CLEAR_VALUE = f"{PACKAGE}.CLEAR_VALUE"
ACTION_REFRESH = f"{PACKAGE}.REFRESH"
ACTION_CLEAR_LOGO = f"{PACKAGE}.CLEAR_LOGO"

LOGO_WIDTH_FRACTION = 0.10

# Data codewords per QR version for error correction level H (QRIS/logo mode).
DATA_CODEWORDS_H = (
    9, 16, 26, 36, 46, 60, 66, 86, 100, 122,
    140, 158, 180, 197, 223, 253, 283, 313, 341, 385,
    406, 442, 464, 514, 538, 596, 628, 661, 701, 745,
    793, 845, 901, 961, 986, 1054, 1096, 1142, 1222, 1276,
)
ALPHANUMERIC = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"


class ScriptError(RuntimeError):
    pass


def adb(serial: str | None, *args: str, check: bool = True) -> subprocess.CompletedProcess[str]:
    command = ["adb"]
    if serial:
        command += ["-s", serial]
    command += list(args)
    try:
        result = subprocess.run(
            command,
            text=True,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
        )
    except FileNotFoundError as error:
        raise ScriptError("adb was not found in PATH") from error
    if check and result.returncode != 0:
        detail = (result.stderr or result.stdout).strip()
        raise ScriptError(
            f"Command failed ({' '.join(command)}): {detail or 'exit ' + str(result.returncode)}"
        )
    return result


def ensure_device(serial: str | None) -> None:
    result = adb(serial, "get-state", check=False)
    if result.returncode != 0 or result.stdout.strip() != "device":
        detail = (result.stderr or result.stdout).strip()
        hint = " Use -s SERIAL to choose a device." if "more than one" in detail else ""
        raise ScriptError(f"No usable ADB device. {detail}{hint}".strip())


def broadcast(serial: str | None, action: str, extra: tuple[str, str] | None = None) -> None:
    args = ["shell", "am", "broadcast", "-n", RECEIVER, "-a", action]
    if extra is not None:
        args += ["--es", extra[0], extra[1]]
    result = adb(serial, *args)
    if "Broadcast completed" not in result.stdout:
        raise ScriptError(f"Broadcast was not delivered: {result.stdout.strip()}")


def device_canvas_px(serial: str | None) -> int:
    result = adb(serial, "shell", "wm", "size")
    matches = re.findall(r"size:\s*(\d+)x(\d+)", result.stdout)
    if not matches:
        raise ScriptError(f"Could not read display size: {result.stdout.strip()}")
    width, height = (int(value) for value in matches[-1])
    return min(width, height)


def read_current_value(serial: str | None) -> str | None:
    result = adb(
        serial,
        "shell",
        "run-as",
        PACKAGE,
        "cat",
        "shared_prefs/qr_config.xml",
        check=False,
    )
    if result.returncode != 0 or not result.stdout.strip():
        return None
    try:
        root = ET.fromstring(result.stdout)
    except ET.ParseError:
        return None
    for element in root.findall("string"):
        if element.attrib.get("name") == "value":
            return element.text or ""
    return None


def qr_modules_for_logo(value: str) -> int:
    """Return the QR module count ZXing uses for this value at ECC H."""
    if not value:
        raise ScriptError("Cannot size a logo without a QR value")
    non_ascii = any(ord(char) > 0x7F for char in value)
    if all("0" <= char <= "9" for char in value):
        mode = "numeric"
        count = len(value)
        data_bits = (count // 3) * 10 + (0, 4, 7)[count % 3]
        count_bits = (10, 12, 14)
        header_bits = 4
    elif all(char in ALPHANUMERIC for char in value):
        mode = "alphanumeric"
        count = len(value)
        data_bits = (count // 2) * 11 + (6 if count % 2 else 0)
        count_bits = (9, 11, 13)
        header_bits = 4
    else:
        mode = "byte"
        data_bits = len(value.encode("utf-8")) * 8
        count_bits = (8, 16, 16)
        # QrEncoder passes CHARACTER_SET=UTF-8 for non-ASCII values, which
        # makes ZXing prepend a 12-bit ECI header before the mode indicator.
        header_bits = 4 + (12 if non_ascii else 0)

    for version in range(1, 41):
        group = 0 if version <= 9 else (1 if version <= 26 else 2)
        bits = header_bits + count_bits[group] + data_bits
        needed_bytes = (bits + 7) // 8
        if needed_bytes <= DATA_CODEWORDS_H[version - 1]:
            return 4 * version + 17
    raise ScriptError(f"Value is too long for a QR code with a logo ({mode} mode)")


def logo_max_px(canvas_px: int, modules: int) -> int:
    """Mirror QrGeometry's largest logo side for a given QR symbol."""
    max_box = math.floor(canvas_px / math.sqrt(2.0))
    safety = max(2, math.floor(canvas_px * 0.008 + 0.5))
    max_box = max(0, max_box - safety)
    module_px = max_box // (modules + 8)
    if module_px < 1:
        return 0
    qr_px = modules * module_px
    return max(1, math.floor(qr_px * LOGO_WIDTH_FRACTION + 0.5))


def fallback_logo_px(canvas_px: int) -> int:
    candidates = (logo_max_px(canvas_px, 4 * version + 17) for version in range(1, 41))
    return max(candidates)


def trim_transparent_border(image):
    alpha = image.getchannel("A")
    bbox = alpha.getbbox()
    alpha.close()
    if bbox is None:
        raise ScriptError("Logo is fully transparent")
    if bbox != (0, 0, image.width, image.height):
        return image.crop(bbox)
    return image


def optimize_logo(source: Path, target_px: int, trim: bool) -> tuple[Path, str]:
    if not source.is_file():
        raise ScriptError(f"Logo not found: {source}")
    try:
        from PIL import Image, ImageOps
    except ImportError as error:
        raise ScriptError(
            "Logo optimization requires Pillow; install python3-pil or Pillow"
        ) from error

    source_bytes = source.stat().st_size
    with Image.open(source) as opened:
        image = ImageOps.exif_transpose(opened)
        image = image.convert("RGBA")
    source_size = image.size
    if trim:
        image = trim_transparent_border(image)

    width, height = image.size
    longest = max(width, height)
    if longest != target_px:
        scale = target_px / longest
        new_size = (
            max(1, round(width * scale)),
            max(1, round(height * scale)),
        )
        image = image.resize(new_size, Image.Resampling.LANCZOS)

    # Opaque logos need no alpha channel; RGB PNGs are smaller.
    alpha = image.getchannel("A")
    opaque = alpha.getextrema() == (255, 255)
    alpha.close()
    if opaque:
        converted = image.convert("RGB")
        image.close()
        image = converted

    temp = tempfile.NamedTemporaryFile(prefix="qrtile-logo-", suffix=".png", delete=False)
    temp_path = Path(temp.name)
    temp.close()
    try:
        image.save(temp_path, format="PNG", optimize=True, compress_level=9)
    except Exception:
        temp_path.unlink(missing_ok=True)
        raise
    finally:
        image.close()

    with Image.open(temp_path) as saved:
        out_w, out_h = saved.size
    output_bytes = temp_path.stat().st_size
    summary = (
        f"Optimized logo: {source_size[0]}x{source_size[1]} "
        f"({source_bytes:,} B) -> {out_w}x{out_h} "
        f"({output_bytes:,} B), target {target_px} px longest side"
    )
    return temp_path, summary


def parse_value_file(path: Path) -> str:
    try:
        text = path.read_bytes().decode("utf-8")
    except OSError as error:
        raise ScriptError(f"Could not read value file: {error}") from error
    except UnicodeDecodeError as error:
        raise ScriptError(f"Value file is not valid UTF-8: {error}") from error
    if text.endswith("\r\n"):
        text = text[:-2]
    elif text.endswith(("\n", "\r")):
        text = text[:-1]
    return text


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        description=(
            "Push a QR value and/or an optimized logo to the Wear OS app "
            f"({PACKAGE}) over ADB."
        ),
        epilog=(
            "Examples:\n"
            "  ./tools/push-config.py --value 'https://example.com'\n"
            "  ./tools/push-config.py --value-file qris.txt --logo logo.png\n"
            "  ./tools/push-config.py --logo logo.png\n"
            "  ./tools/push-config.py --clear-logo\n"
            "  ./tools/push-config.py --clear-value"
        ),
        formatter_class=argparse.RawDescriptionHelpFormatter,
    )
    parser.add_argument("-s", "--serial", help="ADB device serial (when multiple devices are attached)")
    value_group = parser.add_mutually_exclusive_group()
    value_group.add_argument("-v", "--value", help="QR value to store (exact string)")
    value_group.add_argument("-f", "--value-file", type=Path, help="UTF-8 file with the QR value")
    value_group.add_argument(
        "--clear-value", action="store_true", help="Clear the stored QR value"
    )
    logo_group = parser.add_mutually_exclusive_group()
    logo_group.add_argument("-l", "--logo", type=Path, help="Logo image to optimize and push")
    logo_group.add_argument(
        "--clear-logo", action="store_true", help="Remove the stored logo"
    )
    parser.add_argument(
        "--logo-size",
        type=int,
        metavar="PX",
        help="Override the optimized logo longest-side size (default: computed from QR)",
    )
    parser.add_argument(
        "--no-trim", action="store_true", help="Keep a fully transparent logo border"
    )
    parser.add_argument(
        "--refresh", action="store_true", help="Force the tile to rebuild"
    )
    return parser


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)

    if args.logo_size is not None and (args.logo is None or args.logo_size < 1):
        parser.error("--logo-size requires --logo and a positive pixel size")
    if args.logo is None and args.no_trim:
        parser.error("--no-trim requires --logo")
    if not any(
        (
            args.value is not None,
            args.value_file is not None,
            args.clear_value,
            args.logo is not None,
            args.clear_logo,
            args.refresh,
        )
    ):
        parser.error("nothing to do; pass --value, --value-file, --logo, or a clear/refresh option")

    value: str | None = args.value
    if args.value_file is not None:
        value = parse_value_file(args.value_file)
    if value is not None and not value:
        parser.error("QR value is empty; use --clear-value to clear it")

    temp_logo: Path | None = None
    try:
        ensure_device(args.serial)

        if args.clear_value:
            broadcast(args.serial, ACTION_CLEAR_VALUE)
            print("Cleared QR value.")
        elif value is not None:
            encoded = base64.b64encode(value.encode("utf-8")).decode("ascii")
            broadcast(args.serial, ACTION_SET_VALUE_B64, ("value_b64", encoded))
            print(f"Stored QR value ({len(value)} characters).")

        if args.clear_logo:
            broadcast(args.serial, ACTION_CLEAR_LOGO)
            print("Removed logo.")
        elif args.logo is not None:
            canvas_px = device_canvas_px(args.serial)
            target_px = args.logo_size
            detail = ""
            if target_px is None:
                sizing_value = None
                if value is not None:
                    sizing_value = value
                elif not args.clear_value:
                    sizing_value = read_current_value(args.serial)
                if sizing_value:
                    modules = qr_modules_for_logo(sizing_value)
                    target_px = logo_max_px(canvas_px, modules)
                    if target_px < 1:
                        raise ScriptError(
                            "The QR value is too dense to fit a logo on this display"
                        )
                    detail = f"QR {modules} modules on {canvas_px} px canvas"
                else:
                    target_px = fallback_logo_px(canvas_px)
                    detail = (
                        f"current QR value unavailable; using max useful logo size "
                        f"on {canvas_px} px canvas"
                    )
                    if target_px < 1:
                        raise ScriptError(f"Display size {canvas_px} px is too small for a logo")

            temp_logo, summary = optimize_logo(
                args.logo, target_px, trim=not args.no_trim
            )
            print(f"{summary} ({detail}).")
            adb(args.serial, "shell", "mkdir", "-p", REMOTE_LOGO_DIR)
            adb(args.serial, "push", str(temp_logo), REMOTE_LOGO)
            broadcast(args.serial, ACTION_REFRESH)
            print(f"Pushed logo to {REMOTE_LOGO} and refreshed the tile.")
        elif args.refresh:
            broadcast(args.serial, ACTION_REFRESH)
            print("Refreshed the tile.")
    except ScriptError as error:
        print(f"error: {error}", file=sys.stderr)
        return 1
    finally:
        if temp_logo is not None:
            temp_logo.unlink(missing_ok=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
