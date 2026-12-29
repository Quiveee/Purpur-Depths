#!/usr/bin/env bash
set -euo pipefail

# Run from the NeoForge project root.
ROOT="$(pwd)"
ASSETS="$ROOT/src/main/resources/assets/qitbcommand"
TEXTURES="$ASSETS/textures/block"
MODELS="$ASSETS/models/block"

mkdir -p "$TEXTURES" "$MODELS"

# Generate crisp 16x16 RGBA textures using only Python's standard library.
cat <<'EOF' > /tmp/qitb_generate_ocean_textures.py
import os
import random
import struct
import zlib

OUT = os.environ["QITB_TEXTURE_DIR"]
os.makedirs(OUT, exist_ok=True)

def png_chunk(kind, data):
    return (
        struct.pack(">I", len(data)) + kind + data +
        struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff)
    )

def save_png(name, pixels):
    raw = b"".join(
        b"\x00" + bytes(channel for pixel in row for channel in pixel)
        for row in pixels
    )
    header = struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0)
    png = (
        b"\x89PNG\r\n\x1a\n" +
        png_chunk(b"IHDR", header) +
        png_chunk(b"IDAT", zlib.compress(raw, 9)) +
        png_chunk(b"IEND", b"")
    )
    with open(os.path.join(OUT, name), "wb") as f:
        f.write(png)

def canvas(color):
    return [[color for _ in range(16)] for _ in range(16)]

def set_pixel(p, x, y, color):
    if 0 <= x < 16 and 0 <= y < 16:
        p[y][x] = color

def speckles(p, seed, colors, count):
    rng = random.Random(seed)
    for _ in range(count):
        x, y = rng.randrange(16), rng.randrange(16)
        set_pixel(p, x, y, rng.choice(colors))

# Weathered damp oak: horizontal plank bands, dark seams, grain marks.
p = canvas((77, 53, 37, 255))
for y in range(16):
    plank = (y // 4) % 2
    base = [(111, 77, 51, 255), (91, 64, 43, 255)][plank]
    for x in range(16):
        p[y][x] = base
    if y % 4 == 0:
        for x in range(16):
            p[y][x] = (42, 35, 30, 255)
for y in (2, 6, 10, 14):
    for x in range(16):
        if x not in (3, 4, 11, 12):
            set_pixel(p, x, y, (124, 88, 58, 255))
speckles(p, 11, [(54, 67, 55, 255), (139, 102, 66, 255),
                 (69, 79, 66, 255), (38, 44, 39, 255)], 25)
save_png("salvage_crate_wood.png", p)

# Oxidized brass: metal plates, highlights, rivets and verdigris.
p = canvas((105, 83, 42, 255))
for y in range(16):
    for x in range(16):
        if x in (0, 15) or y in (0, 15):
            p[y][x] = (48, 48, 36, 255)
        elif y in (1, 2):
            p[y][x] = (177, 145, 76, 255)
        elif (x + y) % 7 == 0:
            p[y][x] = (130, 115, 58, 255)
for x, y in ((2, 2), (13, 2), (2, 13), (13, 13),
             (7, 2), (7, 13)):
    set_pixel(p, x, y, (226, 194, 112, 255))
    set_pixel(p, x + 1, y, (65, 53, 34, 255))
speckles(p, 22, [(39, 119, 104, 255), (48, 145, 120, 255),
                 (181, 151, 79, 255), (77, 68, 43, 255)], 30)
save_png("salvage_crate_brass.png", p)

# Barnacles: pale shell clusters, dark crevices and algae.
p = canvas((53, 69, 57, 255))
for x, y in ((2, 3), (7, 2), (11, 4), (4, 10), (10, 11), (14, 14)):
    for dx, dy, color in (
        (0, 0, (177, 174, 145, 255)),
        (-1, 0, (113, 125, 103, 255)),
        (1, 0, (218, 211, 180, 255)),
        (0, -1, (225, 220, 191, 255)),
        (0, 1, (126, 133, 109, 255)),
    ):
        set_pixel(p, x + dx, y + dy, color)
speckles(p, 33, [(35, 93, 72, 255), (75, 119, 85, 255),
                 (202, 197, 166, 255), (95, 91, 74, 255)], 38)
save_png("salvage_crate_barnacle.png", p)

# Dark slate rock with subtle blue-grey strata.
p = canvas((43, 53, 62, 255))
for y in range(16):
    for x in range(16):
        if (x * 3 + y * 5) % 11 == 0:
            p[y][x] = (75, 91, 99, 255)
        elif (x + y * 2) % 13 == 0:
            p[y][x] = (29, 38, 47, 255)
speckles(p, 44, [(57, 72, 81, 255), (88, 102, 108, 255),
                 (34, 44, 53, 255), (20, 30, 38, 255)], 38)
save_png("mineral_outcrop_rock.png", p)

# Aquamarine crystal with bright facets and specular edge pixels.
p = canvas((8, 91, 110, 255))
for y in range(16):
    for x in range(16):
        if x < 5:
            p[y][x] = (18, 139, 153, 255)
        elif x < 10:
            p[y][x] = (12, 179, 190, 255)
        else:
            p[y][x] = (5, 91, 125, 255)
for x, y in ((5, 1), (6, 2), (4, 4), (7, 6), (3, 8),
             (8, 10), (2, 12), (9, 14), (10, 3), (12, 7)):
    set_pixel(p, x, y, (210, 255, 250, 255))
speckles(p, 55, [(36, 220, 220, 255), (3, 65, 103, 255),
                 (125, 244, 239, 255)], 18)
save_png("mineral_outcrop_crystal.png", p)

# Riveted naval steel with dark plates and restrained rust streaks.
p = canvas((45, 57, 66, 255))
for y in range(16):
    for x in range(16):
        if x in (0, 15) or y in (0, 15):
            p[y][x] = (24, 31, 38, 255)
        elif x % 5 == 0:
            p[y][x] = (67, 79, 84, 255)
for x, y in ((2, 2), (13, 2), (2, 13), (13, 13),
             (7, 2), (7, 13)):
    set_pixel(p, x, y, (158, 164, 157, 255))
    set_pixel(p, x + 1, y, (29, 37, 43, 255))
for x, y in ((4, 5), (5, 6), (10, 8), (11, 9), (3, 12)):
    set_pixel(p, x, y, (135, 70, 43, 255))
speckles(p, 66, [(79, 91, 95, 255), (35, 43, 50, 255),
                 (111, 65, 45, 255)], 25)
save_png("sunken_relay_hull.png", p)

# Beacon core: cyan luminous grid with bright intersections.
p = canvas((2, 38, 59, 255))
for y in range(16):
    for x in range(16):
        if x in (3, 4, 11, 12) or y in (3, 4, 11, 12):
            p[y][x] = (8, 125, 157, 255)
        if (x in (4, 11) and y in (4, 11)):
            p[y][x] = (182, 255, 255, 255)
for x, y in ((7, 2), (8, 2), (7, 13), (8, 13),
             (2, 7), (2, 8), (13, 7), (13, 8)):
    set_pixel(p, x, y, (65, 232, 244, 255))
speckles(p, 77, [(25, 192, 216, 255), (115, 248, 255, 255)], 16)
save_png("sunken_relay_core.png", p)

print("Generated seven 16x16 RGBA block textures.")
EOF

QITB_TEXTURE_DIR="$TEXTURES" python3 /tmp/qitb_generate_ocean_textures.py
rm -f /tmp/qitb_generate_ocean_textures.py

# Build the three replacement models. All faces have explicit valid UVs.
cat <<'EOF' > /tmp/qitb_generate_ocean_models.py
import json
import os

OUT = os.environ["QITB_MODEL_DIR"]
os.makedirs(OUT, exist_ok=True)

def face(texture):
    return {
        "uv": [0, 0, 16, 16],
        "texture": "#" + texture
    }

def element(start, end, material, face_map=None):
    materials = face_map or {}
    faces = {
        side: face(materials.get(side, material))
        for side in ("north", "south", "east", "west", "up", "down")
    }
    return {"from": list(start), "to": list(end), "faces": faces}

def display():
    return {
        "thirdperson_righthand": {
            "rotation": [75, 45, 0], "translation": [0, 2.5, 0],
            "scale": [0.55, 0.55, 0.55]
        },
        "thirdperson_lefthand": {
            "rotation": [75, 45, 0], "translation": [0, 2.5, 0],
            "scale": [0.55, 0.55, 0.55]
        },
        "firstperson_righthand": {
            "rotation": [0, 45, 0], "translation": [0, 0, 0],
            "scale": [0.4, 0.4, 0.4]
        },
        "firstperson_lefthand": {
            "rotation": [0, 225, 0], "translation": [0, 0, 0],
            "scale": [0.4, 0.4, 0.4]
        },
        "gui": {
            "rotation": [30, 225, 0], "translation": [0, 0, 0],
            "scale": [0.75, 0.75, 0.75]
        },
        "ground": {
            "rotation": [0, 0, 0], "translation": [0, 3, 0],
            "scale": [0.5, 0.5, 0.5]
        },
        "fixed": {
            "rotation": [0, 0, 0], "translation": [0, 0, 0],
            "scale": [1, 1, 1]
        }
    }

def write_model(name, textures, elements):
    model = {
        "textures": {**textures, "particle": next(iter(textures))},
        "elements": elements,
        "display": display()
    }
    path = os.path.join(OUT, name + ".json")
    with open(path, "w", encoding="utf-8") as f:
        json.dump(model, f, indent=2)
        f.write("\n")

# SALVAGE CRATE: rectangular sea chest with plank panels, brass fittings,
# a stepped lid and small barnacle clusters.
write_model(
    "salvage_crate",
    {
        "wood": "qitbcommand:block/salvage_crate_wood",
        "brass": "qitbcommand:block/salvage_crate_brass",
        "barnacle": "qitbcommand:block/salvage_crate_barnacle"
    },
    [
        # Wide, solid lower chest body.
        element((1, 1, 2), (15, 7, 14), "wood"),
        # Recessed-looking plank panels on the four sides.
        element((2, 2, 1), (14, 6, 2), "wood"),
        element((2, 2, 14), (14, 6, 15), "wood"),
        element((0, 2, 3), (1, 6, 13), "wood"),
        element((15, 2, 3), (16, 6, 13), "wood"),
        # Narrow dark plank seams represented by inset wood strips.
        element((2, 3, 1), (14, 3.35, 2), "wood"),
        element((2, 3, 14), (14, 3.35, 15), "wood"),
        # Brass base bands and corner straps.
        element((1, 1, 1), (15, 2, 2), "brass"),
        element((1, 1, 14), (15, 2, 15), "brass"),
        element((1, 2, 1), (2, 7, 2), "brass"),
        element((14, 2, 1), (15, 7, 2), "brass"),
        element((1, 2, 14), (2, 7, 15), "brass"),
        element((14, 2, 14), (15, 7, 15), "brass"),
        # Stepped lid: lower lip, main lid and raised central cap.
        element((0.5, 7, 1.5), (15.5, 8, 14.5), "brass"),
        element((1, 8, 2), (15, 11, 14), "wood"),
        element((2, 11, 3), (14, 12, 13), "wood"),
        # Lid seam and brass bands.
        element((1, 8, 1.5), (15, 8.5, 2), "brass"),
        element((1, 8, 14), (15, 8.5, 14.5), "brass"),
        element((1, 8, 2), (2, 11, 14), "brass"),
        element((14, 8, 2), (15, 11, 14), "brass"),
        # Front lock plate and central latch.
        element((6, 3, 0.5), (10, 6, 1.5), "brass"),
        element((7, 3.5, 0), (9, 5.5, 0.5), "brass"),
        # Small barnacle patches on the chest corners and lid.
        element((2, 7, 3), (4, 8, 5), "barnacle"),
        element((12, 7, 10), (14, 8, 12), "barnacle"),
        element((3, 11, 4), (5, 12, 6), "barnacle"),
        element((11, 11, 9), (13, 12, 11), "barnacle")
    ]
)

# MINERAL OUTCROP: dark slate shelf with several staggered crystal formations.
write_model(
    "mineral_outcrop",
    {
        "rock": "qitbcommand:block/mineral_outcrop_rock",
        "crystal": "qitbcommand:block/mineral_outcrop_crystal"
    },
    [
        # Broad uneven seabed shelf.
        element((0, 0, 1), (16, 3, 15), "rock"),
        element((1, 3, 2), (15, 5, 14), "rock"),
        element((3, 5, 4), (13, 6, 12), "rock"),
        # Main crystal cluster.
        element((3, 5, 5), (6, 13, 9), "crystal"),
        element((5, 6, 6), (7, 14, 8), "crystal"),
        # Tall rear crystal.
        element((9, 5, 7), (12, 15, 10), "crystal"),
        element((10, 6, 8), (13, 13, 9), "crystal"),
        # Smaller side prisms.
        element((1, 4, 8), (3, 9, 10), "crystal"),
        element((13, 4, 4), (15, 10, 6), "crystal"),
        element((7, 4, 2), (9, 8, 4), "crystal"),
        # Exposed dark mineral nodules around the shelf.
        element((1, 3, 3), (4, 5, 5), "rock"),
        element((11, 3, 11), (14, 5, 14), "rock"),
        element((6, 3, 11), (9, 4, 14), "rock")
    ]
)

# SUNKEN RELAY: weighted tripod-like base, steel housing, cyan beacon cage
# and tilted-looking antenna fins formed from valid rectangular elements.
write_model(
    "sunken_relay",
    {
        "hull": "qitbcommand:block/sunken_relay_hull",
        "core": "qitbcommand:block/sunken_relay_core"
    },
    [
        # Weighted seabed foot and tripod legs.
        element((2, 0, 2), (14, 3, 14), "hull"),
        element((1, 1, 1), (5, 5, 5), "hull"),
        element((11, 1, 1), (15, 5, 5), "hull"),
        element((5, 1, 11), (11, 5, 15), "hull"),
        # Central ribbed cylindrical housing, approximated with stepped plates.
        element((4, 3, 4), (12, 5, 12), "hull"),
        element((3, 5, 3), (13, 11, 13), "hull"),
        element((4, 11, 4), (12, 13, 12), "hull"),
        element((5, 13, 5), (11, 14, 11), "hull"),
        # Vertical ribs around the housing.
        element((3, 6, 5), (4, 12, 11), "hull"),
        element((12, 6, 5), (13, 12, 11), "hull"),
        element((5, 6, 3), (11, 12, 4), "hull"),
        element((5, 6, 12), (11, 12, 13), "hull"),
        # Glowing core cage and central beacon.
        element((5, 6, 5), (11, 12, 11), "core"),
        element((6, 7, 6), (10, 11, 10), "core"),
        # Antenna fins and top signal cap.
        element((1, 12, 7), (4, 15, 9), "hull"),
        element((12, 12, 7), (15, 15, 9), "hull"),
        element((7, 14, 1), (9, 16, 4), "hull"),
        element((7, 14, 12), (9, 16, 15), "hull"),
        element((6, 14, 6), (10, 16, 10), "core"),
        # Small hull plates and seabed encrustation.
        element((2, 3, 5), (4, 4, 8), "hull"),
        element((12, 3, 8), (14, 4, 11), "hull"),
        element((5, 1, 2), (8, 2, 4), "hull"),
        element((9, 1, 12), (12, 2, 14), "hull")
    ]
)

print("Generated salvage_crate.json, mineral_outcrop.json and sunken_relay.json.")
EOF

QITB_MODEL_DIR="$MODELS" python3 /tmp/qitb_generate_ocean_models.py
rm -f /tmp/qitb_generate_ocean_models.py

# Validate JSON syntax immediately. Any invalid model stops the script.
python3 -m json.tool "$MODELS/salvage_crate.json" > /dev/null
python3 -m json.tool "$MODELS/mineral_outcrop.json" > /dev/null
python3 -m json.tool "$MODELS/sunken_relay.json" > /dev/null

echo
echo "Successfully generated and validated the three ocean block models."
echo "Textures: $TEXTURES"
echo "Models:   $MODELS"
echo
echo "Next: run ./gradlew build"
