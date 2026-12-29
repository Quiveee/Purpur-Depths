#!/usr/bin/env bash
set -euo pipefail

TEX_DIR="src/main/resources/assets/qitbcommand/textures/block"
MOD_DIR="src/main/resources/assets/qitbcommand/models/block"
JAVA_DIR="src/main/java/com/qitb/qitbcommand"

mkdir -p "$TEX_DIR" "$MOD_DIR" "$JAVA_DIR"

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

# 1. hydro_vent_chimney.png: crusty sulfur-orange, ochre, and rusty mineral chimney bark with dark vertical crevices
hydro_vent_chimney_palette = {
    "D": (42, 26, 20, 255),    # dark vertical crevice
    "R": (96, 48, 28, 255),    # deep rusty mineral crust
    "B": (144, 78, 34, 255),   # warm burnt-rust ridge
    "O": (188, 114, 42, 255),  # sulfur ochre highlight
    "S": (222, 154, 58, 255),  # bright crusty sulfur-orange edge
}
hydro_vent_chimney_rows = [
    "DOOBDROOBDROOBRD",
    "DSOBDRBOBDROOBRD",
    "DROBDRSOBDSOOBRD",
    "DROBDRSOBDROOBRD",
    "DSOBDRBOBDROOBRD",
    "DROBDRBOBDSOOBRD",
    "DROBDRSOBDROOBRD",
    "DRRBDRBOBDROOBRD",
    "DOOBDRBOBDROOBRD",
    "DSOBDRSOBDSRBBBD",
    "DROBDRSOBDRRBBBD",
    "DROBDRBOBDRRBBBD",
    "DRRBDRBOBDRBBBBD",
    "DOOBDRSOBDRRBBBD",
    "DRRBDRBOBDRRBBBD",
    "DDDDDDDDDDDDDDDD",
]

# 2. hydro_vent_cap.png: dark porous black-smoker sulfide rock crust with charcoal pores
hydro_vent_cap_palette = {
    "P": (18, 18, 22, 255),    # deep charcoal pore
    "D": (32, 30, 34, 255),    # dark sulfide crust
    "M": (52, 48, 50, 255),    # weathered black-smoker mid
    "L": (76, 68, 66, 255),    # subtle mineral crust ridge
    "R": (108, 72, 48, 255),   # faint rust-mineral rim fleck
}
hydro_vent_cap_rows = [
    "LLLLLLLLLLLLLLMD",
    "LMDPMMDMMMMPMMMD",
    "LMDDMMMLMMMDMMMD",
    "LMMMMMPDMMMMMRMD",
    "LMMRMMMDMMLMMMMD",
    "LMMMPMMMMMDPMMMD",
    "LMMLMMMMMMMDMMMD",
    "LMMMMDPMMMMDMMMD",
    "LMMDDMMMMMMLMMMD",
    "LMMMMMMMPMMMMRMD",
    "LMRMLMMDMMMMMMMD",
    "LMMMMMMMDDPMMMMD",
    "LMMMPMMMMMMMLMMD",
    "LMMDDMMMMMDMMMMD",
    "LMMMMMMMMMMMMMMD",
    "DDDDDDDDDDDDDDDD",
]

# 3. hydro_vent_core.png: deep ember-orange/gold vent throat glow recessed inside the chimney mouth
hydro_vent_core_palette = {
    "D": (84, 22, 10, 255),    # deep dark-ember rim
    "R": (162, 44, 14, 255),   # hot ember-red ring
    "O": (232, 106, 22, 255),  # bright ember-orange mid
    "G": (252, 184, 52, 255),  # glowing vent gold
    "Y": (255, 240, 152, 255), # white-gold center throat
}
hydro_vent_core_rows = [
    "DDDDDDDDDDDDDDDD",
    "DRRRRRRRRRRRRRRD",
    "DROOOOOOOOOOOORD",
    "DROOGGGGGGGGOORD",
    "DROGYYYYYYYYGORD",
    "DROGYYYYYYYYGORD",
    "DROGYYYYYYYYGORD",
    "DROGYYYYYYYYGORD",
    "DROGYYYYYYYYGORD",
    "DROGYYYYYYYYGORD",
    "DROGYYYYYYYYGORD",
    "DROGYYYYYYYYGORD",
    "DROOGGGGGGGGOORD",
    "DROOOOOOOOOOOORD",
    "DRRRRRRRRRRRRRRD",
    "DDDDDDDDDDDDDDDD",
]

# 4. mineral_outcrop_slab.png: stratified sandy-tan and weathered grey-beige coquina limestone layers
mineral_outcrop_slab_palette = {
    "D": (96, 90, 78, 255),    # dark horizontal fossil bedding seam
    "G": (132, 126, 112, 255), # weathered grey-beige layer
    "T": (166, 154, 130, 255), # sandy-tan limestone mid
    "L": (198, 186, 158, 255), # warm coquina highlight band
    "C": (222, 212, 188, 255), # crisp fossil/shell bedding highlight
}
mineral_outcrop_slab_rows = [
    "CCCCCCCCCCCCCCCG",
    "LLLLLLLLLLLLLLLG",
    "TTTTTTTTTTTTTTTD",
    "DDDDDGDDDDDGDDDD",
    "GGGGGGGGGGGGGGGD",
    "TTTLTTTTTLTTTTTG",
    "TTTTTTTTTTTTTTTD",
    "LLLLLLLLLLLLLLLG",
    "DDDDGDDDDDDDGDDD",
    "GGGGGTGGGGGGGGGD",
    "TTTTTTTTTTTTTTTD",
    "CLCCCCCCCCCCCCCG",
    "LLLLLLLLLLLLLLLG",
    "DDDDDDDDDDDDGDDD",
    "GGGGGGGGGGGGGGGD",
    "DDDDDDDDDDDDDDDD",
]

# 5. mineral_outcrop_ore.png: dark iron-slate rock flecked with metallic copper/gold mineral seams
mineral_outcrop_ore_palette = {
    "D": (28, 32, 38, 255),    # dark iron-slate border / shadow
    "S": (48, 56, 66, 255),    # iron-slate mid
    "L": (72, 82, 94, 255),    # slate bevel highlight
    "C": (184, 96, 52, 255),   # metallic copper vein
    "G": (236, 186, 68, 255),  # bright gold mineral fleck
}
mineral_outcrop_ore_rows = [
    "LLLLLLLLLLLLLLLD",
    "LSSSSSCSSSLSSSSD",
    "LSSSSCGGSSSSSSSD",
    "LSSSSSSCCSSSSSSD",
    "LSSSSSSSSSSSCSSD",
    "LSSLSSSSSSSCGGSD",
    "LSSSSSSSSSSCSSSD",
    "LSSCCSSSSSSSLSSD",
    "LSCGSSSSSSCSSSSD",
    "LSSCCSSSSCCSSSSD",
    "LSSSSSSSSCGSSSSD",
    "LSSSSSLSSCSSSSSD",
    "LSSCSSSSSSSSSSSD",
    "LSCGSSSSSSLSSSSD",
    "LSSSSSSSSSSSSSSD",
    "DDDDDDDDDDDDDDDD",
]

# 6. mineral_outcrop_crystal.png: bright aquamarine/cyan faceted crystal with crisp white top-left specular edge
mineral_outcrop_crystal_palette = {
    "D": (18, 96, 114, 255),   # deep crystal shadow facet
    "T": (34, 158, 178, 255),  # mid cyan facet
    "A": (72, 218, 224, 255),  # bright aquamarine body
    "B": (146, 248, 252, 255), # light cyan inner bevel
    "W": (244, 255, 255, 255), # crisp white top-left specular edge
}
mineral_outcrop_crystal_rows = [
    "WWWWWWWWWWWWBBTD",
    "WBBBBBBBBBBBBATD",
    "WBAAAAAAAAAABATD",
    "WBAAAAAAAAAATTTD",
    "WBAAAAABBAAATTTD",
    "WBAAAABBBAAATTTD",
    "WBAAAABAAAAATTTD",
    "WBAAAAAAAAAATTTD",
    "WBAAAAAAAAAATTTD",
    "WBAAAAAAAAAATTTD",
    "WBAAAAATTTTATTDT",
    "WBAAAATTTTTTTDDD",
    "WBTTTTTTTTTTTTDD",
    "WTTTTTTTTTTTTTDD",
    "WDDDDDDDDDDDDDDD",
    "DDDDDDDDDDDDDDDD",
]

assets = [
    ("hydro_vent_chimney.png", hydro_vent_chimney_rows, hydro_vent_chimney_palette),
    ("hydro_vent_cap.png", hydro_vent_cap_rows, hydro_vent_cap_palette),
    ("hydro_vent_core.png", hydro_vent_core_rows, hydro_vent_core_palette),
    ("mineral_outcrop_slab.png", mineral_outcrop_slab_rows, mineral_outcrop_slab_palette),
    ("mineral_outcrop_ore.png", mineral_outcrop_ore_rows, mineral_outcrop_ore_palette),
    ("mineral_outcrop_crystal.png", mineral_outcrop_crystal_rows, mineral_outcrop_crystal_palette),
]

for fname, rows, palette in assets:
    write_png(fname, rows, palette)
    print(f"Wrote {os.path.join(TEX_DIR, fname)}")
EOF

cat <<'EOF' > "$MOD_DIR/hydro_vent.json"
{
  "textures": {
    "chimney": "qitbcommand:block/hydro_vent_chimney",
    "cap": "qitbcommand:block/hydro_vent_cap",
    "core": "qitbcommand:block/hydro_vent_core",
    "particle": "qitbcommand:block/hydro_vent_chimney"
  },
  "elements": [
    {
      "name": "base_mound_lower",
      "from": [3, 0, 3],
      "to": [13, 1.5, 13],
      "faces": {
        "north": { "uv": [3, 14, 13, 16], "texture": "#cap" },
        "east":  { "uv": [3, 14, 13, 16], "texture": "#cap" },
        "south": { "uv": [3, 14, 13, 16], "texture": "#cap" },
        "west":  { "uv": [3, 14, 13, 16], "texture": "#cap" },
        "up":    { "uv": [3, 3, 13, 13],  "texture": "#cap" },
        "down":  { "uv": [3, 3, 13, 13],  "texture": "#cap", "cullface": "down" }
      }
    },
    {
      "name": "base_mound_upper",
      "from": [4, 1.5, 4],
      "to": [12, 3, 12],
      "faces": {
        "north": { "uv": [4, 12, 12, 14], "texture": "#cap" },
        "east":  { "uv": [4, 12, 12, 14], "texture": "#cap" },
        "south": { "uv": [4, 12, 12, 14], "texture": "#cap" },
        "west":  { "uv": [4, 12, 12, 14], "texture": "#cap" },
        "up":    { "uv": [4, 4, 12, 12],  "texture": "#cap" }
      }
    },
    {
      "name": "chimney_lower",
      "from": [5, 3, 5],
      "to": [11, 14, 11],
      "faces": {
        "north": { "uv": [5, 5, 11, 16], "texture": "#chimney" },
        "east":  { "uv": [5, 5, 11, 16], "texture": "#chimney" },
        "south": { "uv": [5, 5, 11, 16], "texture": "#chimney" },
        "west":  { "uv": [5, 5, 11, 16], "texture": "#chimney" },
        "up":    { "uv": [5, 5, 11, 11], "texture": "#cap" }
      }
    },
    {
      "name": "chimney_upper",
      "from": [5.5, 14, 5.5],
      "to": [10.5, 22, 10.5],
      "faces": {
        "north": { "uv": [5, 0, 10, 8],  "texture": "#chimney" },
        "east":  { "uv": [5, 0, 10, 8],  "texture": "#chimney" },
        "south": { "uv": [5, 0, 10, 8],  "texture": "#chimney" },
        "west":  { "uv": [5, 0, 10, 8],  "texture": "#chimney" }
      }
    },
    {
      "name": "flange_cap_body",
      "from": [4, 22, 4],
      "to": [12, 24.5, 12],
      "faces": {
        "north": { "uv": [4, 6, 12, 9],  "texture": "#cap" },
        "east":  { "uv": [4, 6, 12, 9],  "texture": "#cap" },
        "south": { "uv": [4, 6, 12, 9],  "texture": "#cap" },
        "west":  { "uv": [4, 6, 12, 9],  "texture": "#cap" },
        "up":    { "uv": [4, 4, 12, 12], "texture": "#cap" },
        "down":  { "uv": [4, 4, 12, 12], "texture": "#cap" }
      }
    },
    {
      "name": "flange_cap_shoulder_n",
      "from": [4, 24.5, 4],
      "to": [12, 25, 6.5],
      "faces": {
        "north": { "uv": [4, 5, 12, 6],  "texture": "#cap" },
        "east":  { "uv": [4, 5, 7, 6],   "texture": "#cap" },
        "south": { "uv": [4, 5, 12, 6],  "texture": "#cap" },
        "west":  { "uv": [4, 5, 7, 6],   "texture": "#cap" },
        "up":    { "uv": [4, 4, 12, 7],  "texture": "#cap" }
      }
    },
    {
      "name": "flange_cap_shoulder_s",
      "from": [4, 24.5, 9.5],
      "to": [12, 25, 12],
      "faces": {
        "north": { "uv": [4, 5, 12, 6],  "texture": "#cap" },
        "east":  { "uv": [9, 5, 12, 6],  "texture": "#cap" },
        "south": { "uv": [4, 5, 12, 6],  "texture": "#cap" },
        "west":  { "uv": [9, 5, 12, 6],  "texture": "#cap" },
        "up":    { "uv": [4, 9, 12, 12], "texture": "#cap" }
      }
    },
    {
      "name": "flange_cap_shoulder_w",
      "from": [4, 24.5, 6.5],
      "to": [6.5, 25, 9.5],
      "faces": {
        "west":  { "uv": [6, 5, 9, 6], "texture": "#cap" },
        "east":  { "uv": [6, 5, 9, 6], "texture": "#cap" },
        "up":    { "uv": [4, 6, 7, 9], "texture": "#cap" }
      }
    },
    {
      "name": "flange_cap_shoulder_e",
      "from": [9.5, 24.5, 6.5],
      "to": [12, 25, 9.5],
      "faces": {
        "west":  { "uv": [6, 5, 9, 6],  "texture": "#cap" },
        "east":  { "uv": [6, 5, 9, 6],  "texture": "#cap" },
        "up":    { "uv": [9, 6, 12, 9], "texture": "#cap" }
      }
    },
    {
      "name": "vent_throat_core",
      "from": [6.5, 24.5, 6.5],
      "to": [9.5, 24.8, 9.5],
      "faces": {
        "up": { "uv": [2, 2, 14, 14], "texture": "#core" }
      }
    },
    {
      "name": "rim_lip_n",
      "from": [5.5, 25, 5.5],
      "to": [10.5, 26, 6.5],
      "faces": {
        "north": { "uv": [5, 0, 10, 1], "texture": "#cap" },
        "east":  { "uv": [5, 0, 6, 1],  "texture": "#cap" },
        "south": { "uv": [5, 0, 10, 1], "texture": "#cap" },
        "west":  { "uv": [5, 0, 6, 1],  "texture": "#cap" },
        "up":    { "uv": [5, 5, 10, 6], "texture": "#cap" }
      }
    },
    {
      "name": "rim_lip_s",
      "from": [5.5, 25, 9.5],
      "to": [10.5, 26, 10.5],
      "faces": {
        "north": { "uv": [5, 0, 10, 1],  "texture": "#cap" },
        "east":  { "uv": [9, 0, 10, 1],  "texture": "#cap" },
        "south": { "uv": [5, 0, 10, 1],  "texture": "#cap" },
        "west":  { "uv": [9, 0, 10, 1],  "texture": "#cap" },
        "up":    { "uv": [5, 9, 10, 10], "texture": "#cap" }
      }
    },
    {
      "name": "rim_lip_w",
      "from": [5.5, 25, 6.5],
      "to": [6.5, 26, 9.5],
      "faces": {
        "west": { "uv": [6, 0, 9, 1], "texture": "#cap" },
        "east": { "uv": [6, 0, 9, 1], "texture": "#cap" },
        "up":   { "uv": [5, 6, 6, 9], "texture": "#cap" }
      }
    },
    {
      "name": "rim_lip_e",
      "from": [9.5, 25, 6.5],
      "to": [10.5, 26, 9.5],
      "faces": {
        "west": { "uv": [6, 0, 9, 1],  "texture": "#cap" },
        "east": { "uv": [6, 0, 9, 1],  "texture": "#cap" },
        "up":   { "uv": [9, 6, 10, 9], "texture": "#cap" }
      }
    }
  ],
  "display": {
    "thirdperson_righthand": {
      "rotation": [65, 45, 0],
      "translation": [0, 2, 1],
      "scale": [0.35, 0.35, 0.35]
    },
    "thirdperson_lefthand": {
      "rotation": [65, 45, 0],
      "translation": [0, 2, 1],
      "scale": [0.35, 0.35, 0.35]
    },
    "firstperson_righthand": {
      "rotation": [0, 45, 0],
      "translation": [0, 1, 0],
      "scale": [0.38, 0.38, 0.38]
    },
    "firstperson_lefthand": {
      "rotation": [0, 225, 0],
      "translation": [0, 1, 0],
      "scale": [0.38, 0.38, 0.38]
    },
    "gui": {
      "rotation": [28, 225, 0],
      "translation": [0, -2, 0],
      "scale": [0.55, 0.55, 0.55]
    },
    "ground": {
      "rotation": [0, 0, 0],
      "translation": [0, 2, 0],
      "scale": [0.3, 0.3, 0.3]
    },
    "fixed": {
      "rotation": [0, 0, 0],
      "translation": [0, -2, 0],
      "scale": [0.45, 0.45, 0.45]
    }
  }
}
EOF

cat <<'EOF' > "$MOD_DIR/mineral_outcrop.json"
{
  "textures": {
    "slab": "qitbcommand:block/mineral_outcrop_slab",
    "ore": "qitbcommand:block/mineral_outcrop_ore",
    "crystal": "qitbcommand:block/mineral_outcrop_crystal",
    "particle": "qitbcommand:block/mineral_outcrop_slab"
  },
  "elements": [
    {
      "name": "slab_base",
      "from": [1, 0, 1],
      "to": [15, 5, 15],
      "faces": {
        "north": { "uv": [1, 11, 15, 16], "texture": "#slab" },
        "east":  { "uv": [1, 11, 15, 16], "texture": "#slab" },
        "south": { "uv": [1, 11, 15, 16], "texture": "#slab" },
        "west":  { "uv": [1, 11, 15, 16], "texture": "#slab" },
        "up":    { "uv": [1, 1, 15, 15],  "texture": "#slab" },
        "down":  { "uv": [1, 1, 15, 15],  "texture": "#slab", "cullface": "down" }
      }
    },
    {
      "name": "slab_ledge",
      "from": [2, 5, 2],
      "to": [12, 7, 13],
      "faces": {
        "north": { "uv": [2, 8, 12, 10], "texture": "#slab" },
        "east":  { "uv": [2, 8, 13, 10], "texture": "#slab" },
        "south": { "uv": [2, 8, 12, 10], "texture": "#slab" },
        "west":  { "uv": [2, 8, 13, 10], "texture": "#slab" },
        "up":    { "uv": [2, 2, 12, 13], "texture": "#slab" }
      }
    },
    {
      "name": "ore_nodule_a",
      "from": [3, 7, 3.5],
      "to": [5.5, 9, 6],
      "faces": {
        "north": { "uv": [1, 1, 6, 6],   "texture": "#ore" },
        "east":  { "uv": [6, 1, 11, 6],  "texture": "#ore" },
        "south": { "uv": [2, 6, 7, 11],  "texture": "#ore" },
        "west":  { "uv": [8, 6, 13, 11], "texture": "#ore" },
        "up":    { "uv": [1, 8, 6, 13],  "texture": "#ore" }
      }
    },
    {
      "name": "ore_nodule_b",
      "from": [9, 7, 9],
      "to": [11.5, 8.8, 11.5],
      "faces": {
        "north": { "uv": [2, 2, 8, 7],   "texture": "#ore" },
        "east":  { "uv": [5, 5, 11, 10], "texture": "#ore" },
        "south": { "uv": [8, 2, 14, 7],  "texture": "#ore" },
        "west":  { "uv": [1, 9, 7, 14],  "texture": "#ore" },
        "up":    { "uv": [4, 4, 10, 10], "texture": "#ore" }
      }
    },
    {
      "name": "ore_nodule_c",
      "from": [12, 5, 4],
      "to": [14.5, 7.2, 6.5],
      "faces": {
        "north": { "uv": [0, 3, 6, 9],   "texture": "#ore" },
        "east":  { "uv": [6, 3, 12, 9],  "texture": "#ore" },
        "south": { "uv": [3, 8, 9, 14],  "texture": "#ore" },
        "west":  { "uv": [9, 8, 15, 14], "texture": "#ore" },
        "up":    { "uv": [2, 2, 8, 8],   "texture": "#ore" }
      }
    },
    {
      "name": "ore_nodule_d",
      "from": [4, 7, 10],
      "to": [6.2, 8.5, 12.2],
      "faces": {
        "north": { "uv": [4, 1, 9, 5],   "texture": "#ore" },
        "east":  { "uv": [7, 4, 12, 8],  "texture": "#ore" },
        "south": { "uv": [1, 7, 6, 11],  "texture": "#ore" },
        "west":  { "uv": [9, 1, 14, 5],  "texture": "#ore" },
        "up":    { "uv": [5, 5, 10, 10], "texture": "#ore" }
      }
    },
    {
      "name": "crystal_spire_main",
      "from": [6.5, 6.5, 6],
      "to": [8.5, 14, 8],
      "rotation": { "origin": [7.5, 6.5, 7], "axis": "z", "angle": -22.5 },
      "faces": {
        "north": { "uv": [2, 0, 14, 16], "texture": "#crystal" },
        "east":  { "uv": [2, 0, 14, 16], "texture": "#crystal" },
        "south": { "uv": [2, 0, 14, 16], "texture": "#crystal" },
        "west":  { "uv": [2, 0, 14, 16], "texture": "#crystal" },
        "up":    { "uv": [2, 2, 10, 10], "texture": "#crystal" }
      }
    },
    {
      "name": "crystal_spire_east",
      "from": [12.3, 4.8, 10],
      "to": [14.0, 11.2, 11.7],
      "rotation": { "origin": [13.15, 4.8, 10.85], "axis": "x", "angle": 22.5 },
      "faces": {
        "north": { "uv": [2, 1, 14, 15], "texture": "#crystal" },
        "east":  { "uv": [2, 1, 14, 15], "texture": "#crystal" },
        "south": { "uv": [2, 1, 14, 15], "texture": "#crystal" },
        "west":  { "uv": [2, 1, 14, 15], "texture": "#crystal" },
        "up":    { "uv": [2, 2, 10, 10], "texture": "#crystal" }
      }
    },
    {
      "name": "crystal_spire_west",
      "from": [4.2, 6.6, 4.2],
      "to": [5.7, 11.8, 5.7],
      "rotation": { "origin": [4.95, 6.6, 4.95], "axis": "z", "angle": 22.5 },
      "faces": {
        "north": { "uv": [2, 1, 14, 15], "texture": "#crystal" },
        "east":  { "uv": [2, 1, 14, 15], "texture": "#crystal" },
        "south": { "uv": [2, 1, 14, 15], "texture": "#crystal" },
        "west":  { "uv": [2, 1, 14, 15], "texture": "#crystal" },
        "up":    { "uv": [2, 2, 10, 10], "texture": "#crystal" }
      }
    }
  ],
  "display": {
    "thirdperson_righthand": {
      "rotation": [75, 45, 0],
      "translation": [0, 2.5, 0],
      "scale": [0.375, 0.375, 0.375]
    },
    "thirdperson_lefthand": {
      "rotation": [75, 45, 0],
      "translation": [0, 2.5, 0],
      "scale": [0.375, 0.375, 0.375]
    },
    "firstperson_righthand": {
      "rotation": [0, 45, 0],
      "translation": [0, 1, 0],
      "scale": [0.45, 0.45, 0.45]
    },
    "firstperson_lefthand": {
      "rotation": [0, 225, 0],
      "translation": [0, 1, 0],
      "scale": [0.45, 0.45, 0.45]
    },
    "gui": {
      "rotation": [30, 225, 0],
      "translation": [0, 1, 0],
      "scale": [0.7, 0.7, 0.7]
    },
    "ground": {
      "rotation": [0, 0, 0],
      "translation": [0, 3, 0],
      "scale": [0.35, 0.35, 0.35]
    },
    "fixed": {
      "rotation": [0, 0, 0],
      "translation": [0, 1, 0],
      "scale": [0.55, 0.55, 0.55]
    }
  }
}
EOF

cat <<'EOF' > "$JAVA_DIR/HydroVentBlock.java"
package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Random;

public class HydroVentBlock extends Block {
    private static final Random RNG = new Random();
    private static final int MAX_PLUME_HEIGHT = 16;

    public HydroVentBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(2.5f, 6.0f)
                .sound(SoundType.BASALT)
                .lightLevel(s -> 12)
                .noOcclusion());
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.isClientSide) return;

        BlockPos mouthPos = pos.above();
        FluidState mouthFluid = level.getFluidState(mouthPos);
        BlockState mouthState = level.getBlockState(mouthPos);
        if (!mouthFluid.is(FluidTags.WATER) || !mouthState.getCollisionShape(level, mouthPos).isEmpty()) {
            return;
        }

        double mouthY = pos.getY() + 1.65;
        int openWaterBlocks = 0;
        for (int dy = 1; dy <= MAX_PLUME_HEIGHT; dy++) {
            BlockPos checkPos = pos.above(dy);
            FluidState fs = level.getFluidState(checkPos);
            BlockState bs = level.getBlockState(checkPos);
            if (!fs.is(FluidTags.WATER) || !bs.getCollisionShape(level, checkPos).isEmpty()) {
                break;
            }
            openWaterBlocks++;
        }

        double waterCeilingY = pos.getY() + 1.0 + openWaterBlocks;
        double maxSpawnY = waterCeilingY - 0.35;
        if (maxSpawnY <= mouthY - 0.1) {
            return;
        }

        double availableHeight = Math.max(0.0, waterCeilingY - mouthY);
        double scaledVelY = Math.min(0.06, Math.max(0.015, availableHeight * 0.008));

        double cx = pos.getX() + 0.5;
        double cz = pos.getZ() + 0.5;

        // Primary puff from the recessed chimney mouth
        double ox = (random.nextDouble() - 0.5) * 0.16;
        double oz = (random.nextDouble() - 0.5) * 0.16;
        level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, cx + ox, mouthY, cz + oz, 0.0, scaledVelY, 0.0);

        // Additional submerged plume puffs strictly beneath the water surface / ceiling
        int extraPuffs = Math.min(3, Math.max(1, openWaterBlocks / 3));
        for (int i = 0; i < extraPuffs; i++) {
            double t = random.nextDouble();
            double py = mouthY + t * (maxSpawnY - mouthY);
            if (py >= maxSpawnY) continue;

            double spread = 0.12 + t * 0.25;
            double px = cx + (random.nextDouble() - 0.5) * spread;
            double pz = cz + (random.nextDouble() - 0.5) * spread;
            double remaining = Math.max(0.0, maxSpawnY - py);
            double puffVelY = Math.min(0.045, Math.max(0.01, remaining * 0.008));

            level.addParticle(
                    random.nextBoolean() ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.LARGE_SMOKE,
                    px, py, pz,
                    0.0, puffVelY, 0.0
            );
        }
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!entity.isSteppingCarefully() && entity instanceof LivingEntity le) {
            le.hurt(level.damageSources().hotFloor(), 1.0f);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            sl.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 1.1f);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 16, 0.35, 0.5, 0.35, 0.04);
            sl.destroyBlock(pos, false);

            sp.giveExperiencePoints(25);
            give(sp, new ItemStack(Items.COAL, 4 + RNG.nextInt(5)));
            give(sp, new ItemStack(Items.GUNPOWDER, 2 + RNG.nextInt(4)));
            give(sp, new ItemStack(Items.REDSTONE, 4 + RNG.nextInt(5)));

            int bonus = RNG.nextInt(100);
            if (bonus < 20) {
                give(sp, new ItemStack(Items.MAGMA_CREAM, 1 + RNG.nextInt(2)));
            } else if (bonus < 45) {
                give(sp, new ItemStack(Items.QUARTZ, 3 + RNG.nextInt(4)));
            } else if (bonus < 55) {
                give(sp, new ItemStack(Items.OBSIDIAN, 1 + RNG.nextInt(2)));
            }
            sp.displayClientMessage(Component.literal("§6[Thermal Vent] §fHarvested deep-sea minerals!"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void give(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) sp.drop(stack, false);
    }
}
EOF

cat <<'EOF' > "$JAVA_DIR/MineralOutcropBlock.java"
package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Random;

public class MineralOutcropBlock extends Block {
    private static final Random RNG = new Random();
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 7.0, 15.0);

    public MineralOutcropBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(1.5f, 3.0f)
                .sound(SoundType.STONE)
                .lightLevel(s -> 5)
                .noOcclusion());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            sl.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.0f, 1.0f);
            sl.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 14, 0.35, 0.35, 0.35, 0.05);
            sl.destroyBlock(pos, false);

            sp.giveExperiencePoints(12);
            int roll = RNG.nextInt(100);
            ItemStack drop;
            if (roll < 4) {
                drop = new ItemStack(Items.DIAMOND, 1);
            } else if (roll < 12) {
                drop = new ItemStack(Items.EMERALD, 1 + RNG.nextInt(2));
            } else if (roll < 32) {
                drop = new ItemStack(Items.RAW_GOLD, 2 + RNG.nextInt(3));
            } else if (roll < 60) {
                drop = new ItemStack(Items.RAW_IRON, 3 + RNG.nextInt(4));
            } else if (roll < 82) {
                drop = new ItemStack(Items.RAW_COPPER, 4 + RNG.nextInt(5));
            } else {
                drop = new ItemStack(Items.PRISMARINE_CRYSTALS, 2 + RNG.nextInt(4));
            }
            if (!sp.getInventory().add(drop)) sp.drop(drop, false);
            sp.displayClientMessage(Component.literal("§b[Outcrop] §fHarvested " + drop.getCount() + "x " + drop.getHoverName().getString()), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
EOF

# Validate all 6 PNG headers are strictly 16x16 RGBA
python3 - <<'EOF'
import os
import struct

TEX_DIR = "src/main/resources/assets/qitbcommand/textures/block"
expected_pngs = [
    "hydro_vent_chimney.png",
    "hydro_vent_cap.png",
    "hydro_vent_core.png",
    "mineral_outcrop_slab.png",
    "mineral_outcrop_ore.png",
    "mineral_outcrop_crystal.png",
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

# Validate both JSON files with python3 -m json.tool and check bounds/UVs/rotations
for f in \
  "$MOD_DIR/hydro_vent.json" \
  "$MOD_DIR/mineral_outcrop.json"; do
  python3 -m json.tool "$f" > /dev/null
  echo "OK JSON: $f"
done

python3 - <<'EOF'
import json

allowed_angles = {-45, -22.5, 0, 22.5, 45}
for name in ("hydro_vent", "mineral_outcrop"):
    path = f"src/main/resources/assets/qitbcommand/models/block/{name}.json"
    with open(path, "r", encoding="utf-8") as f:
        model = json.load(f)
    seen = set()
    for el in model["elements"]:
        fr, to = el["from"], el["to"]
        assert all(-16 <= v <= 32 for v in fr + to), f"{name}/{el['name']}: out of -16..32 bounds"
        assert all(a < b for a, b in zip(fr, to)), f"{name}/{el['name']}: from must be < to"
        box = (tuple(fr), tuple(to))
        assert box not in seen, f"{name}: duplicate bounding box {box}"
        seen.add(box)
        if "rotation" in el:
            rot = el["rotation"]
            assert rot["axis"] in {"x", "y", "z"}, f"{name}/{el['name']}: invalid axis"
            assert rot["angle"] in allowed_angles, f"{name}/{el['name']}: invalid angle"
        for face_name, face in el["faces"].items():
            uv = face["uv"]
            assert len(uv) == 4 and all(0 <= u <= 16 for u in uv), f"{name}/{el['name']}.{face_name}: bad uv"
    print(f"OK MODEL: {name}.json ({len(model['elements'])} elements)")
EOF

echo "hydro_vent and mineral_outcrop textures, 3D models, and Java classes updated and validated."
