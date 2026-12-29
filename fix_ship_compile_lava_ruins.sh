#!/usr/bin/env bash
set -uo pipefail

PROJECT_DIR="."
if [[ ! -f "./gradlew" && -d "/home/quivee/IdeaProjects/Purpur-QitB" ]]; then
  PROJECT_DIR="/home/quivee/IdeaProjects/Purpur-QitB"
fi

cd "$PROJECT_DIR" || { echo "ERROR: Could not enter $PROJECT_DIR"; exit 1; }
echo "Using project directory: $(pwd)"

python3 - << 'PYEOF'
import json

# 1. Fix Vec3i compile error in SunkenRiftShipFeature.java
ship_path = "src/main/java/com/qitb/qitbcommand/worldgen/SunkenRiftShipFeature.java"
with open(ship_path, "r", encoding="utf-8") as f:
    ship = f.read()

if "import net.minecraft.core.Vec3i;" not in ship:
    ship = ship.replace(
        "import net.minecraft.core.QuartPos;",
        "import net.minecraft.core.QuartPos;\nimport net.minecraft.core.Vec3i;",
        1,
    )
ship = ship.replace(
    "BlockPos size = template.getSize(rotation);",
    "Vec3i size = template.getSize(rotation);",
)
with open(ship_path, "w", encoding="utf-8") as f:
    f.write(ship)
print("Fixed Vec3i type in SunkenRiftShipFeature.java")

# 2. Fix floating lava pools / magma boxes in DesolateRiftTrenchFeature.java
trench_path = "src/main/java/com/qitb/qitbcommand/worldgen/DesolateRiftTrenchFeature.java"
with open(trench_path, "r", encoding="utf-8") as f:
    trench = f.read()

if "Blocks.LAVA" not in trench:
    old = "|| state.is(Blocks.AMETHYST_BLOCK)"
    new = (
        "|| state.is(Blocks.AMETHYST_BLOCK)\n"
        "                || state.is(Blocks.LAVA)\n"
        "                || state.is(Blocks.MAGMA_BLOCK)\n"
        "                || state.is(Blocks.OBSIDIAN)\n"
        "                || state.is(Blocks.CRYING_OBSIDIAN)"
    )
    if old in trench:
        trench = trench.replace(old, new, 1)
        with open(trench_path, "w", encoding="utf-8") as f:
            f.write(trench)
        print("Added LAVA/MAGMA_BLOCK/OBSIDIAN to isVanillaTerrain() in DesolateRiftTrenchFeature.java")

# 3. Increase ruined house frequency (70% houses / 30% pillars)
ruins_path = "src/main/java/com/qitb/qitbcommand/worldgen/DesolateRiftRuinsFeature.java"
with open(ruins_path, "r", encoding="utf-8") as f:
    ruins = f.read()

if "random.nextFloat() < 0.55f" in ruins:
    ruins = ruins.replace("random.nextFloat() < 0.55f", "random.nextFloat() < 0.30f", 1)
    with open(ruins_path, "w", encoding="utf-8") as f:
        f.write(ruins)
    print("Updated DesolateRiftRuinsFeature.java: 70% destroyed houses / 30% pillars")

# 4. Increase overall ruin spawn rate (rarity_filter chance 6 -> 2)
placed_path = "src/main/resources/data/qitbcommand/worldgen/placed_feature/desolate_rift_ruins.json"
with open(placed_path, "r", encoding="utf-8") as f:
    placed = json.load(f)

for entry in placed.get("placement", []):
    if entry.get("type") == "minecraft:rarity_filter":
        entry["chance"] = 2

with open(placed_path, "w", encoding="utf-8") as f:
    json.dump(placed, f, indent=2)
    f.write("\n")
print("Updated desolate_rift_ruins.json: rarity_filter chance 6 -> 2 (3x more ruins)")
PYEOF

echo ""
echo "Running ./gradlew build ..."
./gradlew build
BUILD_STATUS=$?
echo ""
if [[ $BUILD_STATUS -eq 0 ]]; then
  echo "Build succeeded!"
else
  echo "Build failed with exit code $BUILD_STATUS."
fi
exit $BUILD_STATUS