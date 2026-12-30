#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# QitB Command — Script 22: Fix 4 compile errors in Script 21 (Rift Kraken)
#   1. Remove final override canBreatheUnderwater() & keep air full in tick()
#   2. EntityDataSerializers.INTEGER -> EntityDataSerializers.INT
#   3. BossEvent.BossBarStyle.PROGRESS -> BossEvent.BossBarOverlay.PROGRESS
#   4. Replace ENTITY_TYPES with the actual DeferredRegister field in ModEntities
# ==============================================================================

REPO_DIR="${1:-$HOME/IdeaProjects/Purpur-QitB}"
PKG_DIR="$REPO_DIR/src/main/java/com/qitb/qitbcommand"

if [[ ! -d "$PKG_DIR" ]]; then
  echo "ERROR: Could not find package directory at: $PKG_DIR"
  exit 1
fi

python3 - "$PKG_DIR" << 'PYEOF'
import os, re, sys

pkg_dir = sys.argv[1]

# 1. Fix RiftKrakenEntity.java
kr_path = os.path.join(pkg_dir, "entity/RiftKrakenEntity.java")
with open(kr_path, "r") as f:
    src = f.read()

src = src.replace("EntityDataSerializers.INTEGER", "EntityDataSerializers.INT")
src = src.replace("BossEvent.BossBarStyle.PROGRESS", "BossEvent.BossBarOverlay.PROGRESS")
src = re.sub(
    r'\n\s*@Override\s*\n\s*public boolean canBreatheUnderwater\(\)\s*\{\s*\n\s*return true;\s*\n\s*\}\s*\n',
    '\n',
    src
)
if "this.setAirSupply(this.getMaxAirSupply());" not in src:
    src = src.replace(
        "super.tick();",
        "super.tick();\n        this.setAirSupply(this.getMaxAirSupply());",
        1
    )
with open(kr_path, "w") as f:
    f.write(src)
print("  [ok] fixed RiftKrakenEntity.java")

# 2. Fix ModEntities.java DeferredRegister field name dynamically
me_path = os.path.join(pkg_dir, "ModEntities.java")
with open(me_path, "r") as f:
    me = f.read()

m = re.search(r'DeferredRegister<EntityType<\?>>\s+(\w+)\s*=', me)
if m:
    reg_name = m.group(1)
    if reg_name != "ENTITY_TYPES":
        me = me.replace("ENTITY_TYPES.register(\"rift_kraken\"", f"{reg_name}.register(\"rift_kraken\"")
        with open(me_path, "w") as f:
            f.write(me)
        print(f"  [ok] fixed ModEntities.java: ENTITY_TYPES -> {reg_name}")
    else:
        print("  [skip] ModEntities.java already uses ENTITY_TYPES")
else:
    print("  [warn] could not detect DeferredRegister<EntityType<?>> name in ModEntities.java")
PYEOF

echo "==> Running ./gradlew build..."
cd "$REPO_DIR"
./gradlew build
echo "==> Build succeeded!"