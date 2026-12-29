#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="/home/quivee/IdeaProjects/Purpur-QitB"
ASSETS="$PROJECT_DIR/src/main/resources/assets/qitbcommand"
RECIPE_DIR="$PROJECT_DIR/src/main/resources/data/qitbcommand/recipe"
BACKUP_DIR="/tmp/qitb_moss_fins_recipes_backup_$(date +%Y%m%d_%H%M%S)"

mkdir -p "$BACKUP_DIR"

echo "==> Backing up files to $BACKUP_DIR"
for f in \
  "$ASSETS/textures/models/armor/hadal_rift_layer_1.png" \
  "$RECIPE_DIR/hadal_rift_shell.json" \
  "$RECIPE_DIR/hadal_rift_greaves.json"; do
  if [[ -f "$f" ]]; then
    rel="${f#$PROJECT_DIR/}"
    mkdir -p "$BACKUP_DIR/$(dirname "$rel")"
    cp -a "$f" "$BACKUP_DIR/$rel"
    echo "  backed up: $rel"
  fi
done

# ---------------------------------------------------------
# 1. Repaint fin UV region (48,0)-(64,14) on hadal_rift_layer_1.png
#    to look like organic moss-tendril fronds (slate-moss base + violet veins/tips)
# ---------------------------------------------------------
python3 - "$ASSETS/textures/models/armor/hadal_rift_layer_1.png" << 'PYEOF'
import struct, sys, zlib

path = sys.argv[1]

def read_png_rgba(p):
    with open(p, "rb") as f:
        data = f.read()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", "Not a PNG"
    pos = 8
    w = h = 0
    idat = bytearray()
    while pos < len(data):
        length = struct.unpack("!I", data[pos:pos+4])[0]
        ctype = data[pos+4:pos+8]
        chunk = data[pos+8:pos+8+length]
        pos += 12 + length
        if ctype == b"IHDR":
            w, h, bd, ct = struct.unpack("!IIBB", chunk[:10])
            assert bd == 8 and ct == 6, "Expected 8-bit RGBA PNG"
        elif ctype == b"IDAT":
            idat.extend(chunk)
        elif ctype == b"IEND":
            break
    raw = zlib.decompress(bytes(idat))
    stride = w * 4
    rows = []
    idx = 0
    for y in range(h):
        ftype = raw[idx]
        idx += 1
        row = bytearray(raw[idx:idx+stride])
        idx += stride
        if ftype == 1:  # Sub
            for i in range(4, stride):
                row[i] = (row[i] + row[i-4]) & 0xFF
        elif ftype == 2 and y > 0:  # Up
            prev = rows[y-1]
            for i in range(stride):
                row[i] = (row[i] + prev[i]) & 0xFF
        rows.append([(row[i], row[i+1], row[i+2], row[i+3]) for i in range(0, stride, 4)])
    return w, h, rows

def write_png(p, w, h, pixels):
    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))
    def chunk(tag, d):
        return struct.pack("!I", len(d)) + tag + d + struct.pack("!I", zlib.crc32(tag + d) & 0xFFFFFFFF)
    ihdr = struct.pack("!IIBBBBB", w, h, 8, 6, 0, 0, 0)
    out = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    with open(p, "wb") as f:
        f.write(out)

def hx(c, a=255):
    c = c.lstrip("#")
    return (int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), a)

T  = (0, 0, 0, 0)
M0 = hx("#363242")
M1 = hx("#383445")
M2 = hx("#423d50")
M3 = hx("#4b465a")
M4 = hx("#544f65")
V0 = hx("#3a205a")
V1 = hx("#4c2876")
V2 = hx("#5e3490")
V3 = hx("#8c44c0")
V4 = hx("#b040c8")
V5 = hx("#d890e8")
V6 = hx("#f0c8f8")

PAL = {'.':T, '0':M0, '1':M1, '2':M2, '3':M3, '4':M4, 'v':V0, 'u':V1, 'p':V2, 'm':V3, 'b':V4, 'l':V5, 'w':V6}

# 16x14 organic moss-tendril pattern mapped over UV (48,0)-(64,14)
motif = [
    "...l..w..l......",
    "..um.bmb.mu..l..",
    ".23p.2p2.p32.um.",
    ".12m..12..m21v..",
    ".0123.21.3210...",
    "..12m1212m21..b.",
    ".u2342121432u.l.",
    ".1212p3p21212...",
    ".012m1212m210...",
    "..1232121321....",
    ".1212p212p212...",
    ".012312123210...",
    "..0122122210....",
    "...00112100.....",
]

w, h, px = read_png_rgba(path)
for dy, line in enumerate(motif):
    for dx, ch in enumerate(line):
        px[dy][48 + dx] = PAL[ch]

write_png(path, w, h, px)
print("  repainted fin UV (48,0)-(64,14) with moss-tendril texture")
PYEOF

# ---------------------------------------------------------
# 2. Update Chestplate & Leggings recipes to include qitbcommand:rift_tendril
# ---------------------------------------------------------
cat > "$RECIPE_DIR/hadal_rift_shell.json" << 'EOF'
{
  "type": "minecraft:crafting_shaped",
  "pattern": [
    "T T",
    "RRR",
    "RTR"
  ],
  "key": {
    "R": { "item": "qitbcommand:riaftant_ore" },
    "T": { "item": "qitbcommand:rift_tendril" }
  },
  "result": { "id": "qitbcommand:hadal_rift_shell", "count": 1 }
}
EOF

cat > "$RECIPE_DIR/hadal_rift_greaves.json" << 'EOF'
{
  "type": "minecraft:crafting_shaped",
  "pattern": [
    "RTR",
    "R R",
    "T T"
  ],
  "key": {
    "R": { "item": "qitbcommand:riaftant_ore" },
    "T": { "item": "qitbcommand:rift_tendril" }
  },
  "result": { "id": "qitbcommand:hadal_rift_greaves", "count": 1 }
}
EOF

echo "  updated recipes: hadal_rift_shell.json & hadal_rift_greaves.json"

echo "==> Running ./gradlew build"
cd "$PROJECT_DIR"
./gradlew build