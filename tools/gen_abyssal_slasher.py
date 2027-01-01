#!/usr/bin/env python3
"""Generates the Abyssal Slasher models and texture. Run from the repo root: python3 tools/gen_abyssal_slasher.py

Parts are separate models so the client renderer can animate them:
  blade - static obsidian/netherite body        core  - hovering rift crystal (spins, bobs, pulses)
  glow  - edge, rift thread and gems (pulses)   shard - one orbiting splinter, drawn three times
The grip uses the same coordinates as the Void-Trench Sabre, so the hand placement carries over.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ASSETS = Path("src/main/resources/assets/qitbcommand")
TEXTURE = "qitbcommand:item/abyssal_slasher_blade"
CORE_Y = 11.0  # keep in step with AbyssalSlasherRenderer

# UV regions in model units (0..16); the texture is 32x32, so 1 unit = 2 px
REGIONS = {
    "obsidian": (0, 0, 4, 4),
    "netherite": (4, 0, 8, 4),
    "leather": (8, 0, 12, 4),
    "glow": (12, 0, 16, 4),
    "steel": (0, 4, 4, 12),
    "flat": (4, 4, 8, 12),
    "crystal": (8, 4, 16, 12),
}


def texture():
    rng = random.Random(7)
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))

    def fill(region, fn):
        u0, v0, u1, v1 = (c * 2 for c in REGIONS[region])
        for y in range(v0, v1):
            for x in range(u0, u1):
                r, g, b = fn(x - u0, y - v0, u1 - u0, v1 - v0)
                img.putpixel((x, y), (max(0, min(255, r)), max(0, min(255, g)), max(0, min(255, b)), 255))

    def speckle(base, light, chance):
        def fn(x, y, w, h):
            n = rng.randint(-5, 5)
            c = light if rng.random() < chance else base
            return tuple(v + n for v in c)
        return fn

    fill("obsidian", speckle((24, 16, 38), (64, 40, 96), 0.16))
    fill("netherite", lambda x, y, w, h: tuple(
        v + rng.randint(-5, 5) for v in ((96, 84, 94) if (x + y) % 7 == 0 else (54, 47, 56))))
    fill("leather", lambda x, y, w, h: (62, 36, 80) if (x + y) % 4 < 2 else (32, 22, 44))

    def steel(x, y, w, h):
        t = x / (w - 1)
        n = rng.randint(-6, 6)
        ridge = 18 if (x + 2 * y) % 11 == 0 else 0
        return int(46 + 62 * t) + n + ridge, int(40 + 56 * t) + n + ridge, int(82 + 92 * t) + n + ridge

    fill("steel", steel)
    fill("flat", speckle((30, 22, 52), (52, 40, 86), 0.12))
    # The emissive parts stay greyscale: the renderer tints them cyan to magenta
    fill("glow", lambda x, y, w, h: (255, 255, 255) if (x + y) % 3 == 0 else (218, 218, 218))

    def crystal(x, y, w, h):
        v = 250 if (x + y) % 8 < 2 else 215 if (x - y) % 8 < 4 else 160
        v += rng.randint(-8, 5)
        return v, v, v

    fill("crystal", crystal)
    return img


def element(name, lo, hi, region, rot=None, seed=0):
    u0, v0, u1, v1 = REGIONS[region]
    dx, dy, dz = (hi[i] - lo[i] for i in range(3))
    sizes = {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy),
             "up": (dx, dz), "down": (dx, dz)}
    rng = random.Random(f"{name}:{seed}")
    faces = {}
    for face, (w, h) in sizes.items():
        w = min(max(w, 0.5), u1 - u0)
        h = min(max(h, 0.5), v1 - v0)
        u = u0 + rng.random() * (u1 - u0 - w)
        v = v0 + rng.random() * (v1 - v0 - h)
        faces[face] = {"uv": [round(u, 2), round(v, 2), round(u + w, 2), round(v + h, 2)], "texture": "#layer0"}
    out = {"name": name, "from": [round(c, 3) for c in lo], "to": [round(c, 3) for c in hi]}
    if rot:
        axis, angle, origin = rot
        out["rotation"] = {"angle": angle, "axis": axis, "origin": [round(c, 3) for c in origin]}
    out["faces"] = faces
    return out


BASE_Y = 13.6


def curve(y):
    """Sideways sweep of the blade: straight at the root, hooking toward -x at the tip."""
    t = max(0.0, (y - BASE_Y) / 13.0)
    return -4.2 * t * t


def build():
    blade, glow, core, shard = [], [], [], []
    add = lambda part, *a, **k: part.append(element(*a, **k))

    # Hilt: same grip box as the Sabre
    add(blade, "pommel_spike", (7.45, -1.25, 7.45), (8.55, -0.15, 8.55), "netherite", ("z", 45, (8, -0.7, 8)))
    add(blade, "pommel_cap", (7.05, -0.4, 7.2), (8.95, 0.3, 8.8), "netherite")
    add(blade, "pommel", (6.6, 0.3, 6.8), (9.4, 1.9, 9.2), "obsidian")
    add(glow, "pommel_gem", (7.55, 0.7, 6.65), (8.45, 1.6, 9.35), "crystal", ("z", 45, (8, 1.15, 8)))
    add(blade, "grip", (7.3, 1.9, 7.3), (8.7, 6.8, 8.7), "leather")
    for i, y in enumerate((2.4, 3.8, 5.2)):
        add(blade, f"wrap_{i}", (7.15, y, 7.15), (8.85, y + 0.45, 8.85), "netherite")

    # Guard: crossbar, swept quillons and two claws cradling the core
    add(blade, "collar", (6.7, 6.8, 6.8), (9.3, 8.0, 9.2), "netherite")
    add(blade, "crossbar", (5.0, 7.8, 7.1), (11.0, 8.9, 8.9), "obsidian")
    add(blade, "crossbar_lip", (6.2, 8.9, 7.3), (9.8, 9.3, 8.7), "netherite")
    for side, sign in (("l", -1), ("r", 1)):
        def mx(a, b):
            return (8 + sign * a, 8 + sign * b) if sign > 0 else (8 + sign * b, 8 + sign * a)

        x0, x1 = mx(2.7, 4.8)
        add(blade, f"quillon_{side}", (x0, 7.6, 7.45), (x1, 8.6, 8.55), "obsidian",
            ("z", -22.5 * sign, (8 + sign * 2.7, 8.1, 8)))
        x0, x1 = mx(4.5, 5.2)
        add(blade, f"quillon_tip_{side}", (x0, 6.4, 7.65), (x1, 7.1, 8.35), "netherite",
            ("z", 45, ((x0 + x1) / 2, 6.75, 8)))
        x0, x1 = mx(2.45, 3.75)
        add(blade, f"claw_{side}", (x0, 8.6, 7.2), (x1, 12.3, 8.8), "obsidian")
        x0, x1 = mx(2.65, 3.55)
        add(blade, f"claw_tip_{side}", (x0, 12.0, 7.45), (x1, 14.3, 8.55), "netherite",
            ("z", 22.5 * sign, (8 + sign * 3.1, 12.0, 8)))
        x0, x1 = mx(3.4, 4.4)
        add(blade, f"claw_spur_{side}", (x0, 9.9, 7.6), (x1, 10.9, 8.4), "netherite",
            ("z", 45, ((x0 + x1) / 2, 10.4, 8)))
        x0, x1 = mx(2.7, 3.4)
        add(glow, f"claw_gem_{side}", (x0, 10.0, 7.05), (x1, 10.9, 8.95), "crystal")

    # Split root above the core
    add(blade, "bridge", (5.6, 12.9, 7.2), (10.5, 13.9, 8.8), "obsidian")

    # Main prong: broad, curved, with a lit cutting edge on +x
    step = 0.8
    for i in range(16):
        y = BASE_Y + i * step
        t = i / 15.0
        cx = 9.35 + curve(y + step / 2)
        w = 2.1 - 1.0 * t
        left, right = cx - w / 2, cx + w / 2
        add(blade, f"rib_{i}", (left, y, 7.15), (left + 0.4, y + step, 8.85), "flat")
        add(blade, f"body_{i}", (left + 0.4, y, 7.35), (right - 0.35, y + step, 8.65), "steel")
        add(blade, f"bevel_{i}", (right - 0.35, y, 7.65), (right, y + step, 8.35), "steel", seed=1)
        add(glow, f"edge_{i}", (right, y, 7.8), (right + 0.28, y + step, 8.2), "glow")
    tip_y = BASE_Y + 16 * step  # 26.4
    tx = 9.35 + curve(tip_y)
    add(blade, "tip", (tx - 0.55, tip_y - 0.2, 7.45), (tx + 0.5, tip_y + 1.6, 8.55), "steel",
        ("z", 22.5, (tx, tip_y, 8)))
    add(blade, "point", (tx - 1.15, tip_y + 1.25, 7.65), (tx - 0.45, tip_y + 2.5, 8.35), "steel",
        ("z", 22.5, (tx - 0.8, tip_y + 1.25, 8)))
    add(glow, "tip_edge", (tx + 0.5, tip_y - 0.2, 7.8), (tx + 0.72, tip_y + 1.5, 8.2), "glow",
        ("z", 22.5, (tx, tip_y, 8)))

    # Spine prong: thinner and shorter, leaving the split open
    for i in range(11):
        y = BASE_Y + i * step
        t = i / 10.0
        cx = 6.3 + curve(y + step / 2)
        w = 1.35 - 0.65 * t
        add(blade, f"spine_{i}", (cx - w / 2, y, 7.3), (cx + w / 2, y + step, 8.7), "flat")
        add(glow, f"spine_lit_{i}", (cx + w / 2, y, 7.85), (cx + w / 2 + 0.14, y + step, 8.15), "glow")
    sy = BASE_Y + 11 * step
    sx = 6.3 + curve(sy)
    add(blade, "spine_tip", (sx - 0.35, sy - 0.2, 7.55), (sx + 0.3, sy + 1.5, 8.45), "steel",
        ("z", 22.5, (sx, sy, 8)))
    for i, y in enumerate((15.4, 17.8, 20.2)):
        bx = 6.3 + curve(y) - (1.35 - 0.65 * (y - BASE_Y) / 8.0) / 2
        add(blade, f"barb_{i}", (bx - 0.5, y, 7.55), (bx + 0.4, y + 0.9, 8.45), "netherite",
            ("z", 45, (bx, y + 0.45, 8)))

    # Rift thread flickering inside the split
    for i, y in enumerate((14.1, 15.5, 16.9, 18.3, 19.7)):
        mid = 7.55 + curve(y + 0.45)
        add(glow, f"thread_{i}", (mid - 0.12, y, 7.85), (mid + 0.12, y + 0.9 - 0.1 * i, 8.15), "glow")

    # Hovering rift core
    c = (8, CORE_Y, 8)
    add(core, "core_face", (6.95, CORE_Y - 1.05, 7.2), (9.05, CORE_Y + 1.05, 8.8), "crystal", ("z", 45, c))
    add(core, "core_side", (7.2, CORE_Y - 0.8, 7.2), (8.8, CORE_Y + 0.8, 8.8), "crystal", ("x", 45, c))
    add(core, "core_spike", (7.35, CORE_Y - 0.65, 6.85), (8.65, CORE_Y + 0.65, 9.15), "crystal", ("z", 45, c))
    add(core, "core_top", (7.65, CORE_Y + 1.2, 7.65), (8.35, CORE_Y + 1.85, 8.35), "crystal",
        ("y", 45, (8, CORE_Y + 1.5, 8)))
    add(core, "core_bottom", (7.65, CORE_Y - 1.85, 7.65), (8.35, CORE_Y - 1.2, 8.35), "crystal",
        ("y", 45, (8, CORE_Y - 1.5, 8)))

    add(shard, "shard", (7.75, CORE_Y - 0.6, 7.75), (8.25, CORE_Y + 0.6, 8.25), "crystal", ("z", 22.5, c))
    return {"blade": blade, "glow": glow, "core": core, "shard": shard}


def corners(e):
    lo, hi = e["from"], e["to"]
    pts = [[x, y, z] for x in (lo[0], hi[0]) for y in (lo[1], hi[1]) for z in (lo[2], hi[2])]
    rot = e.get("rotation")
    if rot:
        a = math.radians(rot["angle"])
        i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[rot["axis"]]
        for p in pts:
            u, v = p[i] - rot["origin"][i], p[j] - rot["origin"][j]
            p[i] = rot["origin"][i] + u * math.cos(a) - v * math.sin(a)
            p[j] = rot["origin"][j] + u * math.sin(a) + v * math.cos(a)
    return pts


def rotate(p, degrees):
    """Same order as vanilla ItemTransform (rotationXYZ): Z is applied to the vector first."""
    x, y, z = p
    rx, ry, rz = (math.radians(d) for d in degrees)
    x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
    x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
    y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
    return x, y, z


def fitted(elements, rotation, fill=16.0):
    """Scale and translation that centre the whole weapon in one inventory slot."""
    pts = [rotate([c - 8 for c in p], rotation) for e in elements for p in corners(e)]
    xs, ys = [p[0] for p in pts], [p[1] for p in pts]
    scale = fill / max(max(xs) - min(xs), max(ys) - min(ys))
    return {"rotation": list(rotation),
            "translation": [round(-scale * (max(xs) + min(xs)) / 2, 2), round(-scale * (max(ys) + min(ys)) / 2, 2), 0],
            "scale": [round(scale, 3)] * 3}


def display(everything):
    def hand(rotation, translation, scale):
        return {"rotation": rotation, "translation": translation, "scale": [scale] * 3}

    return {
        # Hand transforms match the Sabre (same grip), third-person scale matches the Tidebreaker
        "thirdperson_righthand": hand([0, 90, 10], [0, 1.4, 1], 0.8),
        "thirdperson_lefthand": hand([0, -90, -10], [0, 1.4, 1], 0.8),
        "firstperson_righthand": hand([0, 90, -20], [1.13, 2.3, 0.4], 0.56),
        "firstperson_lefthand": hand([0, -90, 20], [1.13, 2.3, 0.4], 0.56),
        "gui": fitted(everything, (0, 30, -45)),
        "ground": {"rotation": [0, 0, 0], "translation": [0, 1, 0], "scale": [0.45] * 3},
        "fixed": fitted(everything, (0, 180, -45)),
        "head": {"rotation": [0, 0, 0], "translation": [0, 10, 0], "scale": [0.8] * 3},
    }


def write(path, data):
    path.write_text(json.dumps(data, indent=1) + "\n")


def main():
    parts = build()
    for e in (e for part in parts.values() for e in part):
        assert all(-16 <= c <= 32 for c in e["from"] + e["to"]), f"out of model bounds: {e['name']}"
    models = ASSETS / "models/item"
    texture().save(ASSETS / "textures/item/abyssal_slasher_blade.png")
    textures = {"layer0": TEXTURE, "particle": TEXTURE}
    for name, elements in parts.items():
        write(models / f"abyssal_slasher_{name}.json", {"textures": textures, "elements": elements})
    everything = [e for name, part in parts.items() if name != "shard" for e in part]
    write(models / "abyssal_slasher.json", {
        "parent": "minecraft:builtin/entity",
        "gui_light": "front",
        "textures": {"particle": TEXTURE},
        "display": display(everything),
    })
    print({k: len(v) for k, v in parts.items()})


if __name__ == "__main__":
    main()
