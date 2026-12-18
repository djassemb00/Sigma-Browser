#!/usr/bin/env python3
"""Reproducible Play Store artwork for Sigma Browser.

Generates exactly two files, both required by Google Play:

    store/icon-512.png              512 x 512   app icon
    store/feature-graphic-1024x500.png  1024 x 500   feature graphic

Why a script instead of two PNGs in a drawer: the artwork is derived from the
launcher vectors (``ic_launcher_background`` / ``ic_launcher_foreground``), so
when the brand changes the store artwork can be rebuilt instead of redrawn by
hand in an editor nobody else has.

Requires ImageMagick (``convert``) on PATH for path drawing and text. Backgrounds
are written by this script directly, so the gradients are exact.
"""
from __future__ import annotations

import math
import re
import struct
import subprocess
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
STORE = ROOT / "store"

# Brand palette (core/designsystem/theme/Color.kt)
EMERALD_DARK = (0x0B, 0x5F, 0x54)
EMERALD_MID = (0x13, 0x79, 0x6A)
TEAL_LIGHT = (0x1F, 0xA9, 0x8F)
MINT = (0x58, 0xDB, 0xC4)
DEEP = (0x05, 0x24, 0x20)

# Shield geometry, in the 108 dp viewport of ic_launcher_foreground.xml.
OUTER = "M54,26 L76,34 V53 C76,66.5 67.2,77.6 54,82 C40.8,77.6 32,66.5 32,53 V34 Z"
INNER = "M54,37 L67,42 V52.5 C67,62 61.2,69.6 54,72.8 C46.8,69.6 41,62 41,52.5 V42 Z"
SIGMA = "M47.5,48.5 H60.5 M47.5,48.5 L55,56.5 L47.5,64.5 M47.5,64.5 H60.5"


def write_png(path: Path, width: int, height: int, pixels: list[list[tuple[int, int, int]]]) -> None:
    raw = bytearray()
    for row in pixels:
        raw.append(0)  # filter: none
        for r, g, b in row:
            raw += bytes((r, g, b))

    def chunk(tag: bytes, data: bytes) -> bytes:
        return (
            struct.pack(">I", len(data))
            + tag
            + data
            + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        )

    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    path.write_bytes(
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", header)
        + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
        + chunk(b"IEND", b"")
    )


def mix(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))  # type: ignore[return-value]


def three_stop(a, b, c, t: float) -> tuple[int, int, int]:
    """Gradient with a mid stop, matching android:centerColor."""
    return mix(a, b, t / 0.5) if t <= 0.5 else mix(b, c, (t - 0.5) / 0.5)


def icon_background(size: int) -> list[list[tuple[int, int, int]]]:
    """Diagonal gradient, exactly like the adaptive-icon background vector."""
    rows = []
    for y in range(size):
        row = []
        for x in range(size):
            t = (x + y) / (2 * (size - 1))
            row.append(three_stop(EMERALD_DARK, EMERALD_MID, TEAL_LIGHT, t))
        rows.append(row)
    return rows


def feature_background(width: int, height: int) -> list[list[tuple[int, int, int]]]:
    """Deep emerald sweep plus a mint glow behind the mark."""
    glow_x, glow_y, glow_r = width * 0.20, height * 0.85, width * 0.42
    rows = []
    for y in range(height):
        row = []
        for x in range(width):
            base = three_stop(DEEP, EMERALD_DARK, EMERALD_MID, x / (width - 1))
            # Soft radial lift; squared falloff keeps it from looking like a lamp.
            d = math.hypot(x - glow_x, y - glow_y) / glow_r
            if d < 1.0:
                base = mix(base, MINT, 0.30 * (1.0 - d) ** 2)
            row.append(base)
        rows.append(row)
    return rows


def convert(args: list[str]) -> None:
    subprocess.run(["convert", *args], check=True)


def scaled_path(path: str, scale: float, cx: float, cy: float) -> str:
    """Scale the 108-space path data around the mark centre and re-emit SVG syntax."""
    tokens = re.findall(r"[MLHVCZ]|-?\d*\.?\d+", path)
    out: list[str] = []
    i = 0

    def num() -> float:
        nonlocal i
        value = float(tokens[i])
        i += 1
        return value

    while i < len(tokens):
        token = tokens[i]
        i += 1
        if token in ("M", "L"):
            out.append(f"{token}{cx + (num() - 54) * scale:.2f},{cy + (num() - 54) * scale:.2f}")
        elif token == "H":
            out.append(f"H{cx + (num() - 54) * scale:.2f}")
        elif token == "V":
            out.append(f"V{cy + (num() - 54) * scale:.2f}")
        elif token == "C":
            points = [(num(), num()) for _ in range(3)]
            out.append(
                "C"
                + " ".join(f"{cx + (px - 54) * scale:.2f},{cy + (py - 54) * scale:.2f}" for px, py in points)
            )
        elif token == "Z":
            out.append("Z")
        else:
            raise SystemExit(f"unsupported path token in {path!r}: {token}")
    return " ".join(out)


def draw_mark(args: list[str], scale: float, cx: float, cy: float, stroke: float) -> None:
    args += [
        "-fill", "white",
        "-draw", f"path '{scaled_path(OUTER, scale, cx, cy)}'",
        "-fill", "#006B5F",
        "-draw", f"path '{scaled_path(INNER, scale, cx, cy)}'",
        "-fill", "none",
        "-stroke", "white",
        "-strokewidth", f"{stroke:.2f}",
        "-draw", f"stroke-linecap round stroke-linejoin round path '{scaled_path(SIGMA, scale, cx, cy)}'",
        "-stroke", "none",
    ]


def build_icon() -> Path:
    size = 512
    background = STORE / "_icon_bg.png"
    write_png(background, size, size, icon_background(size))
    out = STORE / "icon-512.png"
    args = [str(background)]
    # Mark at 62% of the canvas: big enough to read as a store icon at thumbnail
    # size, small enough that the shield never touches the edges.
    draw_mark(args, scale=(size / 108.0) * 1.45, cx=size / 2, cy=size / 2, stroke=(size / 108.0) * 1.45 * 2.8)
    convert(args + [str(out)])
    background.unlink()
    return out


def build_feature() -> Path:
    width, height = 1024, 500
    background = STORE / "_feature_bg.png"
    write_png(background, width, height, feature_background(width, height))
    out = STORE / "feature-graphic-1024x500.png"

    mark_cx, mark_cy = 176.0, 252.0
    mark_scale = (height / 108.0) * 1.10
    args = [str(background)]
    draw_mark(args, scale=mark_scale, cx=mark_cx, cy=mark_cy, stroke=mark_scale * 2.8)
    args += [
        "-font", "DejaVu-Sans-Bold",
        "-fill", "#FFFFFF",
        "-kerning", "9",
        "-pointsize", "92",
        "-annotate", "+300+252", "SIGMA",
        "-fill", "#58DBC4",
        "-draw", "rectangle 302,282 690,285",
        "-kerning", "3",
        "-fill", "#B9E8DF",
        "-pointsize", "24",
        "-annotate", "+302+336", "PRIVATE  \u00b7  ARABIC  \u00b7  NO ACCOUNTS",
    ]
    convert(args + [str(out)])
    background.unlink()
    return out


def main() -> None:
    STORE.mkdir(exist_ok=True)
    for path in (build_icon(), build_feature()):
        print(f"{path.relative_to(ROOT)}  {path.stat().st_size / 1024:.1f} KiB")


if __name__ == "__main__":
    main()
