#!/usr/bin/env bash
set -uo pipefail

PROJECT_DIR="."
if [[ ! -f "./gradlew" && -d "/home/quivee/IdeaProjects/Purpur-QitB" ]]; then
  PROJECT_DIR="/home/quivee/IdeaProjects/Purpur-QitB"
fi

cd "$PROJECT_DIR" || { echo "ERROR: Could not enter $PROJECT_DIR"; exit 1; }
echo "Using project directory: $(pwd)"

TS="$(date +%Y%m%d_%H%M%S)"
BACKUP_DIR="/tmp/qitb_riaftant_backup_$TS"
mkdir -p "$BACKUP_DIR"

for f in \
  "src/main/java/com/qitb/qitbcommand/worldgen/SunkenRiftShipFeature.java" \
  "src/main/java/com/qitb/qitbcommand/worldgen/DesolateRiftTrenchFeature.java" \
  "src/main/java/com/qitb/qitbcommand/ModItems.java" \
  "src/main/java/com/qitb/qitbcommand/ModCreativeTabs.java" \
  "src/main/resources/assets/qitbcommand/lang/en_us.json"
do
  if [[ -f "$f" ]]; then
    cp "$f" "$BACKUP_DIR/$(basename "$f")"
  fi
done
echo "Backups saved to: $BACKUP_DIR"

# ==========================================================
# 1. Ground SunkenRiftShipFeature on the LOWEST floor across its footprint
#    (keeps the exact ship block palette untouched!)
# ==========================================================
python3 - << 'PYEOF'
path = "src/main/java/com/qitb/qitbcommand/worldgen/SunkenRiftShipFeature.java"
with open(path, "r", encoding="utf-8") as f:
    src = f.read()

old_origin = """        Rotation rotation = Rotation.getRandom(random);
        BlockPos size = template.getSize(rotation);
        BlockPos placeOrigin = new BlockPos(cx - size.getX() / 2, floorY - 1, cz - size.getZ() / 2);"""
old_origin_vec = """        Rotation rotation = Rotation.getRandom(random);
        Vec3i size = template.getSize(rotation);
        BlockPos placeOrigin = new BlockPos(cx - size.getX() / 2, floorY - 1, cz - size.getZ() / 2);"""
new_origin = """        Rotation rotation = Rotation.getRandom(random);
        Vec3i size = template.getSize(rotation);
        int originX = cx - size.getX() / 2;
        int originZ = cz - size.getZ() / 2;

        // Sample center + 4 corners of the footprint and anchor to the lowest solid floor
        // so the hull sits firmly on the seabed instead of hanging/floating over a trench drop.
        int minFloor = floorY;
        int[][] corners = {
                {cx, cz},
                {originX + 1, originZ + 1},
                {originX + size.getX() - 2, originZ + 1},
                {originX + 1, originZ + size.getZ() - 2},
                {originX + size.getX() - 2, originZ + size.getZ() - 2}
        };
        for (int[] c : corners) {
            int fy = findSolidFloor(level, c[0], c[1], riftStone, riftMoss, riftSlate, riftGrass);
            if (fy < -56) {
                return false; // Avoid placing over a bottomless void shaft
            }
            if (fy < minFloor) {
                minFloor = fy;
            }
        }
        floorY = minFloor;
        BlockPos placeOrigin = new BlockPos(originX, floorY - 1, originZ);"""

if old_origin_vec in src:
    src = src.replace(old_origin_vec, new_origin, 1)
    # Also remove duplicate earlier floorY lookup check so we use the grounded floorY cleanly
    print("Grounded SunkenRiftShipFeature across its full footprint (center + 4 corners)!")
elif old_origin in src:
    src = src.replace(old_origin, new_origin, 1)
    print("Grounded SunkenRiftShipFeature across its full footprint!")
else:
    # Try flexible replacement if whitespace differed
    import re
    pat = re.compile(r'Rotation rotation = Rotation\.getRandom\(random\);\s*Vec3i size = template\.getSize\(rotation\);\s*BlockPos placeOrigin = new BlockPos\([^;]+;\s*')
    if pat.search(src):
        src = pat.sub(new_origin + "\n", src, count=1)
        print("Grounded SunkenRiftShipFeature (regex match)!")
    else:
        print("WARNING: Could not locate placeOrigin line in SunkenRiftShipFeature.java")

with open(path, "w", encoding="utf-8") as f:
    f.write(src)
PYEOF

# ==========================================================
# 2. Unconditional full-column air-pocket sweep at the end of DesolateRiftTrenchFeature
# ==========================================================
python3 - << 'PYEOF'
path = "src/main/java/com/qitb/qitbcommand/worldgen/DesolateRiftTrenchFeature.java"
with open(path, "r", encoding="utf-8") as f:
    src = f.read()

marker = "// ---------- Final pass: eliminate any remaining deep air pockets ----------"
if marker not in src:
    old_ret = "        return true;\n    }\n\n    private static float smoothstep"
    sweep = """        // ---------- Final pass: eliminate any remaining deep air pockets ----------
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int idx = lz * 16 + lx;
                if (blendArr[idx] <= 0.01f) continue;
                int wx = baseX + lx;
                int wz = baseZ + lz;
                int shaped = shapedArr[idx];
                boolean isShaft = shaftArr[idx];
                for (int y = -62; y <= SEA_LEVEL; y++) {
                    BlockPos p = new BlockPos(wx, y, wz);
                    if (level.getBlockState(p).isAir()) {
                        level.setBlock(p, (isShaft || y > shaped) ? waterState : slateState, BLOCK_FLAGS);
                    }
                }
            }
        }

        return true;
    }

    private static float smoothstep"""
    if old_ret in src:
        src = src.replace(old_ret, sweep, 1)
        with open(path, "w", encoding="utf-8") as f:
            f.write(src)
        print("Added final full-column air-pocket sweep to DesolateRiftTrenchFeature.java")
    else:
        print("WARNING: Could not find return anchor in DesolateRiftTrenchFeature.java")
else:
    print("Note: air-pocket sweep already present.")
PYEOF

# ==========================================================
# 3. Register Riaftant Ore item + creative tab + lang + model + texture
# ==========================================================
python3 - << 'PYEOF'
import json, math, os, struct, zlib

# ModItems.java
mi_path = "src/main/java/com/qitb/qitbcommand/ModItems.java"
with open(mi_path, "r", encoding="utf-8") as f:
    mi = f.read()

if '"riaftant_ore"' not in mi:
    anchor = "    public static final DeferredItem<BlockItem> RIFT_LANTERN_BULB"
    insert = """    public static final DeferredItem<Item> RIAFTANT_ORE = ITEMS.registerSimpleItem(
            "riaftant_ore", new Item.Properties()
    );

"""
    if anchor in mi:
        mi = mi.replace(anchor, insert + anchor, 1)
        with open(mi_path, "w", encoding="utf-8") as f:
            f.write(mi)
        print("Added RIAFTANT_ORE to ModItems.java")

# ModCreativeTabs.java
tab_path = "src/main/java/com/qitb/qitbcommand/ModCreativeTabs.java"
if os.path.exists(tab_path):
    with open(tab_path, "r", encoding="utf-8") as f:
        tab = f.read()
    if "RIAFTANT_ORE" not in tab:
        import re
        m = re.search(r'([ \t]*)([A-Za-z_][A-Za-z0-9_]*\.accept\(\s*ModItems\.RIFT_LANTERN_BULB\.get\(\)\s*\);)', tab)
        if not m:
            m = re.search(r'([ \t]*)([A-Za-z_][A-Za-z0-9_]*\.accept\(\s*ModItems\.RIFT_SALVAGE_CRATE\.get\(\)\s*\);)', tab)
        if m:
            indent = m.group(1)
            repl = m.group(2).replace("RIFT_LANTERN_BULB", "RIAFTANT_ORE").replace("RIFT_SALVAGE_CRATE", "RIAFTANT_ORE")
            tab = tab[:m.end()] + "\n" + indent + repl + tab[m.end():]
            with open(tab_path, "w", encoding="utf-8") as f:
                f.write(tab)
            print("Added RIAFTANT_ORE to ModCreativeTabs.java")

# en_us.json
lang_path = "src/main/resources/assets/qitbcommand/lang/en_us.json"
with open(lang_path, "r", encoding="utf-8") as f:
    lang = json.load(f)
lang["item.qitbcommand.riaftant_ore"] = "Riaftant Ore"
with open(lang_path, "w", encoding="utf-8") as f:
    json.dump(lang, f, indent=2)
    f.write("\n")
print("Added item.qitbcommand.riaftant_ore to en_us.json")

# Generate crystalline 16x16 riaftant_ore.png texture (transparent background)
def write_png_rgba(path, pixels):
    h, w = len(pixels), len(pixels[0])
    os.makedirs(os.path.dirname(path), exist_ok=True)
    def chunk(ctype, data):
        crc = zlib.crc32(ctype + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + ctype + data + struct.pack(">I", crc)
    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)

def hx(s):
    s = s.lstrip("#")
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), 255)

T = (0, 0, 0, 0)
O = hx("#231536")  # crisp dark mineral outline
D = hx("#43246b")  # deep violet rock facet
M = hx("#6b38a6")  # mid violet crystal
B = hx("#9d44cc")  # bright orchid facet
L = hx("#d890e8")  # lilac glow highlight
W = hx("#f5d6ff")  # specular core glint
S = hx("#423e50")  # tiny embedded rift-slate speck

art = [
    "................",
    "......OOO.......",
    ".....OLLMOO.....",
    "....OLWWLMBO....",
    "...OMWLBBBMDO...",
    "..OOBBMBBMMDSO..",
    "..OBLBMDDMDMSO..",
    "..OBBMDMMBBMDO..",
    "...OSDMMLWLBDO..",
    "...OMDMBLWLBMO..",
    "....OMDMBBBMO...",
    "....OODMMBBDO...",
    ".....OSDMDOO....",
    "......OOOO......",
    "................",
    "................",
]
cmap = {".": T, "O": O, "D": D, "M": M, "B": B, "L": L, "W": W, "S": S}
pixels = [[cmap[ch] for ch in row] for row in art]
write_png_rgba("src/main/resources/assets/qitbcommand/textures/item/riaftant_ore.png", pixels)
print("Generated src/main/resources/assets/qitbcommand/textures/item/riaftant_ore.png")
PYEOF

mkdir -p src/main/resources/assets/qitbcommand/models/item \
         src/main/resources/data/qitbcommand/loot_tables/blocks \
         src/main/resources/data/qitbcommand/loot_table/blocks

cat << 'EOF' > src/main/resources/assets/qitbcommand/models/item/riaftant_ore.json
{
  "parent": "minecraft:item/generated",
  "textures": {
    "layer0": "qitbcommand:item/riaftant_ore"
  }
}
EOF

# Update Rift Lantern Bulb loot table to drop 2-3 Riaftant Ore (write BOTH singular 1.21.1 and plural paths)
LOOT_JSON='{
  "type": "minecraft:block",
  "pools": [
    {
      "rolls": 1,
      "bonus_rolls": 0,
      "conditions": [
        {
          "condition": "minecraft:survives_explosion"
        }
      ],
      "entries": [
        {
          "type": "minecraft:item",
          "name": "qitbcommand:riaftant_ore",
          "functions": [
            {
              "function": "minecraft:set_count",
              "count": {
                "type": "minecraft:uniform",
                "min": 2,
                "max": 3
              }
            }
          ]
        }
      ]
    }
  ],
  "random_sequence": "qitbcommand:blocks/rift_lantern_bulb"
}'

echo "$LOOT_JSON" > src/main/resources/data/qitbcommand/loot_table/blocks/rift_lantern_bulb.json
echo "$LOOT_JSON" > src/main/resources/data/qitbcommand/loot_tables/blocks/rift_lantern_bulb.json
echo "Updated rift_lantern_bulb loot table to drop 2-3 qitbcommand:riaftant_ore"

echo ""
echo "Running ./gradlew build ..."
./gradlew build
BUILD_STATUS=$?
echo ""
if [[ $BUILD_STATUS -eq 0 ]]; then
  echo "Build succeeded! Backups saved to: $BACKUP_DIR"
else
  echo "Build failed with exit code $BUILD_STATUS. Backups saved to: $BACKUP_DIR"
fi
exit $BUILD_STATUS