#!/usr/bin/env python3
"""Stage 3 builder for Forgotten Swamp Wanderer v5 (ground-up 64x64 redesign).

Outputs (scratch only — does NOT overwrite production v4 assets in src/main/resources yet):
  - <scratch>/fsw_v5_stage3.geo.json        (clean 19-bone rig, 0 legacy, 0 <0.5 paper planes, exact finger joints)
  - <scratch>/fsw_v5_stage3.png             (rich darker high-detail 64x64 bog-oak texture + baked AO + moss-bark transitions)
  - <scratch>/fsw_v5_stage3_glowmask.png    (64x64 RGBA veined ember heart + bright crimson eyes)

Fixes exact finger joint continuity (no floating gaps), adds darker detailed weathered bog-oak mask
and bark, dedicated moss-to-bark transition tile, and veined ember heart-core wrapped across all faces.
"""

import base64
import json
import math
import sys
import uuid
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
GEO_PATH = ROOT / "src/main/resources/assets/swampwanderer/geo/entity/forgotten_swamp_wanderer.geo.json"
TEX_PATH = ROOT / "src/main/resources/assets/swampwanderer/textures/entity/forgotten_swamp_wanderer.png"
GLOW_PATH = ROOT / "src/main/resources/assets/swampwanderer/textures/entity/forgotten_swamp_wanderer_glowmask.png"
BBMODEL_PATH = ROOT / "bbmodels/forgotten_swamp_wanderer.bbmodel"

TEX = 64

# 64x64 Stage 3 atlas layout (dark ancient bog-oak + deep swamp olive + baked AO + veined ember core)
UV_BARK = (0, 0, 24, 32)
UV_MASK = (24, 0, 44, 24)
UV_MOSS = (44, 0, 64, 24)
UV_HEART = (0, 32, 16, 48)
UV_RIB = (16, 32, 32, 48)
UV_FUNGI = (32, 32, 48, 48)
UV_MOSS_BARK = (0, 48, 16, 64)
UV_ROOT_DARK = (32, 48, 48, 64)
UV_ANTLER = (48, 48, 64, 64)


def clamp(v, lo, hi):
    return lo if v < lo else (hi if v > hi else v)


def lerp(a, b, t):
    return a + (b - a) * t


def lerp_rgb(c1, c2, t, a=255):
    t = clamp(t, 0.0, 1.0)
    return (
        int(round(lerp(c1[0], c2[0], t))),
        int(round(lerp(c1[1], c2[1], t))),
        int(round(lerp(c1[2], c2[2], t))),
        a,
    )


def tri_lerp_rgb(c_lo, c_mid, c_hi, t, a=255):
    t = clamp(t, 0.0, 1.0)
    if t < 0.5:
        return lerp_rgb(c_lo, c_mid, t * 2.0, a)
    return lerp_rgb(c_mid, c_hi, (t - 0.5) * 2.0, a)


def _hash2(x, y, seed=0):
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) ^ 0x5BF03635
    n = (n ^ (n >> 13)) * 1274126177
    return ((n ^ (n >> 16)) & 0xFF) / 255.0


def _ramp(palette, t):
    """Quantize value t in [0, 1] to a crisp Minecraft pixel-art palette step."""
    idx = int(round(clamp(t, 0.0, 1.0) * (len(palette) - 1)))
    return palette[idx]


BARK_RAMP = ((28, 22, 18), (44, 35, 28), (60, 48, 38), (76, 62, 49), (94, 77, 61))
ROOT_RAMP = ((20, 15, 12), (32, 25, 20), (46, 36, 29), (60, 48, 38), (74, 60, 48))
RIB_RAMP = ((34, 26, 21), (52, 41, 33), (70, 56, 45), (88, 72, 57), (108, 89, 71))
ANTLER_RAMP = ((38, 30, 24), (56, 45, 36), (74, 60, 48), (92, 76, 61), (110, 92, 74))
MASK_RAMP = ((34, 26, 21), (50, 39, 32), (66, 52, 42), (82, 66, 53), (96, 78, 63))
MOSS_RAMP = ((32, 48, 24), (48, 68, 34), (68, 90, 46), (94, 116, 60), (110, 132, 70))


def _paint_moss_tufts(px, x0, y0, w, h, seed=71, bottom_mask=None):
    """Paint crisp irregular organic Minecraft moss clumps (no repeating grid/plaid pattern!)."""
    grid = [[1] * w for _ in range(h)]
    # Irregular scattered organic clumps of mixed sizes (2x2 & 3x2) instead of a regular 3x3 grid
    num_clumps = (w * h) // 13
    for i in range(num_clumps):
        cx = int(_hash2(i, 1, seed) * w)
        cy = int(_hash2(i, 2, seed + 3) * h)
        wide = _hash2(i, 3, seed + 7) > 0.42
        bright = 4 if _hash2(i, 4, seed + 11) > 0.68 else 3
        # Soft dark underside shadow directly beneath tuft
        sh_pts = ((-1, 1), (0, 1), (1, 1)) if wide else ((0, 1),)
        for dx, dy in sh_pts:
            tx, ty = cx + dx, cy + dy
            if 0 <= tx < w and 0 <= ty < h:
                grid[ty][tx] = 0
        # Mid-olive tuft body
        body_pts = ((-1, 0), (0, 0), (1, 0), (0, -1)) if wide else ((0, 0), (1, 0), (0, -1))
        for dx, dy in body_pts:
            tx, ty = cx + dx, cy + dy
            if 0 <= tx < w and 0 <= ty < h:
                grid[ty][tx] = 2
        # Sunlit top cluster
        if 0 <= cx < w and 0 <= cy < h:
            grid[cy][cx] = bright
        if wide and 0 <= cx + 1 < w and 0 <= cy - 1 < h and _hash2(i, 5, seed + 17) > 0.4:
            grid[cy - 1][cx + 1] = 3

    for y in range(h):
        for x in range(w):
            if bottom_mask is not None and y >= bottom_mask[x]:
                continue
            lvl = grid[y][x]
            if bottom_mask is not None and y == bottom_mask[x] - 1:
                lvl = max(0, lvl - 1)
            rgb = MOSS_RAMP[clamp(lvl, 0, len(MOSS_RAMP) - 1)]
            px[x0 + x, y0 + y] = (rgb[0], rgb[1], rgb[2], 255)


def _paint_bark_tile(px, x0, y0, w, h, ramp, seed=11, underside_ao=False, moss_top=False):
    """Crisp quantized Minecraft pixel-art bark plates w/ defined dark fissures, bevels & knots (ZERO camo noise)."""
    col_breaks = []
    cx = 0
    while cx < w:
        col_breaks.append(cx)
        cx += 3 + int(_hash2(cx, seed, 1) * 3)  # structured 3..5 px wide plates
    plate_id = [[0] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            best_col = 0
            for ci, bx in enumerate(col_breaks):
                drift = int(round((_hash2(ci, y // 4, seed + 3) - 0.5) * 1.2))
                if x >= bx + drift:
                    best_col = ci
            row_off = int(_hash2(best_col, seed, 5) * 7)
            plate_id[y][x] = best_col * 31 + ((y + row_off) // 7)

    knots = ((int(w * 0.30), int(h * 0.34), 1.55), (int(w * 0.72), int(h * 0.70), 1.35))

    for y in range(h):
        vy = y / max(1.0, h - 1.0)
        for x in range(w):
            pid = plate_id[y][x]
            # Structured vertical wood grain on each plate (NO random single-pixel static)
            grain = 0.08 if ((x + (pid % 3)) % 2 == 0) else -0.05
            t = 0.42 + _hash2(pid, 1, seed + 7) * 0.28 + grain
            is_v_crack = x > 0 and plate_id[y][x - 1] != pid
            is_h_crack = y > 0 and plate_id[y - 1][x] != pid and _hash2(x, y, seed + 13) > 0.28
            is_hi = x > 0 and plate_id[y][x - 1] == pid and ((x > 1 and plate_id[y][x - 2] != pid) or (y > 0 and plate_id[y - 1][x] != pid))
            if is_v_crack:
                t = 0.08
            elif is_h_crack:
                t = 0.16
            elif is_hi:
                t = clamp(t + 0.20, 0.0, 1.0)
            for kx, ky, kr in knots:
                d = math.hypot(x - kx, (y - ky) * 0.85)
                if d < kr * 0.55:
                    t = 0.06
                elif d < kr:
                    t = clamp(t + 0.18, 0.0, 1.0)
            if underside_ao:
                t = clamp(t - vy * 0.30 + 0.12, 0.0, 1.0)
            rgb = _ramp(ramp, t)
            px[x0 + x, y0 + y] = (rgb[0], rgb[1], rgb[2], 255)

    if moss_top:
        # Sharp stepped hanging moss fringe + crisp 1px dark cast shadow onto bark beneath it
        fringe = [4 + int(round((_hash2(x // 2, 0, seed + 67) * 3.0) + (1.0 if x % 3 == 1 else -0.5))) for x in range(w)]
        fringe = [clamp(f, 3, 7) for f in fringe]
        for x in range(w):
            sy = fringe[x]
            if 0 <= sy < h:
                r, g, b, _ = px[x0 + x, y0 + sy]
                px[x0 + x, y0 + sy] = (int(r * 0.56), int(g * 0.58), int(b * 0.52), 255)
        _paint_moss_tufts(px, x0, y0, w, h, seed=seed + 71, bottom_mask=fringe)


def generate_textures():
    tex = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
    glow = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
    px = tex.load()
    gpx = glow.load()

    # 1) Crisp quantized dark peat-oak bark (0..23, 0..31) — ZERO green camo specks
    _paint_bark_tile(px, 0, 0, 24, 32, BARK_RAMP, seed=11)

    # 2) Crisp carved dark bog-oak mask face (24..43, 0..23) — structured planks + weather notches + AO
    for y in range(24):
        vy = y / 23.0
        for x in range(24, 44):
            lx = x - 24
            plank_tone = (0.06, -0.05, 0.05, -0.06)[min(3, lx // 5)]
            grain = 0.07 if ((lx + (y // 6)) % 2 == 0) else -0.05
            seam = -0.24 if lx in (5, 14) else 0.0
            notch = -0.20 if ((lx in (3, 16) and 13 <= y <= 17) or (lx in (8, 11) and y in (3, 4, 19, 20))) else 0.0
            edge_dist = min(lx, 19 - lx, y, 23 - y)
            edge_ao = -0.22 if edge_dist == 0 else (-0.10 if edge_dist == 1 else 0.0)
            brow_ao = -0.16 if y == 5 else (-0.08 if y == 4 else 0.0)
            t = clamp(0.50 + plank_tone + grain + seam + notch + edge_ao + brow_ao + (1.0 - vy) * 0.14, 0.0, 1.0)
            rgb = _ramp(MASK_RAMP, t)
            px[x, y] = (rgb[0], rgb[1], rgb[2], 255)

    # Bold symmetric 4x4 eye sockets (4..7 and 12..15) with shadowed rim AO + piercing crimson eyes + tears
    for eye_x0 in (4, 12):
        for dy in range(5, 11):
            for dx in range(eye_x0 - 1, eye_x0 + 5):
                if 0 <= dx < 20 and 0 <= dy < 24 and not (eye_x0 <= dx < eye_x0 + 4 and 6 <= dy < 10):
                    r, g, b, _ = px[24 + dx, dy]
                    px[24 + dx, dy] = (int(r * 0.72), int(g * 0.68), int(b * 0.66), 255)
        for dy in range(6, 10):
            for dx in range(eye_x0, eye_x0 + 4):
                px[24 + dx, dy] = (12, 4, 6, 255)
        for dy in (7, 8):
            for dx in (eye_x0, eye_x0 + 3):
                col = (232, 32, 32, 255)
                px[24 + dx, dy] = col
                gpx[24 + dx, dy] = col
            for dx in (eye_x0 + 1, eye_x0 + 2):
                core = (255, 118, 98, 255)
                px[24 + dx, dy] = core
                gpx[24 + dx, dy] = core
        tears = (
            (0, 10, (124, 14, 18, 255), False), (0, 11, (104, 13, 16, 255), False),
            (0, 12, (84, 11, 14, 255), False),  (0, 13, (66, 10, 13, 255), False),
            (1, 10, (192, 20, 24, 255), True),  (1, 11, (168, 18, 22, 255), True),
            (1, 12, (148, 16, 20, 255), False), (1, 13, (128, 14, 18, 255), False),
            (1, 14, (108, 13, 16, 255), False), (1, 15, (88, 12, 15, 255), False),
            (1, 16, (72, 11, 14, 255), False),  (1, 17, (58, 10, 12, 255), False),
            (2, 10, (186, 20, 24, 255), True),  (2, 11, (158, 17, 21, 255), False),
            (2, 12, (136, 15, 19, 255), False), (2, 13, (112, 14, 18, 255), False),
            (2, 14, (90, 12, 15, 255), False),  (2, 15, (70, 11, 14, 255), False),
            (3, 10, (120, 14, 18, 255), False), (3, 11, (100, 13, 16, 255), False),
            (3, 12, (78, 11, 14, 255), False),
        )
        for ox, ty, col, do_glow in tears:
            px[24 + eye_x0 + ox, ty] = col
            if do_glow:
                gpx[24 + eye_x0 + ox, ty] = (165, 18, 22, 255)

    # 3) Crisp clustered pixel-art moss tufts (44..63, 0..23) — ZERO blurry gradients!
    _paint_moss_tufts(px, 44, 0, 20, 24, seed=71)

    # 4) Veined deep crimson ember heart-core (0..15, 32..47)
    for y in range(32, 48):
        ly = (y - 32 - 7.5) / 7.5
        for x in range(16):
            lx = (x - 7.5) / 7.5
            r = math.hypot(lx, ly)
            core = clamp(1.0 - r * 1.02, 0.0, 1.0)
            vein = abs(math.sin((lx * 5.2 + math.sin(ly * 3.8) * 0.9))) > 0.91 and r > 0.22
            vein2 = abs(math.cos((ly * 4.8 + math.sin(lx * 3.2) * 0.8))) > 0.93 and r > 0.28
            if vein or vein2:
                rgb = (24, 10, 10)
                ga_t = 0.0
            else:
                rgb = _ramp(((26, 5, 7), (78, 10, 12), (138, 16, 18), (192, 28, 26), (232, 52, 42)), core * 1.12)
                ga_t = clamp((core - 0.10) * 1.14, 0.0, 1.0)
            px[x, y] = (rgb[0], rgb[1], rgb[2], 255)
            if ga_t > 0.10:
                gpx[x, y] = (
                    int(lerp(108, 232, ga_t)),
                    int(lerp(12, 48, ga_t)),
                    int(lerp(14, 38, ga_t)),
                    int(clamp(ga_t * 200, 0, 255)),
                )

    # 5) Crisp bone-wood ribs w/ underside AO (16..31, 32..47)
    _paint_bark_tile(px, 16, 32, 16, 16, RIB_RAMP, seed=53, underside_ao=True)

    # 6) Crisp dusk-rose shelf mushroom (32..47, 32..47)
    fungi_ramp = ((78, 52, 56), (104, 72, 74), (128, 94, 96), (154, 118, 114))
    for y in range(32, 48):
        vy = (y - 32) / 15.0
        for x in range(32, 48):
            lx = (x - 32) / 15.0
            ring = 0.16 if (int(math.hypot(lx - 0.5, vy - 0.15) * 6.0) % 2 == 0) else -0.08
            rim = 0.22 if (vy < 0.16 or lx < 0.12 or lx > 0.88) else 0.0
            rgb = _ramp(fungi_ramp, (1.0 - vy) * 0.48 + ring + rim)
            px[x, y] = (rgb[0], rgb[1], rgb[2], 255)

    # 7) Crisp stepped moss-to-bark transition tile w/ 1px cast shadow (0..15, 48..63)
    _paint_bark_tile(px, 0, 48, 16, 16, BARK_RAMP, seed=43, moss_top=True)

    # 8) Dark root-buttress / interior bark (32..47, 48..63)
    _paint_bark_tile(px, 32, 48, 16, 16, ROOT_RAMP, seed=61)

    # 9) Crisp weathered dead-wood antler bark (48..63, 48..63) — ZERO green camo specks
    _paint_bark_tile(px, 48, 48, 16, 16, ANTLER_RAMP, seed=79)

    return tex, glow


def _rot_xyz_mc(v, rx_deg, ry_deg, rz_deg):
    """Exact GeckoLib/Blockbench intrinsic ZYX rotation: v' = Rz * Ry * Rx * v."""
    x, y, z = v
    c, s = math.cos(math.radians(rx_deg)), math.sin(math.radians(rx_deg))
    y, z = y * c - z * s, y * s + z * c
    c, s = math.cos(math.radians(ry_deg)), math.sin(math.radians(ry_deg))
    x, z = x * c + z * s, -x * s + z * c
    c, s = math.cos(math.radians(rz_deg)), math.sin(math.radians(rz_deg))
    x, y = x * c - y * s, x * s + y * c
    return (x, y, z)


def make_finger_chain(knuckle_json, s1, rot1, s2, rot2, seed_base):
    """Build a tightly connected 2-segment finger in exact GeckoLib entity space (ZERO floating gaps!).

    Segment 1 embeds 0.65 units inside the palm at knuckle_json; Segment 2 pivots directly at
    Segment 1's rotated distal joint and embeds 0.55 units deep inside it.
    """
    kx, ky, kz = knuckle_json
    w1, h1, d1 = s1
    w2, h2, d2 = s2
    emb1, emb2 = 0.65, 0.55

    c1 = cube_texel(
        (kx - w1 * 0.5, ky - h1 + emb1, kz - d1 * 0.5),
        s1, UV_BARK, rot=rot1, pivot=(kx, ky, kz), seed=seed_base,
    )
    # Exact GeckoLib BakedModelFactory transforms: r_mc = (-rx, -ry, +rz), p_mc = (-x, y, z)
    v_local = (0.0, -(h1 - emb1), 0.0)
    rx1, ry1, rz1 = rot1
    dv_mc = _rot_xyz_mc(v_local, -rx1, -ry1, rz1)
    jx, jy, jz = kx - dv_mc[0], ky + dv_mc[1], kz + dv_mc[2]

    c2 = cube_texel(
        (jx - w2 * 0.5, jy - h2 + emb2, jz - d2 * 0.5),
        s2, UV_ANTLER, rot=rot2, pivot=(jx, jy, jz), seed=seed_base + 1,
    )
    return [c1, c2]


def cube_texel(origin, size, rect, inflate=0.0, rot=None, pivot=None, seed=0, face_overrides=None, density=1.15):
    u0, v0, u1, v1 = rect
    tw, th = u1 - u0, v1 - v0
    sx, sy, sz = size
    dims = {
        "north": (sx, sy), "south": (sx, sy),
        "east": (sz, sy), "west": (sz, sy),
        "up": (sx, sz), "down": (sx, sz),
    }
    uv = {}
    for fi, fn in enumerate(("north", "east", "south", "west", "up", "down")):
        fw, fh = dims[fn]
        uw = max(2, min(tw, int(round(fw * density))))
        vh = max(2, min(th, int(round(fh * density))))
        ox = int(_hash2(seed, fi, 101) * max(0, tw - uw))
        oy = 0 if rect == UV_MOSS_BARK else int(_hash2(seed, fi, 103) * max(0, th - vh))
        uv[fn] = {"uv": [u0 + ox, v0 + oy], "uv_size": [uw, vh]}
    if face_overrides:
        for fn, frect in face_overrides.items():
            fu0, fv0, fu1, fv1 = frect
            uv[fn] = {"uv": [fu0, fv0], "uv_size": [fu1 - fu0, fv1 - fv0]}
    c = {"origin": [round(float(v), 3) for v in origin], "size": [round(float(v), 3) for v in size], "uv": uv}
    if inflate:
        c["inflate"] = round(float(inflate), 3)
    if rot is not None:
        c["rotation"] = [round(float(v), 2) for v in rot]
    if pivot is not None:
        c["pivot"] = [round(float(v), 3) for v in pivot]
    return c


def build_stage1_bones():
    bones = []

    def add(name, parent=None, pivot=(0, 0, 0), cubes=None, rot=None):
        b = {"name": name, "pivot": [round(float(v), 3) for v in pivot]}
        if parent is not None:
            b["parent"] = parent
        if rot is not None:
            b["rotation"] = [round(float(v), 2) for v in rot]
        if cubes:
            b["cubes"] = cubes
        bones.append(b)

    add("root", None, (0, 0, 0))

    # Pelvis — compact sculpted bark waist joined cleanly into A-frame thighs (NO paper planes!)
    add("pelvis", "root", (0, 26, 0), [
        cube_texel((-5.5, 24.2, -3.5), (11.0, 5.4, 7.0), UV_ROOT_DARK, seed=1),
        cube_texel((-5.9, 25.8, -3.7), (2.9, 3.4, 7.4), UV_MOSS, seed=2),
        cube_texel((3.0, 25.8, -3.7), (2.9, 3.4, 7.4), UV_MOSS, seed=3),
        cube_texel((-3.2, 27.5, 2.4), (6.4, 1.9, 1.4), UV_MOSS, seed=4),
    ])

    # Torso — V-tapered hollow trunk, deep dark cavity, recessed crimson core, 4 pairs of curved ribs,
    # volumetric stepped collar moss & 2 small right-shoulder shelf mushrooms.
    add("torso", "pelvis", (0, 29, 0), [
        # Deep recessed spine/back wall (z=1.8..5.4) + smooth hunched upper back
        cube_texel((-5.6, 29.5, 1.8), (11.2, 17.5, 3.6), UV_ROOT_DARK, seed=10),
        cube_texel((-6.4, 40.4, 2.3), (12.8, 7.8, 3.8), UV_BARK, rot=(-8, 0, 0), pivot=(0, 40.8, 4.4), seed=11),
        cube_texel((-6.8, 46.2, 2.1), (13.6, 1.8, 3.9), UV_MOSS, rot=(-8, 0, 0), pivot=(0, 40.8, 4.4), seed=12),
        # Narrow V-tapered lower waist transitioning up to wider chest (offset z_max so zero coplanar Z-fight)
        cube_texel((-4.6, 29.0, -3.0), (9.2, 4.0, 4.9), UV_BARK, seed=13),
        cube_texel((-5.2, 32.2, -2.8), (10.4, 2.0, 4.6), UV_ROOT_DARK, seed=14),
        # Dense tangled gnarled root interior (never an empty box!)
        cube_texel((-1.1, 32.8, 0.2), (2.2, 10.6, 1.9), UV_ROOT_DARK, rot=(0, 0, -4), pivot=(0.0, 38.0, 1.1), seed=150),
        cube_texel((-4.6, 33.4, -0.6), (2.1, 9.6, 2.2), UV_ROOT_DARK, rot=(0, 12, 16), pivot=(-3.6, 38.0, 0.4), seed=151),
        cube_texel((2.5, 33.4, -0.6), (2.1, 9.6, 2.2), UV_ROOT_DARK, rot=(0, -12, -16), pivot=(3.6, 38.0, 0.4), seed=152),
        cube_texel((-3.2, 39.2, -1.8), (2.0, 4.8, 2.0), UV_ROOT_DARK, rot=(14, 0, -32), pivot=(-2.2, 41.4, -0.8), seed=153),
        cube_texel((1.2, 33.2, -1.7), (2.0, 4.8, 2.0), UV_ROOT_DARK, rot=(-12, 0, -30), pivot=(2.2, 35.6, -0.7), seed=154),
        # Layered 3D organic crimson heart-core tucked deep INSIDE the tangled roots (FULL-TILE veined ember wrap!)
        cube_texel((-1.7, 35.6, -1.1), (3.4, 4.6, 2.2), UV_HEART, rot=(0, 0, 10), pivot=(0.0, 37.9, 0.0), seed=15,
                   face_overrides={fn: UV_HEART for fn in ("north", "east", "south", "west", "up", "down")}),
        cube_texel((-1.2, 36.3, -1.7), (2.4, 3.2, 2.6), UV_HEART, rot=(8, 18, -14), pivot=(0.0, 37.9, -0.4), seed=155,
                   face_overrides={fn: UV_HEART for fn in ("north", "east", "south", "west", "up", "down")}),
        # Side trunk pillars framing the hollow chest cavity
        cube_texel((-7.2, 32.5, -3.6), (2.8, 11.4, 6.0), UV_BARK, rot=(0, 0, -6), pivot=(-5.8, 33.0, -0.6), seed=16),
        cube_texel((4.4, 32.5, -3.6), (2.8, 11.4, 6.0), UV_BARK, rot=(0, 0, 6), pivot=(5.8, 33.0, -0.6), seed=17),
        # Collarbone beam (intentionally narrower than Stage 2 shoulder pauldrons for crisp neck/shoulder step!)
        cube_texel((-7.6, 43.2, -4.4), (15.2, 4.8, 8.8), UV_BARK, seed=18),
        # Volumetric stepped collar moss cushions (left/right edges, front collarbone stays warm bark)
        cube_texel((-7.7, 46.8, -0.4), (4.2, 1.6, 5.0), UV_MOSS, seed=19),
        cube_texel((3.5, 46.8, -0.4), (4.2, 1.6, 5.0), UV_MOSS, seed=20),
        # Small right-shoulder shelf mushrooms (entity's right = -X)
        cube_texel((-8.4, 48.2, -1.8), (2.2, 0.85, 2.0), UV_FUNGI, seed=21),
        cube_texel((-7.1, 48.9, -0.6), (1.6, 0.7, 1.5), UV_FUNGI, seed=22),
        # 4 pairs of curved volumetric wooden ribs wrapping tightly around the tangled root-heart!
        # Left ribs (+X in Bedrock JSON)
        cube_texel((0.5, 41.8, -4.95), (6.7, 1.45, 1.7), UV_RIB, rot=(0, -14, 6), pivot=(6.8, 42.5, -3.9), seed=30),
        cube_texel((0.6, 39.1, -5.2), (6.6, 1.45, 1.75), UV_RIB, rot=(0, -12, 2), pivot=(6.7, 39.8, -4.0), seed=31),
        cube_texel((0.7, 36.4, -5.1), (6.3, 1.4, 1.7), UV_RIB, rot=(0, -11, -2), pivot=(6.5, 37.1, -3.9), seed=32),
        cube_texel((0.9, 33.8, -4.75), (5.9, 1.35, 1.55), UV_RIB, rot=(0, -10, -5), pivot=(6.2, 34.4, -3.8), seed=33),
        # Right ribs (-X in Bedrock JSON)
        cube_texel((-7.2, 41.8, -4.95), (6.7, 1.45, 1.7), UV_RIB, rot=(0, 14, -6), pivot=(-6.8, 42.5, -3.9), seed=34),
        cube_texel((-7.2, 39.1, -5.2), (6.6, 1.45, 1.75), UV_RIB, rot=(0, 12, -2), pivot=(-6.7, 39.8, -4.0), seed=35),
        cube_texel((-7.0, 36.4, -5.1), (6.3, 1.4, 1.7), UV_RIB, rot=(0, 11, 2), pivot=(-6.5, 37.1, -3.9), seed=36),
        cube_texel((-6.8, 33.8, -4.75), (5.9, 1.35, 1.55), UV_RIB, rot=(0, 10, 5), pivot=(-6.2, 34.4, -3.8), seed=37),
    ])

    # Recessed neck leaning slightly forward (Bedrock rotX=+6 tilts head forward in GeckoLib!)
    add("neck_head", "torso", (0, 47.5, -1.6), [
        cube_texel((-3.1, 46.2, -3.6), (6.2, 3.6, 5.2), UV_ROOT_DARK, seed=40),
    ], rot=(6, 0, 0))

    # Solid carved wooden mask head (zero coplanar faces -> ZERO Z-fighting!) + wide asymmetric antlers
    head_cubes = [
        # Main head block: north face directly carries the carved mask + wide crimson eyes + blood tears
        cube_texel((-4.5, 47.0, -6.2), (9.0, 11.2, 7.6), UV_BARK, seed=42,
                   face_overrides={"north": UV_MASK}),
        # Carved cheek bevels inset cleanly behind mask & below/above top/bottom edges
        cube_texel((-4.9, 48.2, -4.9), (0.9, 8.8, 5.6), UV_ROOT_DARK, seed=43),
        cube_texel((4.0, 48.2, -4.9), (0.9, 8.8, 5.6), UV_ROOT_DARK, seed=44),
        # Rear volumetric mossy cap blended smoothly into dark bark sides/back
        cube_texel((-4.7, 53.8, -3.6), (9.4, 4.6, 5.6), UV_MOSS_BARK, seed=46,
                   face_overrides={"up": UV_MOSS}),
    ]

    # Wide asymmetric dead-wood oak antler crown (24 thin sharp branch cubes, 0.85..1.55 thick, 55-64° sweep)
    for sgn, h_boost, yaw_off, extra_spread in ((1.0, 1.0, 4.0, 4.0), (-1.0, 0.90, -5.0, 0.0)):
        def sx(x, w):
            return x if sgn > 0 else -(x + w)

        head_cubes += [
            # Tapered base erupting from temple
            cube_texel((sx(3.6, 1.55), 54.4, -2.2), (1.55, 5.6, 1.55), UV_ANTLER,
                       rot=(0, yaw_off, sgn * (42 + extra_spread * 0.4)), pivot=(sgn * 4.2, 55.0, -1.3), seed=50),
            # Wide sweeping primary limb (56-62°!)
            cube_texel((sx(5.8, 1.35), 57.2, -2.1), (1.35, 6.6 * h_boost, 1.35), UV_ANTLER,
                       rot=(-5, yaw_off, sgn * (58 + extra_spread)), pivot=(sgn * 6.4, 58.0, -1.3), seed=51),
            # Mid-crown upward curving main beam
            cube_texel((sx(9.2, 1.25), 59.0, -2.0), (1.25, 6.5 * h_boost, 1.25), UV_ANTLER,
                       rot=(4, 0, sgn * (28 + extra_spread * 0.5)), pivot=(sgn * 9.8, 59.5, -1.3), seed=52),
            # Tall upper main tine
            cube_texel((sx(11.3, 1.05), 63.6, -1.9), (1.05, 5.3 * h_boost, 1.05), UV_ANTLER,
                       rot=(-8, 0, sgn * (-4 + extra_spread * 0.4)), pivot=(sgn * 11.9, 64.0, -1.3), seed=53),
            # Inner crown fork
            cube_texel((sx(7.6, 1.05), 60.6, -1.9), (1.05, 5.0 * h_boost, 1.05), UV_ANTLER,
                       rot=(12, 0, sgn * -36), pivot=(sgn * 8.4, 61.0, -1.3), seed=54),
            cube_texel((sx(5.7, 0.85), 63.6, -1.6), (0.85, 3.5 * h_boost, 0.85), UV_ANTLER,
                       rot=(14, 0, sgn * -16), pivot=(sgn * 6.2, 64.0, -1.1), seed=55),
            # Wide outer sweeping spur
            cube_texel((sx(10.0, 1.05), 59.8, -1.8), (1.05, 5.4 * h_boost, 1.05), UV_ANTLER,
                       rot=(-12, 0, sgn * 64), pivot=(sgn * 10.4, 60.2, -1.2), seed=56),
            cube_texel((sx(13.4, 0.85), 61.2, -2.1), (0.85, 3.4 * h_boost, 0.85), UV_ANTLER,
                       rot=(-18, 0, sgn * 30), pivot=(sgn * 13.8, 61.6, -1.6), seed=57),
            # Forward brow tine
            cube_texel((sx(5.8, 0.95), 57.8, -3.2), (0.95, 4.2 * h_boost, 0.95), UV_ANTLER,
                       rot=(-42, 0, sgn * 42), pivot=(sgn * 6.4, 58.2, -2.2), seed=58),
            # Backward balancing twig
            cube_texel((sx(8.0, 0.9), 59.4, -0.8), (0.9, 4.0 * h_boost, 0.9), UV_ANTLER,
                       rot=(34, 0, sgn * 30), pivot=(sgn * 8.4, 59.8, -1.0), seed=59),
            # High outer Y-tip twig
            cube_texel((sx(11.6, 0.85), 65.2, -1.8), (0.85, 3.5 * h_boost, 0.85), UV_ANTLER,
                       rot=(6, 0, sgn * 44), pivot=(sgn * 12.0, 65.6, -1.3), seed=60),
            # High inner Y-tip twig
            cube_texel((sx(10.5, 0.85), 66.0, -2.2), (0.85, 2.9 * h_boost, 0.85), UV_ANTLER,
                       rot=(-14, 0, sgn * -30), pivot=(sgn * 11.1, 66.4, -1.8), seed=61),
        ]

    add("head", "neck_head", (0, 47.5, -1.6), head_cubes)

    # Empty dagger locator bones (real Twin Bog-Iron Fangs attached via BlockAndItemGeoLayer in-game)
    add("dagger_rose", "torso", (5.4, 48.2, -0.4))
    add("dagger_amber", "torso", (4.2, 40.8, -4.6))

    # === STAGE 2: ARMS (raised mossy pauldrons w/ 3D stepped overhangs, mushrooms, fanned 2-segment claws) ===
    for side, sgn in (("left", 1.0), ("right", -1.0)):
        def sx(x, w):
            return x if sgn > 0 else -(x + w)

        px_arm = sgn * 10.6
        arm_cubes = [
            # Upper arm gnarled bark core
            cube_texel((sx(7.9, 5.4), 33.4, -3.0), (5.4, 13.0, 6.0), UV_BARK, seed=70 + int(sgn)),
            # Outer muscle bark ridge
            cube_texel((sx(13.0, 0.9), 34.4, -1.9), (0.9, 7.6, 3.8), UV_ROOT_DARK, seed=72 + int(sgn)),
            # Distinct raised mossy shoulder pauldron (top y=49.0, stepped above collarbone y=48.0!)
            cube_texel((sx(7.3, 6.6), 43.8, -3.7), (6.6, 5.2, 7.4), UV_MOSS, seed=74 + int(sgn)),
            # Volumetric 3D stepped moss-to-bark overhangs (thickness >= 0.85, zero paper planes, baked cast shadow!)
            cube_texel((sx(13.4, 1.0), 40.4, -3.4), (1.0, 3.85, 3.2), UV_MOSS_BARK, seed=76 + int(sgn)),
            cube_texel((sx(13.4, 0.95), 41.2, 0.0), (0.95, 3.05, 3.4), UV_MOSS_BARK, seed=77 + int(sgn)),
            cube_texel((sx(7.6, 3.0), 40.6, -4.1), (3.0, 3.8, 0.9), UV_MOSS_BARK, seed=78 + int(sgn)),
            cube_texel((sx(10.8, 2.8), 41.4, -4.05), (2.8, 3.0, 0.85), UV_MOSS_BARK, seed=79 + int(sgn)),
            cube_texel((sx(7.6, 6.0), 41.0, 3.2), (6.0, 3.4, 0.9), UV_MOSS_BARK, seed=80 + int(sgn)),
        ]
        if sgn < 0:
            # Small outer shoulder shelf mushroom on entity's right (-X)
            arm_cubes.append(cube_texel((-15.7, 37.8, -0.8), (2.2, 0.85, 2.0), UV_FUNGI, seed=81))

        add(f"{side}_arm", "torso", (px_arm, 45.8, 0.0), arm_cubes, rot=(0, 0, sgn * -10))

        fore_cubes = [
            # Slightly tapered gnarled forearm
            cube_texel((sx(8.1, 5.0), 21.4, -2.8), (5.0, 12.8, 5.6), UV_BARK, seed=82 + int(sgn)),
            # Dark carved elbow joint cap (NO green elbow rings!)
            cube_texel((sx(7.9, 5.4), 32.0, -3.0), (5.4, 2.8, 6.0), UV_ROOT_DARK, seed=84 + int(sgn)),
            # Outer bark ridge
            cube_texel((sx(12.9, 0.85), 22.8, -1.6), (0.85, 8.2, 3.2), UV_ROOT_DARK, seed=86 + int(sgn)),
        ]
        if sgn > 0:
            fore_cubes += [
                cube_texel((13.0, 29.0, -1.1), (2.5, 0.85, 2.2), UV_FUNGI, seed=88),
                cube_texel((13.0, 26.6, -2.0), (2.9, 0.95, 2.4), UV_FUNGI, seed=89),
            ]
        else:
            fore_cubes.append(cube_texel((-15.6, 27.8, -1.5), (2.6, 0.9, 2.2), UV_FUNGI, seed=90))

        add(f"{side}_forearm", f"{side}_arm", (px_arm, 33.8, 0.0), fore_cubes, rot=(-10, 0, sgn * 5))

        # Sculpted palm + wrist collar + EXACT joint-chained 3 fingers + separated opposing thumb!
        hand_cubes = [
            cube_texel((sx(8.4, 4.4), 17.2, -2.7), (4.4, 4.6, 5.4), UV_ROOT_DARK, seed=92 + int(sgn)),
            cube_texel((sx(8.2, 4.8), 20.8, -2.85), (4.8, 1.4, 5.7), UV_ROOT_DARK, seed=93 + int(sgn)),
            cube_texel((sx(11.9, 1.0), 17.9, -2.2), (1.0, 3.0, 4.4), UV_BARK, seed=94 + int(sgn)),
        ]
        # 3 outer fingers anchored inside solid palm edge (x_center = sgn*11.7) curving smoothly inward
        hand_cubes += make_finger_chain((sgn * 11.7, 17.6, -1.9), (1.35, 4.4, 1.45), (-8, 0, sgn * 16), (1.15, 4.0, 1.25), (-12, 0, sgn * 42), 96 + int(sgn) * 10)
        hand_cubes += make_finger_chain((sgn * 11.7, 17.6, 0.0),  (1.45, 4.9, 1.50), (0, 0, sgn * 18),  (1.20, 4.3, 1.30), (0, 0, sgn * 44),   98 + int(sgn) * 10)
        hand_cubes += make_finger_chain((sgn * 11.7, 17.6, 1.9),  (1.35, 4.2, 1.45), (8, 0, sgn * 16),  (1.15, 3.8, 1.25), (12, 0, sgn * 42),  100 + int(sgn) * 10)
        # Opposing thumb clearly separated on inner-front corner of palm (x_center = sgn*9.1, z = -2.1)
        hand_cubes += make_finger_chain((sgn * 9.1, 18.0, -2.1),  (1.35, 3.4, 1.35), (-28, 0, sgn * -22), (1.15, 2.8, 1.15), (-10, 0, sgn * 18), 102 + int(sgn) * 10)
        add(f"{side}_hand", f"{side}_forearm", (px_arm, 21.6, 0.0), hand_cubes)

    # === STAGE 2: WIDE A-FRAME LEGS, CARVED KNEES & 5-WAY SPLAYED BUTTRESS ROOT FEET ===
    for side, sgn in (("left", 1.0), ("right", -1.0)):
        cx = sgn * 4.3
        add(f"{side}_leg", "pelvis", (cx, 25.2, 0.0), [
            cube_texel((cx - 2.75, 13.0, -2.9), (5.5, 13.2, 5.8), UV_BARK, seed=110 + int(sgn)),
            # Compact organic moss-to-bark transition cap over top of thigh (NO "green shorts"!)
            cube_texel((cx - 2.95, 21.6, -3.1), (5.9, 4.4, 6.2), UV_MOSS_BARK, seed=112 + int(sgn),
                       face_overrides={"up": UV_MOSS}),
        ], rot=(0, 0, sgn * -14))

        add(f"{side}_shin", f"{side}_leg", (cx, 13.4, 0.0), [
            cube_texel((cx - 3.0, 2.2, -3.1), (6.0, 11.8, 6.2), UV_BARK, seed=116 + int(sgn)),
            # Distinct carved dark-wood knee joint block + blended moss-to-bark front cap
            cube_texel((cx - 2.8, 10.6, -4.0), (5.6, 3.8, 2.0), UV_ROOT_DARK, seed=118 + int(sgn)),
            cube_texel((cx - 2.6, 12.2, -4.15), (5.2, 2.32, 0.95), UV_MOSS_BARK, seed=120 + int(sgn),
                       face_overrides={"up": UV_MOSS}),
            # Outer buttress flute tapering smoothly down into the root foot
            cube_texel((cx + sgn * 2.7 - 0.95, 2.6, -1.8), (1.9, 7.6, 3.6), UV_ROOT_DARK,
                       rot=(0, 0, sgn * -7), pivot=(cx + sgn * 2.7, 6.0, 0.0), seed=122 + int(sgn)),
        ], rot=(0, 0, sgn * 14))

        add(f"{side}_foot", f"{side}_shin", (cx, 3.0, 0.0), [
            # Solid ground anchor base
            cube_texel((cx - 3.6, 0.0, -3.7), (7.2, 3.8, 7.4), UV_ROOT_DARK, seed=124 + int(sgn)),
            # 1) Front-inner 2-segment buttress root
            cube_texel((cx - sgn * 1.3 - 1.05, 1.0, -6.1), (2.1, 2.6, 3.7), UV_ROOT_DARK,
                       rot=(26, sgn * 18, 0), pivot=(cx - sgn * 1.3, 3.0, -3.0), seed=126 + int(sgn)),
            cube_texel((cx - sgn * 2.0 - 0.85, 0.0, -9.0), (1.7, 1.8, 3.5), UV_ROOT_DARK,
                       rot=(8, sgn * 22, 0), pivot=(cx - sgn * 2.0, 0.9, -5.7), seed=127 + int(sgn)),
            # 2) Front-outer 2-segment buttress root
            cube_texel((cx + sgn * 2.1 - 1.05, 1.0, -6.5), (2.1, 2.6, 3.9), UV_ROOT_DARK,
                       rot=(26, sgn * -24, 0), pivot=(cx + sgn * 2.1, 3.0, -3.0), seed=128 + int(sgn)),
            cube_texel((cx + sgn * 3.3 - 0.85, 0.0, -9.7), (1.7, 1.8, 3.7), UV_ROOT_DARK,
                       rot=(8, sgn * -28, 0), pivot=(cx + sgn * 3.3, 0.9, -6.1), seed=129 + int(sgn)),
            # 3) Outer-side 2-segment buttress root
            cube_texel((cx + sgn * 4.2 - 1.75, 1.0, -1.55), (3.6, 2.6, 3.1), UV_ROOT_DARK,
                       rot=(0, 0, sgn * -28), pivot=(cx + sgn * 2.9, 3.0, 0.0), seed=130 + int(sgn)),
            cube_texel((cx + sgn * 7.0 - 1.65, 0.0, -1.15), (3.3, 1.8, 2.3), UV_ROOT_DARK,
                       rot=(0, 0, sgn * -10), pivot=(cx + sgn * 5.4, 0.9, 0.0), seed=131 + int(sgn)),
            # 4) Shorter inner-brace root toe (clean separation gap between feet!)
            cube_texel((cx - sgn * 3.1 - 1.0, 0.0, -1.25), (2.0, 2.0, 2.5), UV_ROOT_DARK,
                       rot=(0, 0, sgn * 22), pivot=(cx - sgn * 2.4, 1.4, 0.0), seed=132 + int(sgn)),
            # 5) Rear-brace 2-segment buttress root
            cube_texel((cx - 1.35, 0.8, 3.1), (2.7, 2.6, 4.1), UV_ROOT_DARK,
                       rot=(-24, 0, 0), pivot=(cx, 3.0, 3.1), seed=133 + int(sgn)),
            cube_texel((cx - 1.15, 0.0, 6.0), (2.3, 1.8, 3.5), UV_ROOT_DARK,
                       rot=(-8, 0, 0), pivot=(cx, 0.9, 6.0), seed=134 + int(sgn)),
        ])

    return bones


def export_bbmodel(bones):
    tex_b64 = base64.b64encode(TEX_PATH.read_bytes()).decode("ascii")
    tex_uuid = str(uuid.uuid5(uuid.NAMESPACE_DNS, "swampwanderer.forgotten_swamp_wanderer.tex"))
    elements = []
    bone_map = {}
    root_groups = []
    el_idx = 0

    for b in bones:
        px, py, pz = b["pivot"]
        bb_origin = [-px, py, pz]
        grp = {
            "name": b["name"],
            "origin": bb_origin,
            "color": 0,
            "uuid": str(uuid.uuid5(uuid.NAMESPACE_DNS, f"swampwanderer.fsw.bone.{b['name']}")),
            "export": True,
            "isOpen": True,
            "children": [],
        }
        if "rotation" in b:
            rx, ry, rz = b["rotation"]
            grp["rotation"] = [-rx, -ry, rz]
        bone_map[b["name"]] = grp

        for c in b.get("cubes", []):
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            bb_from = [round(-(ox + sx), 3), round(oy, 3), round(oz, 3)]
            bb_to = [round(-ox, 3), round(oy + sy, 3), round(oz + sz, 3)]
            cp = c.get("pivot", b["pivot"])
            faces = {}
            for fn in ("north", "east", "south", "west", "up", "down"):
                fd = c["uv"][fn]
                u0, v0 = fd["uv"]
                du, dv = fd["uv_size"]
                faces[fn] = {"uv": [u0, v0, u0 + du, v0 + dv], "texture": 0}
            eu = str(uuid.uuid5(uuid.NAMESPACE_DNS, f"swampwanderer.fsw.el.{el_idx}"))
            obj = {
                "name": f"{b['name']}_{el_idx}",
                "box_uv": False,
                "rescale": False,
                "locked": False,
                "from": bb_from,
                "to": bb_to,
                "origin": [-cp[0], cp[1], cp[2]],
                "color": el_idx % 8,
                "faces": faces,
                "type": "cube",
                "uuid": eu,
            }
            if c.get("inflate"):
                obj["inflate"] = c["inflate"]
            if "rotation" in c:
                rx, ry, rz = c["rotation"]
                obj["rotation"] = [-rx, -ry, rz]
            elements.append(obj)
            grp["children"].append(eu)
            el_idx += 1

    for b in bones:
        grp = bone_map[b["name"]]
        p = b.get("parent")
        if p and p in bone_map:
            bone_map[p]["children"].append(grp)
        else:
            root_groups.append(grp)

    bb = {
        "meta": {"format_version": "5.0", "model_format": "geckolib_model", "box_uv": False},
        "name": "forgotten_swamp_wanderer",
        "model_identifier": "forgotten_swamp_wanderer",
        "resolution": {"width": TEX, "height": TEX},
        "elements": elements,
        "outliner": root_groups,
        "textures": [{
            "path": str(TEX_PATH),
            "name": "forgotten_swamp_wanderer.png",
            "folder": "",
            "namespace": "swampwanderer",
            "id": "0",
            "particle": True,
            "render_mode": "default",
            "visible": True,
            "mode": "bitmap",
            "saved": True,
            "uuid": tex_uuid,
            "source": f"data:image/png;base64,{tex_b64}",
        }],
    }
    BBMODEL_PATH.write_text(json.dumps(bb, indent=2), encoding="utf-8")


def self_check(bones):
    expected = {
        "root", "pelvis", "torso", "neck_head", "head",
        "dagger_rose", "dagger_amber",
        "left_arm", "left_forearm", "left_hand",
        "right_arm", "right_forearm", "right_hand",
        "left_leg", "left_shin", "left_foot",
        "right_leg", "right_shin", "right_foot",
    }
    legacy_forbidden = {"death_root_pile", "chest_roots", "bleeding_eyes_mask", "body_flowers"}
    names = {b["name"] for b in bones}
    assert names == expected, f"Bone set mismatch: extra={names - expected}, missing={expected - names}"
    assert not (names & legacy_forbidden), f"Legacy bones present: {names & legacy_forbidden}"
    assert not any(n.startswith("hand_") for n in names), "Legacy hand_dagger_* bones present"

    raw = GEO_PATH.read_bytes()
    assert not raw.startswith(b"\xef\xbb\xbf"), "UTF-8 BOM detected"
    geo = json.loads(raw.decode("utf-8"))
    g = geo["minecraft:geometry"][0]
    assert g["description"]["texture_width"] == TEX and g["description"]["texture_height"] == TEX

    cube_count = 0
    for b in g["bones"]:
        if b["name"] in ("dagger_rose", "dagger_amber"):
            assert not b.get("cubes"), f"{b['name']} must stay empty"
            assert "rotation" not in b, f"{b['name']} must stay at rot=(0,0,0)"
        for c in b.get("cubes", []):
            cube_count += 1
            min_dim = min(c["size"])
            assert min_dim >= 0.5, f"Paper-thin cube (<0.5) found in {b['name']}: size={c['size']}"
            for fn, fd in c["uv"].items():
                u, v = fd["uv"]
                du, dv = fd["uv_size"]
                assert 0 <= u <= TEX and 0 <= v <= TEX and 0 <= u + du <= TEX and 0 <= v + dv <= TEX, (
                    f"OOB UV {b['name']}.{fn}: {fd}"
                )
        # Coplanar face-overlap check on axis-aligned cubes within the same bone (prevents Z-fighting!)
        aligned = [c for c in b.get("cubes", []) if "rotation" not in c]
        for i in range(len(aligned)):
            c1 = aligned[i]
            x1a, y1a, z1a = c1["origin"]
            x1b, y1b, z1b = x1a + c1["size"][0], y1a + c1["size"][1], z1a + c1["size"][2]
            for j in range(i + 1, len(aligned)):
                c2 = aligned[j]
                x2a, y2a, z2a = c2["origin"]
                x2b, y2b, z2b = x2a + c2["size"][0], y2a + c2["size"][1], z2a + c2["size"][2]
                ox = min(x1b, x2b) - max(x1a, x2a)
                oy = min(y1b, y2b) - max(y1a, y2a)
                oz = min(z1b, z2b) - max(z1a, z2a)
                eps = 1e-3
                if (abs(x1a - x2a) < eps or abs(x1b - x2b) < eps) and oy > eps and oz > eps:
                    raise AssertionError(f"Coplanar X Z-fighting in {b['name']}: cubes {i} & {j}")
                if (abs(y1a - y2a) < eps or abs(y1b - y2b) < eps) and ox > eps and oz > eps:
                    raise AssertionError(f"Coplanar Y Z-fighting in {b['name']}: cubes {i} & {j}")
                if (abs(z1a - z2a) < eps or abs(z1b - z2b) < eps) and ox > eps and oy > eps:
                    raise AssertionError(f"Coplanar Z Z-fighting in {b['name']}: cubes {i} & {j}")
    with Image.open(TEX_PATH) as im:
        assert im.size == (TEX, TEX), f"Expected {TEX}x{TEX} texture, got {im.size}"
    with Image.open(GLOW_PATH) as im:
        assert im.size == (TEX, TEX), f"Expected {TEX}x{TEX} glowmask, got {im.size}"
    bb_raw = BBMODEL_PATH.read_bytes()
    assert not bb_raw.startswith(b"\xef\xbb\xbf"), "UTF-8 BOM detected in .bbmodel"
    bb = json.loads(bb_raw.decode("utf-8"))
    assert bb["meta"]["format_version"] == "5.0", f"Unexpected bbmodel format_version: {bb['meta']}"
    assert bb["resolution"] == {"width": TEX, "height": TEX}, f"Unexpected bbmodel resolution: {bb['resolution']}"
    assert len(bb["elements"]) == cube_count, f"bbmodel element count mismatch: {len(bb['elements'])} != {cube_count}"
    print(f"OK STAGE 3: {len(bones)} clean bones (0 legacy), {cube_count} solid cubes, 0 coplanar Z-fights, 64x64 UVs/Glowmask/BBModel 5.0 valid")


def main():
    TEX_PATH.parent.mkdir(parents=True, exist_ok=True)
    GEO_PATH.parent.mkdir(parents=True, exist_ok=True)
    BBMODEL_PATH.parent.mkdir(parents=True, exist_ok=True)

    tex, glow = generate_textures()
    if len(sys.argv) == 3 and sys.argv[1] == "--tex":
        src_tex = Path(sys.argv[2])
        with Image.open(src_tex) as im:
            ext_tex = im.convert("RGBA")
        assert ext_tex.size == (TEX, TEX), f"Expected {TEX}x{TEX} external texture, got {ext_tex.size}"
        ext_tex.save(TEX_PATH, "PNG")
    else:
        tex.save(TEX_PATH, "PNG")
    glow.save(GLOW_PATH, "PNG")

    bones = build_stage1_bones()
    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.forgotten_swamp_wanderer",
                "texture_width": TEX,
                "texture_height": TEX,
                "visible_bounds_width": 5.0,
                "visible_bounds_height": 5.4,
                "visible_bounds_offset": [0, 2.3, 0],
            },
            "bones": bones,
        }],
    }
    GEO_PATH.write_text(json.dumps(geo, indent=2), encoding="utf-8")
    export_bbmodel(bones)
    self_check(bones)


if __name__ == "__main__":
    main()
