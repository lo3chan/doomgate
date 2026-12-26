#!/usr/bin/env python3
"""Deterministic procedural 16x16 RGBA textures for DOOMGATE (Wave 8b).

Standard library only (zlib + struct PNG writer). Every texture is generated
from fixed seeds and a stateless integer hash, so rerunning this script
reproduces byte-identical PNGs with no timestamps or platform randomness.

Palette (docs/THEME.md §2):
  gunmetal #3A3E45, trim #23262B, deep shadow #15171A, iron #555B63, worn #6E757E
  deep emerald #1B7F4B, emerald glow #2FD47A, hot core #9BFFC4
  horizon void #0E3B32, arcane teal #19A882, crest #5FFFC0

Outputs (src/main/resources/assets/doomgate/textures/block/):
  gate_block.png       gunmetal ring plate, trim frame, corner bolts, band
  chevron_block.png    Rune Locksocket: gunmetal plate + emerald rune eye
  iris_block.png       iron shutter slats (vertical bars, stretch feature)
  event_horizon.png    green-dominant arcane swirl (render-only, Wave 6+)
  dhd_block.png        Doom Dialer pedestal: gunmetal base, teal arcane
                       circuit cross, emerald rune studs
"""

from __future__ import annotations

import math
import struct
import zlib
from pathlib import Path

SIZE = 16
ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT / "src" / "main" / "resources" / "assets" / "doomgate" / "textures" / "block"

# Palette from docs/THEME.md §2.
GUNMETAL = (0x3A, 0x3E, 0x45)
TRIM = (0x23, 0x26, 0x2B)
SHADOW = (0x15, 0x17, 0x1A)
IRON = (0x55, 0x5B, 0x63)
WORN = (0x6E, 0x75, 0x7E)
DEEP_EMERALD = (0x1B, 0x7F, 0x4B)
EMERALD = (0x2F, 0xD4, 0x7A)
HOT_CORE = (0x9B, 0xFF, 0xC4)
HORIZON_VOID = (0x0E, 0x3B, 0x32)
ARCANE_TEAL = (0x19, 0xA8, 0x82)
CREST = (0x5F, 0xFF, 0xC0)

SEED_GATE = 0x0D007A7E
SEED_CHEVRON = 0x0D00C4E0
SEED_IRIS = 0x0D001215
SEED_HORIZON = 0x0D00B0B1
SEED_DHD = 0x0D00D4D0


def hash_unit(x: int, y: int, seed: int, salt: int = 0) -> float:
    """Stateless deterministic hash in [0, 1) from pixel coords and seed."""
    h = (x * 0x9E3779B1 + y * 0x85EBCA6B + seed * 0xC2B2AE3D + salt * 0x27D4EB2F) & 0xFFFFFFFF
    h ^= h >> 15
    h = (h * 0x2C1B3C6D) & 0xFFFFFFFF
    h ^= h >> 12
    h = (h * 0x297A2D39) & 0xFFFFFFFF
    h ^= h >> 15
    return h / 0x100000000


def clamp_byte(v: float) -> int:
    iv = int(round(v))
    return 0 if iv < 0 else 255 if iv > 255 else iv


def mix(a, b, t: float):
    return tuple(a[i] * (1.0 - t) + b[i] * t for i in range(3))


def jitter(color, x: int, y: int, seed: int, pct: float = 0.05, salt: int = 0):
    """Subtle per-pixel value noise: +/- pct around the palette color."""
    n = hash_unit(x, y, seed, salt)
    factor = 1.0 + (n * 2.0 - 1.0) * pct
    return tuple(clamp_byte(c * factor) for c in color)


def blank(color):
    return [[color for _ in range(SIZE)] for _ in range(SIZE)]


def png_chunk(tag: bytes, data: bytes) -> bytes:
    return (
        struct.pack(">I", len(data))
        + tag
        + data
        + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    )


def write_png(path: Path, pixels) -> None:
    """Write 16x16 8-bit RGBA PNG deterministically (filter 0, zlib level 9)."""
    assert len(pixels) == SIZE and all(len(row) == SIZE for row in pixels)
    raw = bytearray()
    for row in pixels:
        raw.append(0)  # filter type None
        for rgb in row:
            raw.extend((rgb[0], rgb[1], rgb[2], 255))
    ihdr = struct.pack(">IIBBBBB", SIZE, SIZE, 8, 6, 0, 0, 0)  # RGBA
    png = b"\x89PNG\r\n\x1a\n"
    png += png_chunk(b"IHDR", ihdr)
    png += png_chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += png_chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def build_gate_block():
    """Gunmetal ring plate: dark trim border/frame, corner bolts, steel band."""
    seed = SEED_GATE
    pixels = blank(GUNMETAL)
    band_body = mix(GUNMETAL, IRON, 0.55)

    for y in range(SIZE):
        for x in range(SIZE):
            if x in (0, SIZE - 1) or y in (0, SIZE - 1):
                c = TRIM
            elif x in (2, SIZE - 3) or y in (2, SIZE - 3):
                c = TRIM  # recessed inner frame seam
            elif y in (6, 9) and 2 <= x <= SIZE - 3:
                c = TRIM  # reinforcement band trim
            elif y in (7, 8) and 2 <= x <= SIZE - 3:
                c = band_body
            else:
                c = GUNMETAL
            pixels[y][x] = jitter(c, x, y, seed)

    # Subtle worn-edge highlight on the top of the reinforcement band.
    for x in range(3, SIZE - 3):
        if hash_unit(x, 0, seed, 11) < 0.35:
            pixels[7][x] = jitter(mix(band_body, WORN, 0.6), x, 7, seed, 0.04, 12)

    # Four 2x2 corner bolts: top-left specular, iron body, bottom-right shadow.
    for bx, by in ((3, 3), (SIZE - 5, 3), (3, SIZE - 5), (SIZE - 5, SIZE - 5)):
        pixels[by][bx] = jitter(WORN, bx, by, seed, 0.03, 21)
        pixels[by][bx + 1] = jitter(IRON, bx + 1, by, seed, 0.03, 22)
        pixels[by + 1][bx] = jitter(IRON, bx, by + 1, seed, 0.03, 23)
        pixels[by + 1][bx + 1] = jitter(TRIM, bx + 1, by + 1, seed, 0.03, 24)

    return pixels


def build_chevron_block():
    """Rune Locksocket: gunmetal plate with a diamond/eye emerald rune core."""
    seed = SEED_CHEVRON
    pixels = blank(GUNMETAL)
    hot_core_pixels = 0

    for y in range(SIZE):
        for x in range(SIZE):
            if x in (0, SIZE - 1) or y in (0, SIZE - 1):
                c = TRIM
                p = jitter(c, x, y, seed)
            else:
                d = abs(x - 7.5) + abs(y - 7.5)  # integer values on this grid
                if d == 6.0:
                    p = SHADOW  # recessed socket bed outline
                elif d == 5.0:
                    p = ARCANE_TEAL  # rune ring
                elif d == 4.0:
                    p = DEEP_EMERALD  # inner contour
                elif d <= 3.0:
                    p = EMERALD  # emerald glow core
                else:
                    p = jitter(GUNMETAL, x, y, seed)
                    if x in (1, SIZE - 2) and y in (1, SIZE - 2):
                        p = jitter(IRON, x, y, seed, 0.03, 31)
                    elif x in (2, SIZE - 3) and y in (1, SIZE - 2) or x in (1, SIZE - 2) and y in (2, SIZE - 3):
                        p = jitter(TRIM, x, y, seed, 0.03, 32)
            pixels[y][x] = p

    # Hot core: 2x2 center pixels (eye pupil) in #9BFFC4.
    for y in (7, 8):
        for x in (7, 8):
            pixels[y][x] = HOT_CORE
            hot_core_pixels += 1

    return pixels, hot_core_pixels


def build_iris_block():
    """Iron shutter slats: four vertical steel bars with dark trim separators."""
    seed = SEED_IRIS
    pixels = blank(GUNMETAL)
    bar_body = mix(GUNMETAL, IRON, 0.45)

    for y in range(SIZE):
        for x in range(SIZE):
            px = x % 4
            if y in (0, SIZE - 1) or px == 3:
                c = TRIM  # top/bottom rails and vertical bar separators
            elif px == 0:
                c = GUNMETAL
            elif px == 1:
                c = IRON
            else:
                c = bar_body
            # Slight vertical shading: upper slat area brighter, lower darker.
            shade = 1.03 - 0.06 * (y / (SIZE - 1))
            c = tuple(ch * shade for ch in c)
            pixels[y][x] = jitter(c, x, y, seed, 0.05)

    # Two small worn-edge glints per bar (minimal wear).
    for bar in range(4):
        gx = bar * 4 + 1
        pixels[2][gx] = jitter(WORN, gx, 2, seed, 0.03, 41)
        pixels[SIZE - 3][gx] = jitter(IRON, gx, SIZE - 3, seed, 0.03, 42)

    return pixels


def build_event_horizon():
    """Green-dominant arcane swirl: void -> teal -> crest, seeded swirl noise."""
    seed = SEED_HORIZON
    pixels = blank(HORIZON_VOID)

    for y in range(SIZE):
        for x in range(SIZE):
            dx = x - 7.5
            dy = y - 7.5
            r = math.sqrt(dx * dx + dy * dy) / 8.0
            theta = math.atan2(dy, dx)
            n = hash_unit(x, y, seed, 51)
            # Spiral arms with a mild radial falloff toward the crest center.
            swirl = 0.5 + 0.5 * math.sin(3.0 * theta + 8.5 * r + 0.8 * math.sin(4.0 * theta - 3.0 * r))
            t = 0.58 * swirl + 0.30 * (n - 0.5) + 0.16 * (1.0 - min(r, 1.0)) + 0.10
            t = max(0.0, min(1.0, t))

            if t < 0.55:
                c = mix(HORIZON_VOID, ARCANE_TEAL, t / 0.55)
            else:
                c = mix(ARCANE_TEAL, CREST, (t - 0.55) / 0.45)
            rgb = tuple(clamp_byte(ch) for ch in c)

            # Hard palette invariant (SPEC §3 / THEME §2): G > B > R every pixel.
            assert rgb[1] > rgb[2] > rgb[0], f"horizon pixel ({x},{y}) not green-dominant: {rgb}"
            pixels[y][x] = rgb

    return pixels


def build_dhd_block():
    """Doom Dialer pedestal: gunmetal base, trim frame, teal circuit cross, emerald studs."""
    seed = SEED_DHD
    pixels = blank(GUNMETAL)
    stud_pixels = 0

    for y in range(SIZE):
        for x in range(SIZE):
            if x in (0, SIZE - 1) or y in (0, SIZE - 1):
                c = TRIM
            elif x in (2, SIZE - 3) or y in (2, SIZE - 3):
                c = TRIM  # recessed pedestal frame seam
            elif (x in (7, 8) and 5 <= y <= 10) or (y in (7, 8) and 5 <= x <= 10):
                c = ARCANE_TEAL  # arcane circuit cross
            else:
                c = GUNMETAL
            pixels[y][x] = jitter(c, x, y, seed, 0.03 if c == ARCANE_TEAL else 0.05)

    # Four 2x2 emerald rune studs at the cardinal ends of the circuit cross.
    studs = ((7, 3), (7, 11), (3, 7), (11, 7))
    for index, (sx, sy) in enumerate(studs):
        for dy in (0, 1):
            for dx in (0, 1):
                pixels[sy + dy][sx + dx] = jitter(
                    EMERALD, sx + dx, sy + dy, seed, 0.03, 61 + index
                )
                stud_pixels += 1

    # Central 2x2 dial core in the same emerald glow.
    for y in (7, 8):
        for x in (7, 8):
            pixels[y][x] = jitter(EMERALD, x, y, seed, 0.03, 71)
            stud_pixels += 1

    # Four iron corner bolts with a worn top-left specular pixel.
    for bx, by in ((3, 3), (SIZE - 4, 3), (3, SIZE - 4), (SIZE - 4, SIZE - 4)):
        pixels[by][bx] = jitter(IRON, bx, by, seed, 0.03, 81)
        pixels[by][bx - 1 if bx > 7 else bx + 1] = jitter(TRIM, bx, by, seed, 0.03, 82)

    return pixels, stud_pixels


def verify_png(path: Path) -> None:
    data = path.read_bytes()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", f"{path}: bad signature"
    length = struct.unpack(">I", data[8:12])[0]
    tag = data[12:16]
    assert tag == b"IHDR" and length == 13, f"{path}: bad IHDR"
    w, h, depth, ctype, comp, filt, interlace = struct.unpack(">IIBBBBB", data[16:29])
    assert (w, h, depth, ctype, comp, filt, interlace) == (16, 16, 8, 6, 0, 0, 0), (
        f"{path}: IHDR {(w, h, depth, ctype, comp, filt, interlace)}"
    )


def main() -> None:
    gate = build_gate_block()
    chevron, hot_core_pixels = build_chevron_block()
    iris = build_iris_block()
    horizon = build_event_horizon()
    dhd, dhd_stud_pixels = build_dhd_block()

    write_png(OUT_DIR / "gate_block.png", gate)
    write_png(OUT_DIR / "chevron_block.png", chevron)
    write_png(OUT_DIR / "iris_block.png", iris)
    write_png(OUT_DIR / "event_horizon.png", horizon)
    write_png(OUT_DIR / "dhd_block.png", dhd)

    for name in ("gate_block", "chevron_block", "iris_block", "event_horizon", "dhd_block"):
        verify_png(OUT_DIR / f"{name}.png")

    horizon_green = sum(1 for row in horizon for r, g, b in row if g > b > r)
    assert horizon_green == SIZE * SIZE, f"horizon green-dominant pixels: {horizon_green}/256"
    assert hot_core_pixels == 4, f"hot core pixels: {hot_core_pixels}"
    assert dhd_stud_pixels == 20, f"dhd emerald stud pixels: {dhd_stud_pixels}"
    print(f"Wrote 5 textures to {OUT_DIR} (16x16 RGBA8)")
    print(f"event_horizon green-dominant (G>B>R) pixels: {horizon_green}/256")
    print(f"chevron_block hot-core #9BFFC4 pixels: {hot_core_pixels}")
    print(f"dhd_block emerald #2FD47A stud pixels: {dhd_stud_pixels}")


if __name__ == "__main__":
    main()
