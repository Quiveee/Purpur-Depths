#!/usr/bin/env bash
set -euo pipefail

TEX_DIR="src/main/resources/assets/qitbcommand/textures/block"
MOD_DIR="src/main/resources/assets/qitbcommand/models/block"

mkdir -p "$TEX_DIR" "$MOD_DIR"

python3 - <<'EOF'
import os
import struct
import zlib

TEX_DIR = "src/main/resources/assets/qitbcommand/textures/block"

def png_chunk(chunk_type: bytes, data: bytes) -> bytes:
    crc = zlib.crc32(chunk_type + data) & 0xFFFFFFFF
    return struct.pack(">I", len(data)) + chunk_type + data + struct.pack(">I", crc)

def write_png(filename: str, rows: list[str], palette: dict[str, tuple[int, int, int, int]]) -> None:
    assert len(rows) == 16, f"{filename}: expected 16 rows, got {len(rows)}"
    assert all(len(r) == 16 for r in rows), (
        f"{filename}: row lengths {[len(r) for r in rows]} are not all 16"
    )

    raw = bytearray()
    for y, row in enumerate(rows):
        raw.append(0)  # filter type 0 (None)
        for x, ch in enumerate(row):
            assert ch in palette, f"{filename}: unknown char {ch!r} at ({x}, {y})"
            raw.extend(palette[ch])

    ihdr = struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0)  # 8-bit RGBA
    idat = zlib.compress(bytes(raw), level=9)
    png = b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", ihdr) + png_chunk(b"IDAT", idat) + png_chunk(b"IEND", b"")

    out_path = os.path.join(TEX_DIR, filename)
    with open(out_path, "wb") as f:
        f.write(png)

# 1. glow_anemone_base.png: rough mottled seabed rock holdfast encrusted with tiny teal/violet coral polyps
glow_anemone_base_palette = {
    "D": (28, 34, 40, 255),    # deep craggy seabed rock shadow
    "R": (50, 60, 68, 255),    # dark mottled slate rock
    "M": (76, 90, 98, 255),    # weathered limestone highlight
    "T": (32, 152, 156, 255),  # encrusted teal coral polyp
    "V": (162, 78, 178, 255),  # tiny violet coral polyp
}
glow_anemone_base_rows = [
    "RRMRRDRRTRRMRRDR",
    "RMMMDRRRTRRMMRRR",
    "DRMDRRVRRRRRDRRM",
    "RRDRRRVRRMRRRTRR",
    "RMRRTRRRRRMMRTRD",
    "DDRRTTRRDMDRRDRR",
    "RMMRRRRRMRRRVRRR",
    "RRMRDRRMRDRRVMRR",
    "DRRRRTRRDRRRRDRR",
    "RRMMTTRRRMRRMRRD",
    "RRDRRRRRVVRDRRRR",
    "RMMDRRRRVRRRMRMR",
    "RRRDRMRRRRDRRTRR",
    "RMRRMRRDRMMRTTRR",
    "RRDDRRMRRDRRRDRD",
    "DDDDDDRRDDDDDDDD",
]

# 2. glow_anemone_tentacle.png: forked, lacy sea-fan / staghorn coral branch silhouette (cutout RGBA)
glow_anemone_tentacle_palette = {
    ".": (0, 0, 0, 0),         # transparent background
    "D": (12, 58, 68, 255),    # deep ocean-teal core / trunk shadow
    "T": (24, 118, 128, 255),  # ocean-teal branching limbs
    "S": (48, 176, 178, 255),  # bright sea-teal upper twigs
    "C": (106, 248, 252, 255), # glowing cyan tips
    "M": (246, 102, 186, 255), # warm magenta/coral glowing buds
}
glow_anemone_tentacle_rows = [
    "..C....M...C.M..",
    ".MCM..CSS.MC.CS.",
    "..S.S..S...S..S.",
    "..ST.SST..TS.TS.",
    ".C.TS.ST..TSTS..",
    ".MS.T..D..TTD..C",
    "..T.TD.D.DT.T.SM",
    "...TDD.DDT..TT..",
    "....TTDDD..TD...",
    ".....DDDDTTT....",
    "....T.DDDDD.....",
    "...CT..DDD......",
    "....ST.DDD......",
    "......DDDDD.....",
    ".....DDTTDDD....",
    ".....DDTTTDD....",
]

# 3. glow_anemone_branch_alt.png: second slightly asymmetric branching silhouette (cutout RGBA)
glow_anemone_branch_alt_palette = {
    ".": (0, 0, 0, 0),         # transparent background
    "D": (12, 54, 66, 255),    # deep ocean-teal trunk shadow
    "T": (28, 126, 134, 255),  # ocean-teal mid branch
    "S": (56, 184, 182, 255),  # sea-teal fine twig
    "C": (118, 252, 246, 255), # glowing cyan bud
    "M": (252, 118, 168, 255), # warm coral-magenta bud
}
glow_anemone_branch_alt_rows = [
    ".M...C...M....C.",
    ".CS..MC.CSS..MS.",
    "..S..S...ST..S..",
    "..TS.TS..T.ST...",
    ".C.TTD..S..TT.C.",
    ".MS.TD..T.DT.SM.",
    "..T..D.DT.TT.T..",
    "...TTDDDT.DDD...",
    "....DDDDDTTD..C.",
    ".....DDDTTD..SM.",
    "......DDDDDTTT..",
    "......DDDD.T....",
    ".....DDDDD......",
    "....DDTTDDD.....",
    "....DDTTTDDD....",
    "....DDDTTDDD....",
]

assets = [
    ("glow_anemone_base.png", glow_anemone_base_rows, glow_anemone_base_palette),
    ("glow_anemone_tentacle.png", glow_anemone_tentacle_rows, glow_anemone_tentacle_palette),
    ("glow_anemone_branch_alt.png", glow_anemone_branch_alt_rows, glow_anemone_branch_alt_palette),
]

for fname, rows, palette in assets:
    write_png(fname, rows, palette)
    print(f"Wrote {os.path.join(TEX_DIR, fname)}")
EOF

cat <<'EOF' > "$MOD_DIR/glow_anemone.json"
{
  "render_type": "cutout",
  "textures": {
    "base": "qitbcommand:block/glow_anemone_base",
    "tentacle": "qitbcommand:block/glow_anemone_tentacle",
    "branch_alt": "qitbcommand:block/glow_anemone_branch_alt",
    "particle": "qitbcommand:block/glow_anemone_base"
  },
  "elements": [
    {
      "name": "holdfast_mound_main",
      "from": [3, 0, 5],
      "to": [10, 2.5, 11],
      "faces": {
        "north": { "uv": [0, 12, 7, 15], "texture": "#base" },
        "east":  { "uv": [4, 12, 10, 15], "texture": "#base" },
        "south": { "uv": [6, 12, 13, 15], "texture": "#base" },
        "west":  { "uv": [2, 12, 8, 15], "texture": "#base" },
        "up":    { "uv": [1, 2, 8, 8], "texture": "#base" },
        "down":  { "uv": [1, 2, 8, 8], "texture": "#base", "cullface": "down" }
      }
    },
    {
      "name": "holdfast_mound_east",
      "from": [8, 0, 3],
      "to": [14, 1.8, 9],
      "faces": {
        "north": { "uv": [8, 13, 14, 15], "texture": "#base" },
        "east":  { "uv": [5, 13, 11, 15], "texture": "#base" },
        "south": { "uv": [3, 13, 9, 15], "texture": "#base" },
        "west":  { "uv": [9, 13, 15, 15], "texture": "#base" },
        "up":    { "uv": [8, 6, 14, 12], "texture": "#base" },
        "down":  { "uv": [8, 6, 14, 12], "texture": "#base", "cullface": "down" }
      }
    },
    {
      "name": "holdfast_mound_south",
      "from": [7, 0, 9],
      "to": [13, 2.0, 14],
      "faces": {
        "north": { "uv": [2, 13, 8, 15], "texture": "#base" },
        "east":  { "uv": [10, 13, 15, 15], "texture": "#base" },
        "south": { "uv": [1, 13, 7, 15], "texture": "#base" },
        "west":  { "uv": [6, 13, 11, 15], "texture": "#base" },
        "up":    { "uv": [4, 9, 10, 14], "texture": "#base" },
        "down":  { "uv": [4, 9, 10, 14], "texture": "#base", "cullface": "down" }
      }
    },
    {
      "name": "holdfast_mound_west_low",
      "from": [1, 0, 8],
      "to": [6, 1.3, 13],
      "faces": {
        "north": { "uv": [9, 14, 14, 16], "texture": "#base" },
        "east":  { "uv": [2, 14, 7, 16], "texture": "#base" },
        "south": { "uv": [5, 14, 10, 16], "texture": "#base" },
        "west":  { "uv": [0, 14, 5, 16], "texture": "#base" },
        "up":    { "uv": [2, 0, 7, 5], "texture": "#base" },
        "down":  { "uv": [2, 0, 7, 5], "texture": "#base", "cullface": "down" }
      }
    },
    {
      "name": "outer_fan_north",
      "from": [-6, 0.8, 3.2],
      "to": [22, 15.0, 3.2],
      "rotation": { "origin": [8, 0.8, 3.2], "axis": "x", "angle": -45 },
      "shade": false,
      "faces": {
        "north": { "uv": [0, 0, 16, 16], "texture": "#tentacle" },
        "south": { "uv": [0, 0, 16, 16], "texture": "#tentacle" }
      }
    },
    {
      "name": "outer_fan_south",
      "from": [-6, 0.8, 12.8],
      "to": [22, 15.0, 12.8],
      "rotation": { "origin": [8, 0.8, 12.8], "axis": "x", "angle": 45 },
      "shade": false,
      "faces": {
        "north": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" },
        "south": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" }
      }
    },
    {
      "name": "outer_fan_west",
      "from": [3.2, 0.8, -6],
      "to": [3.2, 14.5, 22],
      "rotation": { "origin": [3.2, 0.8, 8], "axis": "z", "angle": 45 },
      "shade": false,
      "faces": {
        "east": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" },
        "west": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" }
      }
    },
    {
      "name": "outer_fan_east",
      "from": [12.8, 0.8, -6],
      "to": [12.8, 14.5, 22],
      "rotation": { "origin": [12.8, 0.8, 8], "axis": "z", "angle": -45 },
      "shade": false,
      "faces": {
        "east": { "uv": [0, 0, 16, 16], "texture": "#tentacle" },
        "west": { "uv": [0, 0, 16, 16], "texture": "#tentacle" }
      }
    },
    {
      "name": "mid_frond_north",
      "from": [-4, 1.2, 5.2],
      "to": [20, 18.5, 5.2],
      "rotation": { "origin": [8, 1.2, 5.2], "axis": "x", "angle": -22.5 },
      "shade": false,
      "faces": {
        "north": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" },
        "south": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" }
      }
    },
    {
      "name": "mid_frond_south",
      "from": [-4, 1.2, 10.8],
      "to": [20, 18.5, 10.8],
      "rotation": { "origin": [8, 1.2, 10.8], "axis": "x", "angle": 22.5 },
      "shade": false,
      "faces": {
        "north": { "uv": [0, 0, 16, 16], "texture": "#tentacle" },
        "south": { "uv": [0, 0, 16, 16], "texture": "#tentacle" }
      }
    },
    {
      "name": "mid_frond_west",
      "from": [5.2, 1.2, -4],
      "to": [5.2, 18.0, 20],
      "rotation": { "origin": [5.2, 1.2, 8], "axis": "z", "angle": 22.5 },
      "shade": false,
      "faces": {
        "east": { "uv": [0, 0, 16, 16], "texture": "#tentacle" },
        "west": { "uv": [0, 0, 16, 16], "texture": "#tentacle" }
      }
    },
    {
      "name": "mid_frond_east",
      "from": [10.8, 1.2, -4],
      "to": [10.8, 18.0, 20],
      "rotation": { "origin": [10.8, 1.2, 8], "axis": "z", "angle": -22.5 },
      "shade": false,
      "faces": {
        "east": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" },
        "west": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" }
      }
    },
    {
      "name": "mid_diag_a",
      "from": [-3.5, 1.0, 4.4],
      "to": [19.5, 17.5, 4.4],
      "rotation": { "origin": [8, 1.0, 8], "axis": "y", "angle": 45 },
      "shade": false,
      "faces": {
        "north": { "uv": [0, 0, 16, 16], "texture": "#tentacle" },
        "south": { "uv": [0, 0, 16, 16], "texture": "#tentacle" }
      }
    },
    {
      "name": "mid_diag_b",
      "from": [-3.5, 1.0, 11.6],
      "to": [19.5, 17.5, 11.6],
      "rotation": { "origin": [8, 1.0, 8], "axis": "y", "angle": 45 },
      "shade": false,
      "faces": {
        "north": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" },
        "south": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" }
      }
    },
    {
      "name": "mid_diag_c",
      "from": [-3.5, 1.0, 4.8],
      "to": [19.5, 17.2, 4.8],
      "rotation": { "origin": [8, 1.0, 8], "axis": "y", "angle": -45 },
      "shade": false,
      "faces": {
        "north": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" },
        "south": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" }
      }
    },
    {
      "name": "mid_diag_d",
      "from": [-3.5, 1.0, 11.2],
      "to": [19.5, 17.2, 11.2],
      "rotation": { "origin": [8, 1.0, 8], "axis": "y", "angle": -45 },
      "shade": false,
      "faces": {
        "north": { "uv": [0, 0, 16, 16], "texture": "#tentacle" },
        "south": { "uv": [0, 0, 16, 16], "texture": "#tentacle" }
      }
    },
    {
      "name": "crown_center_ns",
      "from": [-1, 1.5, 7.6],
      "to": [17, 22, 7.6],
      "rotation": { "origin": [8, 1.5, 7.6], "axis": "y", "angle": 0 },
      "shade": false,
      "faces": {
        "north": { "uv": [0, 0, 16, 16], "texture": "#tentacle" },
        "south": { "uv": [0, 0, 16, 16], "texture": "#tentacle" }
      }
    },
    {
      "name": "crown_center_ew",
      "from": [8.4, 1.5, -1],
      "to": [8.4, 21.5, 17],
      "rotation": { "origin": [8.4, 1.5, 8], "axis": "y", "angle": 0 },
      "shade": false,
      "faces": {
        "east": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" },
        "west": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" }
      }
    },
    {
      "name": "crown_diag_pos22",
      "from": [-0.5, 1.8, 7.1],
      "to": [16.5, 21.0, 7.1],
      "rotation": { "origin": [8, 1.8, 8], "axis": "y", "angle": 22.5 },
      "shade": false,
      "faces": {
        "north": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" },
        "south": { "uv": [0, 0, 16, 16], "texture": "#branch_alt" }
      }
    },
    {
      "name": "crown_diag_neg22",
      "from": [-0.5, 1.8, 8.9],
      "to": [16.5, 20.5, 8.9],
      "rotation": { "origin": [8, 1.8, 8], "axis": "y", "angle": -22.5 },
      "shade": false,
      "faces": {
        "north": { "uv": [0, 0, 16, 16], "texture": "#tentacle" },
        "south": { "uv": [0, 0, 16, 16], "texture": "#tentacle" }
      }
    }
  ],
  "display": {
    "thirdperson_righthand": {
      "rotation": [65, 45, 0],
      "translation": [0, 2.5, 1],
      "scale": [0.35, 0.35, 0.35]
    },
    "thirdperson_lefthand": {
      "rotation": [65, 45, 0],
      "translation": [0, 2.5, 1],
      "scale": [0.35, 0.35, 0.35]
    },
    "firstperson_righthand": {
      "rotation": [0, 45, 0],
      "translation": [0, 1.5, 0],
      "scale": [0.38, 0.38, 0.38]
    },
    "firstperson_lefthand": {
      "rotation": [0, 225, 0],
      "translation": [0, 1.5, 0],
      "scale": [0.38, 0.38, 0.38]
    },
    "gui": {
      "rotation": [28, 225, 0],
      "translation": [0, -1, 0],
      "scale": [0.55, 0.55, 0.55]
    },
    "ground": {
      "rotation": [0, 0, 0],
      "translation": [0, 2, 0],
      "scale": [0.32, 0.32, 0.32]
    },
    "fixed": {
      "rotation": [0, 0, 0],
      "translation": [0, -1, 0],
      "scale": [0.48, 0.48, 0.48]
    }
  }
}
EOF

# Validate every generated PNG is strictly 16x16 RGBA
python3 - <<'EOF'
import os
import struct

TEX_DIR = "src/main/resources/assets/qitbcommand/textures/block"
expected_pngs = [
    "glow_anemone_base.png",
    "glow_anemone_tentacle.png",
    "glow_anemone_branch_alt.png",
]

for name in expected_pngs:
    path = os.path.join(TEX_DIR, name)
    with open(path, "rb") as f:
        data = f.read()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", f"{name}: invalid PNG signature"
    assert data[12:16] == b"IHDR", f"{name}: missing IHDR chunk"
    width, height, bit_depth, color_type = struct.unpack(">IIBB", data[16:26])
    assert width == 16 and height == 16, f"{name}: expected 16x16, got {width}x{height}"
    assert bit_depth == 8 and color_type == 6, f"{name}: expected 8-bit RGBA, got depth={bit_depth} type={color_type}"
    print(f"OK PNG: {name} ({width}x{height} RGBA)")
EOF

# Validate glow_anemone.json syntax, coordinate bounds, UV bounds, and rotations
python3 -m json.tool "$MOD_DIR/glow_anemone.json" > /dev/null
echo "OK JSON: $MOD_DIR/glow_anemone.json"

python3 - <<'EOF'
import json

path = "src/main/resources/assets/qitbcommand/models/block/glow_anemone.json"
with open(path, "r", encoding="utf-8") as f:
    model = json.load(f)

allowed_angles = {-45, -22.5, 0, 22.5, 45}
branch_count = 0
for el in model["elements"]:
    for v in el["from"] + el["to"]:
        assert -16 <= v <= 32, f"{el['name']}: coord {v} outside -16..32"
    if "rotation" in el:
        rot = el["rotation"]
        assert rot["axis"] in {"x", "y", "z"}, f"{el['name']}: invalid axis"
        assert rot["angle"] in allowed_angles, f"{el['name']}: invalid angle {rot['angle']}"
    for face_name, face in el["faces"].items():
        uv = face["uv"]
        assert len(uv) == 4 and all(0 <= u <= 16 for u in uv), f"{el['name']}.{face_name}: invalid uv {uv}"
    if el["from"][0] == el["to"][0] or el["from"][2] == el["to"][2]:
        branch_count += 1

assert 12 <= branch_count <= 16, f"expected 12..16 branch planes, got {branch_count}"
print(f"OK MODEL: {len(model['elements'])} elements ({branch_count} cutout branch planes)")
EOF

echo "glow_anemone coral cluster textures and model updated and validated."
