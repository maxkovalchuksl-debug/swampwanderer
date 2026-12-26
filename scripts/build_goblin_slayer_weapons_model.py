#!/usr/bin/env python3
"""Generate 3D Goblin Slayer Tank paired weapon assets & Goblin Slayer warrior skin:
  - src/main/resources/assets/swampwanderer/textures/item/goblin_slayer_partisan.png  (64x64 RGBA)
  - src/main/resources/assets/swampwanderer/models/item/goblin_slayer_partisan.json   (MC 3D item model)
  - bbmodels/goblin_slayer_partisan.bbmodel                                           (Blockbench 5.0 project)
  - src/main/resources/assets/swampwanderer/textures/item/goblin_slayer_shield.png    (64x64 RGBA)
  - src/main/resources/assets/swampwanderer/models/item/goblin_slayer_shield.json     (MC 3D item model)
  - bbmodels/goblin_slayer_shield.bbmodel                                             (Blockbench 5.0 project)
  - src/main/resources/assets/swampwanderer/textures/entity/goblin_slayer.png         (64x64 dark mail tank skin)
  - <scratch_dir>/goblin_slayer_weapons_preview.png                                   (multi-angle textured 3D render)
"""

import base64
import json
import math
import random
import uuid
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ITEM_TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "swampwanderer" / "textures" / "item"
ENTITY_TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "swampwanderer" / "textures" / "entity"
MODEL_DIR = ROOT / "src" / "main" / "resources" / "assets" / "swampwanderer" / "models" / "item"
BBMODEL_DIR = ROOT / "bbmodels"
SCRATCH_DIR = Path(r"C:\Users\Max\.gemini\antigravity\brain\cb4c24de-d64f-4f3f-9beb-8558773ef328\scratch")
PREVIEW_PATH = SCRATCH_DIR / "goblin_slayer_weapons_preview.png"

ALLOWED_ANGLES = {-45, -22.5, 0, 22.5, 45}
TEX_SIZE = 64

# Display transforms matching bloodsand_bastion.json proportions for the partisan spear
PARTISAN_DISPLAY = {
    "thirdperson_righthand": {"rotation": [10, 0, 0],     "translation": [0.0, -1.5, 1.0],  "scale": [1.0, 1.0, 1.0]},
    "thirdperson_lefthand":  {"rotation": [10, 0, 0],     "translation": [0.0, -1.5, 1.0],  "scale": [1.0, 1.0, 1.0]},
    "firstperson_righthand": {"rotation": [16, 12, 0],    "translation": [1.2, 1.4, -0.8],  "scale": [0.85, 0.85, 0.85]},
    "firstperson_lefthand":  {"rotation": [16, -12, 0],   "translation": [1.2, 1.4, -0.8],  "scale": [0.85, 0.85, 0.85]},
    "gui":    {"rotation": [0, 0, -45],    "translation": [0.0, -0.4, 0.0],  "scale": [0.45, 0.45, 0.45]},
    "ground": {"rotation": [0, 0, 0],      "translation": [0.0, 3.0, 0.0],   "scale": [0.46, 0.46, 0.46]},
    "fixed":  {"rotation": [0, 0, -45],    "translation": [0.0, 0.0, 0.0],   "scale": [0.54, 0.54, 0.54]},
}

SHIELD_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 90, 0],    "translation": [0.0, 0.0, 0.0],   "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand":  {"rotation": [0, 90, 0],    "translation": [0.0, 0.0, 0.0],   "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, 180, 0],   "translation": [0.0, 0.5, 0.0],   "scale": [0.75, 0.75, 0.75]},
    "firstperson_lefthand":  {"rotation": [0, 180, 0],   "translation": [0.0, 0.5, 0.0],   "scale": [0.75, 0.75, 0.75]},
    "gui":    {"rotation": [15, 25, -5],   "translation": [0.0, -0.5, 0.0],  "scale": [0.78, 0.78, 0.78]},
    "ground": {"rotation": [0, 0, 0],      "translation": [0.0, 3.0, 0.0],   "scale": [0.55, 0.55, 0.55]},
    "fixed":  {"rotation": [0, 0, 0],      "translation": [0.0, 0.0, 0.0],   "scale": [0.82, 0.82, 0.82]},
}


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


def jitter(rgb, delta, rng, a=255):
    return (
        clamp(rgb[0] + rng.randint(-delta, delta), 0, 255),
        clamp(rgb[1] + rng.randint(-delta, delta), 0, 255),
        clamp(rgb[2] + rng.randint(-delta, delta), 0, 255),
        a,
    )


def fill_rect(px, x0, y0, x1, y1, fn):
    for y in range(y0, y1):
        for x in range(x0, x1):
            px[x, y] = fn(x - x0, y - y0, x1 - x0, y1 - y0)


def generate_partisan_texture():
    """64x64 atlas matching Goblin Slayer gunmetal steel + dark wood + leather + crimson tassel."""
    rng = random.Random(4201)
    img = Image.new("RGBA", (TEX_SIZE, TEX_SIZE), (0, 0, 0, 0))
    px = img.load()

    # [0,0..24,24] Weathered dark iron blade with bright honed edge
    def steel_blade(u, v, w, h):
        edge = min(u, w - 1 - u) / max(1.0, w / 2.0)
        base = lerp_rgb((178, 186, 196), (62, 68, 76), edge ** 0.75)
        if v < 3 or (u == 0 or u == w - 1):
            base = lerp_rgb(base, (226, 232, 238), 0.55)
        # subtle forging pits / scratches
        if rng.random() < 0.08:
            base = lerp_rgb(base, (34, 38, 44), 0.55)
        if v % 6 == 2 and u in (4, 5, w - 5, w - 6):
            base = lerp_rgb(base, (215, 222, 228), 0.35)
        return jitter(base, 6, rng)

    fill_rect(px, 0, 0, 24, 24, steel_blade)

    # [24,0..48,24] Gunmetal iron collars, socket & butt-cap
    def gunmetal(u, v, w, h):
        t = (v / max(1, h - 1)) * 0.45 + 0.15 * math.sin(u * 0.7)
        base = lerp_rgb((92, 98, 108), (44, 48, 56), clamp(t, 0, 1))
        if v in (0, 1, h - 2):
            base = lerp_rgb(base, (152, 160, 172), 0.6)
        if (u % 6 == 3) and v in (5, h - 6):
            return (188, 194, 204, 255)  # steel rivet
        return jitter(base, 6, rng)

    fill_rect(px, 24, 0, 48, 24, gunmetal)

    # [48,0..64,24] Crimson cloth wrap & tassel (matches Goblin Slayer armor plume/accent)
    def crimson(u, v, w, h):
        fold = 0.5 + 0.5 * math.sin(v * 0.9 + u * 0.4)
        base = lerp_rgb((108, 20, 26), (168, 36, 40), fold * 0.85)
        if v % 4 == 0:
            base = lerp_rgb(base, (72, 12, 16), 0.45)
        return jitter(base, 7, rng)

    fill_rect(px, 48, 0, 64, 24, crimson)

    # [0,24..32,48] Dark iron-bound ash wood shaft
    def shaft(u, v, w, h):
        grain = math.sin(v * 0.35 + math.sin(u * 0.9) * 1.4)
        base = lerp_rgb((56, 44, 34), (92, 74, 58), 0.5 + 0.4 * grain)
        if u in (0, w - 1):
            base = lerp_rgb(base, (36, 28, 22), 0.55)
        if v % 12 in (0, 1):
            base = lerp_rgb((78, 84, 92), (118, 124, 134), 0.5)  # iron reinforcing ring
        return jitter(base, 5, rng)

    fill_rect(px, 0, 24, 32, 48, shaft)

    # [32,24..64,48] Wrapped dark leather grip
    def leather(u, v, w, h):
        band = ((u + v) // 3) % 2
        base = (82, 50, 32) if band == 0 else (60, 36, 24)
        if (u + v) % 3 == 0:
            base = lerp_rgb(base, (32, 18, 12), 0.6)
        return jitter(base, 5, rng)

    fill_rect(px, 32, 24, 64, 48, leather)

    # [0,48..32,64] Bright fuller / steel highlight trim
    def fuller(u, v, w, h):
        t = abs((u - w / 2.0) / max(1.0, w / 2.0))
        base = lerp_rgb((54, 60, 68), (192, 200, 210), t ** 1.1)
        return jitter(base, 5, rng)

    fill_rect(px, 0, 48, 32, 64, fuller)

    return img


def generate_shield_texture():
    """64x64 atlas for Goblin Slayer dark steel heater/buckler shield with crimson heraldic stripe."""
    rng = random.Random(4202)
    img = Image.new("RGBA", (TEX_SIZE, TEX_SIZE), (0, 0, 0, 0))
    px = img.load()

    # [0,0..32,32] Main shield front face: weathered dark steel with crimson vertical band & subtle scars
    def shield_face(u, v, w, h):
        nx = abs(u - (w - 1) / 2.0) / (w / 2.0)
        ny = abs(v - (h - 1) / 2.0) / (h / 2.0)
        if nx < 0.19:
            # Crimson vertical heraldic band
            base = lerp_rgb((118, 22, 28), (164, 34, 38), 1.0 - ny * 0.4)
            if nx > 0.15:
                base = lerp_rgb(base, (164, 170, 178), 0.65)  # crisp silver trim line
        else:
            grad = 0.25 + 0.55 * (1.0 - 0.5 * (nx + ny))
            base = lerp_rgb((46, 52, 60), (104, 112, 122), clamp(grad, 0, 1))
        # Diagonal battle scratches
        if abs((u - v * 0.7) - 6.0) < 0.6 and 8 <= v <= 18:
            base = lerp_rgb(base, (186, 194, 204), 0.6)
        if abs((u + v * 0.5) - 24.0) < 0.55 and 14 <= v <= 23:
            base = lerp_rgb(base, (176, 184, 194), 0.5)
        # Border darkening
        if u in (0, w - 1) or v in (0, h - 1):
            base = lerp_rgb(base, (28, 32, 38), 0.6)
        return jitter(base, 5, rng)

    fill_rect(px, 0, 0, 32, 32, shield_face)

    # [32,0..56,24] Heavy beveled iron rim with rivets
    def rim(u, v, w, h):
        base = lerp_rgb((78, 84, 94), (138, 146, 158), 0.4 + 0.4 * math.sin(u * 0.5))
        if v % 6 == 3 and u % 6 == 3:
            return (206, 214, 224, 255)
        if u == 0 or v == 0 or u == w - 1 or v == h - 1:
            base = lerp_rgb(base, (44, 48, 56), 0.6)
        return jitter(base, 5, rng)

    fill_rect(px, 32, 0, 56, 24, rim)

    # [0,32..32,64] Shield back: dark riveted iron & oak bracing
    def back(u, v, w, h):
        plank = (u // 8) % 2
        base = (52, 42, 34) if plank == 0 else (44, 34, 28)
        if u % 8 == 0:
            base = lerp_rgb(base, (24, 18, 14), 0.7)
        if v in (7, 8, 22, 23):
            base = lerp_rgb((66, 72, 80), (96, 102, 112), 0.5)
        return jitter(base, 5, rng)

    fill_rect(px, 0, 32, 32, 64, back)

    # [32,32..56,56] Leather arm straps & grip
    def straps(u, v, w, h):
        base = lerp_rgb((62, 38, 24), (96, 60, 36), 0.5 + 0.3 * math.sin(v * 0.8))
        if u in (0, w - 1):
            base = lerp_rgb(base, (36, 22, 14), 0.6)
        return jitter(base, 4, rng)

    fill_rect(px, 32, 32, 56, 56, straps)

    # [56,0..64,32] Steel central boss (umbo) specular cap
    def boss(u, v, w, h):
        d = math.hypot((u - 3.5) / 4.0, (v - 15.5) / 16.0)
        base = lerp_rgb((210, 216, 226), (72, 78, 88), clamp(d, 0, 1))
        return jitter(base, 4, rng)

    fill_rect(px, 56, 0, 64, 32, boss)

    return img


def generate_goblin_slayer_skin():
    """64x64 scarred veteran tank skin in dark chainmail & padded gambeson underlayer."""
    rng = random.Random(4203)
    img = Image.new("RGBA", (TEX_SIZE, TEX_SIZE), (0, 0, 0, 0))
    px = img.load()

    def fill(x0, y0, x1, y1, fn):
        for y in range(y0, y1):
            for x in range(x0, x1):
                px[x, y] = fn(x, y)

    def skin_fn(x, y):
        return jitter((176, 140, 114), 6, rng)

    def hair_fn(x, y):
        return jitter((46, 40, 36), 6, rng)

    def mail_fn(x, y):
        ring = ((x + y) % 2 == 0)
        return jitter((64, 68, 76) if ring else (44, 48, 54), 5, rng)

    def gambeson_fn(x, y):
        stripe = (x % 3 == 0)
        return jitter((46, 40, 38) if stripe else (56, 48, 44), 4, rng)

    def leather_fn(x, y):
        return jitter((76, 48, 30), 5, rng)

    # Head base (0..32, 0..16)
    fill(8, 0, 16, 8, hair_fn)
    fill(16, 0, 24, 8, skin_fn)
    fill(0, 8, 8, 16, skin_fn)
    fill(8, 8, 16, 16, skin_fn)
    fill(16, 8, 24, 16, skin_fn)
    fill(24, 8, 32, 16, hair_fn)
    # Dark hair fringe + stern eyes + faint scar
    fill(8, 8, 16, 10, hair_fn)
    fill(0, 8, 8, 10, hair_fn)
    fill(16, 8, 24, 10, hair_fn)
    px[9, 11] = (32, 30, 30, 255)
    px[10, 11] = (206, 208, 212, 255)
    px[13, 11] = (206, 208, 212, 255)
    px[14, 11] = (32, 30, 30, 255)
    px[10, 12] = (146, 110, 86, 255)
    px[11, 13] = (132, 92, 74, 255)
    px[12, 13] = (132, 92, 74, 255)
    # small scar over right eye
    px[9, 10] = (158, 106, 94, 255)
    px[9, 12] = (158, 106, 94, 255)

    # Torso (16..40, 16..32) — dark chainmail & crimson tabard trim
    fill(16, 16, 40, 32, mail_fn)
    fill(22, 20, 26, 32, gambeson_fn)
    fill(16, 27, 40, 29, leather_fn)
    fill(23, 27, 25, 29, lambda x, y: (154, 160, 170, 255))  # iron buckle

    # Right Arm (40..56, 16..32) & Left Arm (32..48, 48..64)
    for ax, ay in ((40, 16), (32, 48)):
        fill(ax, ay, ax + 16, ay + 16, mail_fn)
        fill(ax, ay + 10, ax + 16, ay + 14, leather_fn)
        fill(ax, ay + 14, ax + 16, ay + 16, skin_fn)

    # Right Leg (0..16, 16..32) & Left Leg (16..32, 48..64)
    for lx, ly in ((0, 16), (16, 48)):
        fill(lx, ly, lx + 16, ly + 16, gambeson_fn)
        fill(lx, ly + 10, lx + 16, ly + 16, leather_fn)

    return img


class ModelBuilder:
    def __init__(self, tex_key, display_dict):
        self.tex_key = tex_key
        self.display_dict = display_dict
        self.elements = []

    def add(self, name, frm, to, uv_rect, rot=None):
        u0, v0, u1, v1 = uv_rect
        uv_mc = [u0 * 16.0 / TEX_SIZE, v0 * 16.0 / TEX_SIZE, u1 * 16.0 / TEX_SIZE, v1 * 16.0 / TEX_SIZE]
        faces = {fn: {"uv": list(uv_mc), "texture": "#0"} for fn in ("north", "east", "south", "west", "up", "down")}
        el = {
            "name": name,
            "from": [round(float(c), 3) for c in frm],
            "to": [round(float(c), 3) for c in to],
            "faces": faces,
        }
        if rot is not None:
            axis, angle, origin = rot
            assert angle in ALLOWED_ANGLES, f"Illegal MC rotation angle {angle} on {name}"
            el["rotation"] = {
                "angle": angle,
                "axis": axis,
                "origin": [round(float(c), 3) for c in origin],
            }
        self.elements.append(el)


def build_partisan_model():
    mb = ModelBuilder("swampwanderer:item/goblin_slayer_partisan", PARTISAN_DISPLAY)
    UV_BLADE = (0, 0, 24, 24)
    UV_IRON = (24, 0, 48, 24)
    UV_CRIMSON = (48, 0, 64, 24)
    UV_SHAFT = (0, 24, 32, 48)
    UV_LEATHER = (32, 24, 64, 48)
    UV_FULLER = (0, 48, 32, 64)

    # Pointed iron butt-cap at base (y = -11..-6)
    mb.add("butt_tip",     [7.4, -11.0, 7.4], [8.6, -9.2, 8.6], UV_IRON)
    mb.add("butt_cone",    [7.2, -9.4, 7.2],  [8.8, -6.8, 8.8], UV_IRON)
    mb.add("butt_collar",  [7.0, -7.0, 7.0],  [9.0, -5.6, 9.0], UV_IRON)

    # Main heavy ash-wood shaft running straight through player fist (y = -6..17.5)
    mb.add("shaft_lower",  [7.25, -5.8, 7.25], [8.75, 2.5, 8.75], UV_SHAFT)
    mb.add("grip_wrap",    [7.05, 2.2, 7.05],  [8.95, 9.8, 8.95], UV_LEATHER)
    mb.add("grip_ring_lo", [6.9, 1.8, 6.9],    [9.1, 2.5, 9.1],   UV_IRON)
    mb.add("grip_ring_hi", [6.9, 9.5, 6.9],    [9.1, 10.2, 9.1],  UV_IRON)
    mb.add("shaft_upper",  [7.25, 10.0, 7.25], [8.75, 17.5, 8.75], UV_SHAFT)
    mb.add("shaft_band",   [7.05, 13.6, 7.05], [8.95, 14.5, 8.95], UV_IRON)

    # Crimson tassel collar below spearhead socket
    mb.add("tassel_knot",  [6.75, 16.4, 6.75], [9.25, 17.6, 9.25], UV_CRIMSON)
    mb.add("tassel_tail_f", [7.15, 14.0, 6.35], [8.85, 16.7, 7.05], UV_CRIMSON, ("x", 22.5, (8.0, 16.5, 6.8)))
    mb.add("tassel_tail_b", [7.15, 14.0, 8.95], [8.85, 16.7, 9.65], UV_CRIMSON, ("x", -22.5, (8.0, 16.5, 9.2)))

    # Heavy riveted socket / langets clamping onto the shaft
    mb.add("socket_base",  [6.8, 17.4, 6.8],  [9.2, 19.6, 9.2],  UV_IRON)
    mb.add("socket_neck",  [7.1, 19.4, 7.1],  [8.9, 21.4, 8.9],  UV_IRON)
    mb.add("cross_lug",    [5.2, 18.8, 7.3],  [10.8, 20.1, 8.7], UV_IRON)

    # Iconic Partisan side parrying lugs (swept cleanly outward & upward)
    mb.add("lug_l_base",   [4.4, 19.6, 7.5],  [7.0, 20.8, 8.5],  UV_BLADE, ("z", -22.5, (6.8, 20.0, 8.0)))
    mb.add("lug_r_base",   [9.0, 19.6, 7.5],  [11.6, 20.8, 8.5], UV_BLADE, ("z", 22.5, (9.2, 20.0, 8.0)))
    mb.add("lug_l_tip",    [3.8, 20.8, 7.6],  [4.8, 23.0, 8.4],  UV_BLADE, ("z", 22.5, (4.3, 21.0, 8.0)))
    mb.add("lug_r_tip",    [11.2, 20.8, 7.6], [12.2, 23.0, 8.4], UV_BLADE, ("z", -22.5, (11.7, 21.0, 8.0)))

    # Wide central Partisan spearhead (y = 20.5..31.8, sharp tapered diamond silhouette)
    mb.add("blade_core_lo", [6.6, 20.5, 7.5],  [9.4, 24.4, 8.5],  UV_BLADE)
    mb.add("blade_fuller",  [7.5, 20.6, 7.2],  [8.5, 26.8, 8.8],  UV_FULLER)
    mb.add("blade_core_mid", [6.9, 24.2, 7.55], [9.1, 27.6, 8.45], UV_BLADE)
    mb.add("blade_core_hi", [7.3, 27.4, 7.65], [8.7, 29.8, 8.35], UV_BLADE)
    mb.add("blade_tip",     [7.65, 29.6, 7.75], [8.35, 31.8, 8.25], UV_BLADE)

    # Side bevel flanks widening the base of the main blade
    mb.add("blade_wing_l",  [5.8, 20.8, 7.65], [6.8, 23.6, 8.35], UV_BLADE)
    mb.add("blade_wing_r",  [9.2, 20.8, 7.65], [10.2, 23.6, 8.35], UV_BLADE)

    return mb


def build_shield_model():
    """Heater/buckler shield facing -Z (front) and +Z (back grip), centered at [8, 8, 8]."""
    mb = ModelBuilder("swampwanderer:item/goblin_slayer_shield", SHIELD_DISPLAY)
    UV_FACE = (0, 0, 32, 32)
    UV_RIM = (32, 0, 56, 24)
    UV_BACK = (0, 32, 32, 64)
    UV_STRAPS = (32, 32, 56, 56)
    UV_BOSS = (56, 0, 64, 32)

    # Main heater plate tapering toward bottom (z = 7.1..8.7)
    mb.add("plate_top",     [3.0, 6.2, 7.1],  [13.0, 14.2, 8.5], UV_FACE)
    mb.add("plate_mid",     [3.8, 3.4, 7.15], [12.2, 6.4, 8.45], UV_FACE)
    mb.add("plate_bot",     [5.2, 1.4, 7.2],  [10.8, 3.6, 8.4],  UV_FACE)
    mb.add("plate_tip",     [6.6, 0.2, 7.25], [9.4, 1.6, 8.35],  UV_FACE)

    # Oak/iron backing reinforcing layer
    mb.add("back_core",     [3.6, 4.0, 8.45], [12.4, 13.6, 9.0], UV_BACK)

    # Heavy riveted steel perimeter rim (stepped heater silhouette matching MC block aesthetic)
    mb.add("rim_top",       [2.2, 13.8, 6.8], [13.8, 15.0, 8.9], UV_RIM)
    mb.add("rim_left",      [2.2, 6.0, 6.8],  [3.4, 14.0, 8.8],  UV_RIM)
    mb.add("rim_right",     [12.6, 6.0, 6.8], [13.8, 14.0, 8.8], UV_RIM)
    mb.add("rim_l_step1",   [3.0, 3.4, 6.85], [4.2, 6.4, 8.75],  UV_RIM)
    mb.add("rim_r_step1",   [11.8, 3.4, 6.85], [13.0, 6.4, 8.75], UV_RIM)
    mb.add("rim_l_step2",   [4.2, 1.4, 6.9],  [5.5, 3.6, 8.7],   UV_RIM)
    mb.add("rim_r_step2",   [10.5, 1.4, 6.9], [11.8, 3.6, 8.7],  UV_RIM)
    mb.add("rim_l_step3",   [5.5, 0.2, 6.95], [6.8, 1.6, 8.65],  UV_RIM)
    mb.add("rim_r_step3",   [9.2, 0.2, 6.95], [10.5, 1.6, 8.65], UV_RIM)
    mb.add("rim_bot_cap",   [6.4, -0.4, 6.95], [9.6, 0.8, 8.65], UV_RIM)

    # Raised central iron boss (umbo) on the -Z front face
    mb.add("boss_base",     [6.0, 7.2, 6.35], [10.0, 11.2, 7.2], UV_RIM)
    mb.add("boss_dome",     [6.7, 7.9, 5.7],  [9.3, 10.5, 6.45], UV_BOSS)

    # Rear leather forearm straps + iron grip handle (on +Z side)
    mb.add("strap_top",     [4.6, 10.6, 8.9], [11.4, 11.8, 9.8], UV_STRAPS)
    mb.add("strap_bot",     [4.6, 5.8, 8.9],  [11.4, 7.0, 9.8],  UV_STRAPS)
    mb.add("handle_bar",    [7.3, 6.6, 9.7],  [8.7, 11.0, 10.8], UV_IRON_REF(UV_RIM))

    return mb


def UV_IRON_REF(uv):
    return uv


def export_item_json(mb, out_path):
    data = {
        "credit": "SwampWanderer Goblin Slayer Tank Miniboss Weapons",
        "textures": {"0": mb.tex_key, "particle": mb.tex_key},
        "elements": mb.elements,
        "display": mb.display_dict,
    }
    out_path.write_text(json.dumps(data, indent=2), encoding="utf-8")


def export_bbmodel(mb, name, tex_path, out_path):
    tex_b64 = base64.b64encode(tex_path.read_bytes()).decode("ascii")
    tex_uuid = str(uuid.uuid5(uuid.NAMESPACE_DNS, f"swampwanderer.{name}.tex"))
    elements = []
    outliner = []
    for idx, el in enumerate(mb.elements):
        eu = str(uuid.uuid5(uuid.NAMESPACE_DNS, f"swampwanderer.{name}.el.{idx}"))
        faces = {}
        for fn, fd in el["faces"].items():
            faces[fn] = {"uv": list(fd["uv"]), "texture": 0}
        obj = {
            "name": el["name"],
            "box_uv": False,
            "rescale": False,
            "locked": False,
            "from": list(el["from"]),
            "to": list(el["to"]),
            "color": idx % 8,
            "faces": faces,
            "type": "cube",
            "uuid": eu,
        }
        if "rotation" in el:
            rot = el["rotation"]
            vec = [0.0, 0.0, 0.0]
            vec[{"x": 0, "y": 1, "z": 2}[rot["axis"]]] = rot["angle"]
            obj["origin"] = list(rot["origin"])
            obj["rotation"] = vec
        else:
            obj["origin"] = [8.0, 8.0, 8.0]
        elements.append(obj)
        outliner.append(eu)

    bb = {
        "meta": {"format_version": "5.0", "model_format": "java_block", "box_uv": False},
        "name": name,
        "model_identifier": name,
        "resolution": {"width": TEX_SIZE, "height": TEX_SIZE},
        "elements": elements,
        "outliner": outliner,
        "textures": [{
            "path": str(tex_path),
            "name": tex_path.name,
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
    out_path.write_text(json.dumps(bb, indent=2), encoding="utf-8")


def _boxes_touch(a, b, eps=0.35):
    for i in range(3):
        if a["to"][i] + eps < b["from"][i] or b["to"][i] + eps < a["from"][i]:
            return False
    return True


def self_check(name, tex_path, model_path, bb_path):
    with Image.open(tex_path) as im:
        assert im.size == (TEX_SIZE, TEX_SIZE) and im.mode == "RGBA", f"{name} tex bad: {im.size} {im.mode}"
    raw = model_path.read_bytes()
    assert not raw.startswith(b"\xef\xbb\xbf"), f"BOM in {model_path}"
    mj = json.loads(raw.decode("utf-8"))
    els = mj["elements"]
    assert len(els) >= 15, f"{name} too few elements: {len(els)}"
    for el in els:
        for c in el["from"] + el["to"]:
            assert -16.0 <= c <= 32.0, f"{name}.{el['name']} OOB coord: {c}"
        for i in range(3):
            assert el["from"][i] <= el["to"][i], f"{name}.{el['name']} inverted bounds"
        for fn, fd in el["faces"].items():
            for uvc in fd["uv"]:
                assert 0.0 <= uvc <= 16.0, f"{name}.{el['name']}.{fn} OOB UV: {uvc}"
    visited = {0}
    stack = [0]
    while stack:
        cur = stack.pop()
        for j, other in enumerate(els):
            if j not in visited and _boxes_touch(els[cur], other):
                visited.add(j)
                stack.append(j)
    assert len(visited) == len(els), f"{name}: floating elements {len(els) - len(visited)}"
    bb_raw = bb_path.read_bytes()
    assert not bb_raw.startswith(b"\xef\xbb\xbf"), f"BOM in {bb_path}"
    bb = json.loads(bb_raw.decode("utf-8"))
    assert bb["meta"]["format_version"] == "5.0"
    assert len(bb["elements"]) == len(els)
    print(f"OK {name}: {len(els)} connected elements, 0 floating, 64x64 UV/JSON/BBModel 5.0 valid")


def _rot_pt(p, origin, axis, angle_deg):
    x, y, z = p[0] - origin[0], p[1] - origin[1], p[2] - origin[2]
    r = math.radians(angle_deg)
    c, s = math.cos(r), math.sin(r)
    if axis == "x":
        y, z = y * c - z * s, y * s + z * c
    elif axis == "y":
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + origin[0], y + origin[1], z + origin[2])


def render_view(canvas, zbuf, mb, tex, cx, cy_px, ox, oy, oz, scale, yaw_deg, pitch_deg, clip):
    w, h = canvas.size
    out = canvas.load()
    tpx = tex.load()
    tw, th = tex.size
    cy, sy = math.cos(math.radians(yaw_deg)), math.sin(math.radians(yaw_deg))
    cp, sp = math.cos(math.radians(pitch_deg)), math.sin(math.radians(pitch_deg))
    lx, ly, lz = 0.45, 0.55, 0.70
    ll = math.sqrt(lx * lx + ly * ly + lz * lz)
    lx, ly, lz = lx / ll, ly / ll, lz / ll
    x0c, y0c, x1c, y1c = clip

    def proj(p):
        px0, py0, pz0 = p[0] - ox, p[1] - oy, p[2] - oz
        rx = px0 * cy + pz0 * sy
        rz = -px0 * sy + pz0 * cy
        ry = py0 * cp - rz * sp
        rz2 = py0 * sp + rz * cp
        return (cx + rx * scale, cy_px - ry * scale, rz2)

    def rtri(a, b, c, ua, ub, uc, shade):
        minx = max(x0c, int(math.floor(min(a[0], b[0], c[0]))))
        maxx = min(x1c, int(math.ceil(max(a[0], b[0], c[0]))))
        miny = max(y0c, int(math.floor(min(a[1], b[1], c[1]))))
        maxy = min(y1c, int(math.ceil(max(a[1], b[1], c[1]))))
        den = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
        if abs(den) < 1e-6:
            return
        for y in range(miny, maxy + 1):
            for x in range(minx, maxx + 1):
                w1 = ((b[1] - c[1]) * (x - c[0]) + (c[0] - b[0]) * (y - c[1])) / den
                w2 = ((c[1] - a[1]) * (x - c[0]) + (a[0] - c[0]) * (y - c[1])) / den
                w3 = 1.0 - w1 - w2
                if w1 < -1e-4 or w2 < -1e-4 or w3 < -1e-4:
                    continue
                z = w1 * a[2] + w2 * b[2] + w3 * c[2]
                idx = y * w + x
                if z <= zbuf[idx]:
                    continue
                u = (w1 * ua[0] + w2 * ub[0] + w3 * uc[0]) / 16.0
                v = (w1 * ua[1] + w2 * ub[1] + w3 * uc[1]) / 16.0
                col = tpx[clamp(int(u * tw), 0, tw - 1), clamp(int(v * th), 0, th - 1)]
                if col[3] < 128:
                    continue
                zbuf[idx] = z
                out[x, y] = (
                    clamp(int(col[0] * shade), 0, 255),
                    clamp(int(col[1] * shade), 0, 255),
                    clamp(int(col[2] * shade), 0, 255),
                )

    fdefs = [
        ("north", (0, 1, 5, 4), (0, 0, -1)),
        ("south", (3, 2, 6, 7), (0, 0, 1)),
        ("west",  (3, 0, 4, 7), (-1, 0, 0)),
        ("east",  (1, 2, 6, 5), (1, 0, 0)),
        ("up",    (4, 5, 6, 7), (0, 1, 0)),
        ("down",  (3, 2, 1, 0), (0, -1, 0)),
    ]
    for el in mb.elements:
        x0, y0, z0 = el["from"]
        x1, y1, z1 = el["to"]
        corners = [
            (x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1),
            (x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1),
        ]
        rot = el.get("rotation")
        if rot:
            corners = [_rot_pt(p, rot["origin"], rot["axis"], rot["angle"]) for p in corners]
        for fn, idxs, nrm in fdefs:
            fd = el["faces"].get(fn)
            if not fd:
                continue
            nn = _rot_pt(nrm, (0, 0, 0), rot["axis"], rot["angle"]) if rot else nrm
            rx = nn[0] * cy + nn[2] * sy
            rz = -nn[0] * sy + nn[2] * cy
            ry = nn[1] * cp - rz * sp
            rz2 = nn[1] * sp + rz * cp
            if rz2 < -0.06:
                continue
            dot = max(0.0, rx * lx + ry * ly + rz2 * lz)
            shade = 0.56 + 0.52 * dot
            ppts = [proj(corners[i]) for i in idxs]
            u0, v0, u1, v1 = fd["uv"]
            uvs = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
            rtri(ppts[0], ppts[1], ppts[2], uvs[0], uvs[1], uvs[2], shade)
            rtri(ppts[0], ppts[2], ppts[3], uvs[0], uvs[2], uvs[3], shade)


def render_preview(partisan_mb, partisan_tex, shield_mb, shield_tex, skin):
    w, h = 1180, 620
    canvas = Image.new("RGB", (w, h), (22, 24, 28))
    draw = ImageDraw.Draw(canvas)
    draw.rectangle([14, 42, 460, h - 14], outline=(98, 108, 122), width=2)
    draw.rectangle([476, 42, 860, h - 14], outline=(98, 108, 122), width=2)
    draw.rectangle([876, 42, w - 14, h - 14], outline=(98, 108, 122), width=2)
    draw.text((18, 14), "GOBLIN SLAYER (TANK) — STEEL PARTISAN SPEAR + IRON HEATER SHIELD + SKIN (64x64)", fill=(224, 232, 240))
    draw.text((28, 50), "Partisan: Front  /  3/4 Hero", fill=(182, 194, 208))
    draw.text((490, 50), "Shield: Front  /  Back Straps", fill=(182, 194, 208))
    draw.text((890, 50), "64x64 Atlases & Skin", fill=(182, 194, 208))

    z = [-1e9] * (w * h)
    render_view(canvas, z, partisan_mb, partisan_tex, 130, 325, 8.0, 10.5, 8.0, 11.5, 0, 0, (16, 44, 240, h - 16))
    render_view(canvas, z, partisan_mb, partisan_tex, 345, 325, 8.0, 10.5, 8.0, 11.5, -38, 10, (240, 44, 458, h - 16))
    render_view(canvas, z, shield_mb, shield_tex, 578, 325, 8.0, 7.5, 8.0, 17.5, 162, 8, (478, 44, 678, h - 16))
    render_view(canvas, z, shield_mb, shield_tex, 768, 325, 8.0, 7.5, 8.0, 17.5, -24, 8, (678, 44, 858, h - 16))

    sw_p = partisan_tex.resize((120, 120), Image.NEAREST)
    sw_s = shield_tex.resize((120, 120), Image.NEAREST)
    sw_k = skin.resize((120, 120), Image.NEAREST)
    canvas.paste(sw_p, (900, 96), sw_p)
    canvas.paste(sw_s, (1032, 96), sw_s)
    canvas.paste(sw_k, (966, 256), sw_k)
    draw.text((912, 224), "partisan.png", fill=(200, 210, 222))
    draw.text((1048, 224), "shield.png", fill=(200, 210, 222))
    draw.text((974, 384), "goblin_slayer.png", fill=(200, 210, 222))
    draw.text((898, 430), "All bounds [-16,32] | 0 floating", fill=(154, 218, 162))
    draw.text((898, 454), "Paired 1-slot Tank weapon (SPEAR 1H)", fill=(182, 198, 218))

    SCRATCH_DIR.mkdir(parents=True, exist_ok=True)
    canvas.save(PREVIEW_PATH, "PNG")
    print(f"PREVIEW: {PREVIEW_PATH}")


def main():
    ITEM_TEX_DIR.mkdir(parents=True, exist_ok=True)
    ENTITY_TEX_DIR.mkdir(parents=True, exist_ok=True)
    MODEL_DIR.mkdir(parents=True, exist_ok=True)
    BBMODEL_DIR.mkdir(parents=True, exist_ok=True)

    p_tex = generate_partisan_texture()
    s_tex = generate_shield_texture()
    skin = generate_goblin_slayer_skin()

    p_tex_path = ITEM_TEX_DIR / "goblin_slayer_partisan.png"
    s_tex_path = ITEM_TEX_DIR / "goblin_slayer_shield.png"
    skin_path = ENTITY_TEX_DIR / "goblin_slayer.png"
    p_model_path = MODEL_DIR / "goblin_slayer_partisan.json"
    s_model_path = MODEL_DIR / "goblin_slayer_shield.json"
    p_bb_path = BBMODEL_DIR / "goblin_slayer_partisan.bbmodel"
    s_bb_path = BBMODEL_DIR / "goblin_slayer_shield.bbmodel"

    p_tex.save(p_tex_path, "PNG")
    s_tex.save(s_tex_path, "PNG")
    skin.save(skin_path, "PNG")

    p_mb = build_partisan_model()
    s_mb = build_shield_model()
    export_item_json(p_mb, p_model_path)
    export_item_json(s_mb, s_model_path)
    export_bbmodel(p_mb, "goblin_slayer_partisan", p_tex_path, p_bb_path)
    export_bbmodel(s_mb, "goblin_slayer_shield", s_tex_path, s_bb_path)

    with Image.open(skin_path) as im:
        assert im.size == (TEX_SIZE, TEX_SIZE) and im.mode == "RGBA"
    self_check("goblin_slayer_partisan", p_tex_path, p_model_path, p_bb_path)
    self_check("goblin_slayer_shield", s_tex_path, s_model_path, s_bb_path)
    render_preview(p_mb, p_tex, s_mb, s_tex, skin)


if __name__ == "__main__":
    main()
