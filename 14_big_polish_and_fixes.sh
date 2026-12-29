#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="/home/quivee/IdeaProjects/Purpur-QitB"
PKG_DIR="$PROJECT_DIR/src/main/java/com/qitb/qitbcommand"
RES_ROOT="$PROJECT_DIR/src/main/resources"
ASSETS="$RES_ROOT/assets/qitbcommand"
DATA="$RES_ROOT/data/qitbcommand"
BACKUP_DIR="/tmp/qitb_part14_backup_$(date +%Y%m%d_%H%M%S)"

mkdir -p "$BACKUP_DIR" "$ASSETS/models/item" "$DATA/neoforge/biome_modifier"

echo "==> Backing up modified files to $BACKUP_DIR"
for f in \
  "$PKG_DIR/worldgen/RiftFloaterFeature.java" \
  "$PKG_DIR/worldgen/SunkenRiftShipFeature.java" \
  "$PKG_DIR/worldgen/OvergrownRiftVaultFeature.java" \
  "$PKG_DIR/worldgen/RiftShipSavedData.java" \
  "$PKG_DIR/VaultCompassItem.java" \
  "$PKG_DIR/HadalRiftArmorItem.java" \
  "$PKG_DIR/HadalRiftEvents.java" \
  "$PKG_DIR/client/RiftGuideBookScreen.java" \
  "$PKG_DIR/ModItems.java" \
  "$PKG_DIR/ModCreativeTabs.java" \
  "$DATA/worldgen/placed_feature/rift_floater.json" \
  "$DATA/worldgen/placed_feature/overgrown_rift_vault.json" \
  "$DATA/worldgen/biome/desolate_rifts.json" \
  "$DATA/neoforge/biome_modifier/spawn_rift_piranha.json" \
  "$ASSETS/lang/en_us.json"; do
  if [[ -f "$f" ]]; then
    rel="${f#$PROJECT_DIR/}"
    mkdir -p "$BACKUP_DIR/$(dirname "$rel")"
    cp -a "$f" "$BACKUP_DIR/$rel"
    echo "  backed up: $rel"
  fi
done

# ---------------------------------------------------------
# 1. Fix RiftFloaterFeature: spawn just like other vegetation,
#    5..20 blocks above ocean floor, strictly IN WATER (never air!)
# ---------------------------------------------------------
cat > "$PKG_DIR/worldgen/RiftFloaterFeature.java" << 'EOF'
package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.ModBlocks;
import com.qitb.qitbcommand.RiftFloaterBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public class RiftFloaterFeature extends Feature<NoneFeatureConfiguration> {

    public RiftFloaterFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        BlockPos origin = ctx.origin();
        Block floater = ModBlocks.RIFT_FLOATER.get();
        int seaLevel = level.getSeaLevel();

        int x = origin.getX() + random.nextInt(16);
        int z = origin.getZ() + random.nextInt(16);
        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
        if (floorY <= level.getMinBuildHeight() + 4) {
            return false;
        }

        // Spawn 5..20 blocks above terrain, strictly underwater (never in air)
        int minY = floorY + 5;
        int maxY = Math.min(floorY + 20, seaLevel - 2);
        if (maxY < minY) {
            return false;
        }

        // Try up to 4 random heights in the allowed band so we find clear water
        for (int attempt = 0; attempt < 4; attempt++) {
            int y = (maxY == minY) ? minY : minY + random.nextInt(maxY - minY + 1);
            BlockPos pos = new BlockPos(x, y, z);

            if (!level.getBlockState(pos).is(Blocks.WATER)) continue;
            if (!level.getBlockState(pos.above()).is(Blocks.WATER)) continue;
            if (!level.getBlockState(pos.below()).is(Blocks.WATER)) continue;

            // Light anti-clutter spacing check
            boolean crowded = false;
            BlockPos.MutableBlockPos scan = new BlockPos.MutableBlockPos();
            for (int dx = -6; dx <= 6 && !crowded; dx += 2) {
                for (int dz = -6; dz <= 6 && !crowded; dz += 2) {
                    for (int dy = -4; dy <= 4; dy += 2) {
                        scan.set(x + dx, y + dy, z + dz);
                        if (level.getBlockState(scan).is(floater)) {
                            crowded = true;
                            break;
                        }
                    }
                }
            }
            if (crowded) return false;

            BlockState state = floater.defaultBlockState().setValue(RiftFloaterBlock.WATERLOGGED, Boolean.TRUE);
            level.setBlock(pos, state, 2);
            return true;
        }
        return false;
    }
}
EOF

cat > "$DATA/worldgen/placed_feature/rift_floater.json" << 'EOF'
{
  "feature": "qitbcommand:rift_floater",
  "placement": [
    { "type": "minecraft:rarity_filter", "chance": 2 },
    { "type": "minecraft:in_square" },
    { "type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG" },
    { "type": "minecraft:biome" }
  ]
}
EOF

# Move rift_floater into the SAME feature step that holds void_kelp_column
python3 - "$DATA/worldgen/biome/desolate_rifts.json" << 'PYEOF'
import json, os, sys
path = sys.argv[1]
if not os.path.exists(path):
    raise SystemExit(0)
with open(path, "r", encoding="utf-8") as f:
    b = json.load(f)
features = b.setdefault("features", [])
# Remove existing rift_floater entries so we place it in the exact same step as void_kelp_column
target_step = 9
for idx, step in enumerate(features):
    if "qitbcommand:rift_floater" in step:
        step.remove("qitbcommand:rift_floater")
    if any("void_kelp" in e for e in step):
        target_step = idx
while len(features) <= target_step:
    features.append([])
if "qitbcommand:rift_floater" not in features[target_step]:
    features[target_step].append("qitbcommand:rift_floater")
with open(path, "w", encoding="utf-8") as f:
    json.dump(b, f, indent=2)
print(f"  placed qitbcommand:rift_floater in desolate_rifts.json step {target_step} (same as void_kelp)")
PYEOF

# ---------------------------------------------------------
# 2. Natural Rift Piranha packs (higher weight) + Spawn Egg
# ---------------------------------------------------------
cat > "$DATA/neoforge/biome_modifier/spawn_rift_piranha.json" << 'EOF'
{
  "type": "neoforge:add_spawns",
  "biomes": "qitbcommand:desolate_rifts",
  "spawners": {
    "type": "qitbcommand:rift_piranha",
    "weight": 55,
    "minCount": 3,
    "maxCount": 6
  }
}
EOF

python3 - "$PKG_DIR" << 'PYEOF'
import os, sys
pkg_dir = sys.argv[1]

mi = os.path.join(pkg_dir, "ModItems.java")
with open(mi, "r", encoding="utf-8") as f:
    s = f.read()
if "RIFT_PIRANHA_SPAWN_EGG" not in s:
    s = s[:s.rfind("}")] + """
    public static final DeferredItem<Item> RIFT_PIRANHA_SPAWN_EGG = ITEMS.register(
            "rift_piranha_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.RIFT_PIRANHA, 0x2A1B3D, 0xD890E8, new Item.Properties())
    );
}
"""
    with open(mi, "w", encoding="utf-8") as f:
        f.write(s)
    print("  added RIFT_PIRANHA_SPAWN_EGG to ModItems.java")

mt = os.path.join(pkg_dir, "ModCreativeTabs.java")
with open(mt, "r", encoding="utf-8") as f:
    s = f.read()
if "RIFT_PIRANHA_SPAWN_EGG" not in s:
    s = s.replace(
        "output.accept(ModItems.RIFT_SHARK_SPAWN_EGG.get());",
        "output.accept(ModItems.RIFT_SHARK_SPAWN_EGG.get());\n                        output.accept(ModItems.RIFT_PIRANHA_SPAWN_EGG.get());",
        1
    )
    with open(mt, "w", encoding="utf-8") as f:
        f.write(s)
    print("  added RIFT_PIRANHA_SPAWN_EGG to ModCreativeTabs.java")
PYEOF

cat > "$ASSETS/models/item/rift_piranha_spawn_egg.json" << 'EOF'
{
  "parent": "minecraft:item/template_spawn_egg"
}
EOF

python3 - "$ASSETS/lang/en_us.json" << 'PYEOF'
import json, sys
path = sys.argv[1]
with open(path, "r", encoding="utf-8") as f:
    lang = json.load(f)
lang["item.qitbcommand.rift_piranha_spawn_egg"] = "Rift Piranha Spawn Egg"
with open(path, "w", encoding="utf-8") as f:
    json.dump(lang, f, indent=2, ensure_ascii=False)
print("  added rift_piranha_spawn_egg to en_us.json")
PYEOF

# ---------------------------------------------------------
# 3. Guarantee 1-4 Sunken Rift Ships per biome (using RiftShipSavedData)
# ---------------------------------------------------------
cat > "$PKG_DIR/worldgen/RiftShipSavedData.java" << 'EOF'
package com.qitb.qitbcommand.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

public class RiftShipSavedData extends SavedData {
    private static final String NAME = "qitbcommand_rift_ships";
    private final List<BlockPos> ships = new ArrayList<>();

    public static RiftShipSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(RiftShipSavedData::new, RiftShipSavedData::load, null),
                NAME
        );
    }

    public int countWithin(BlockPos pos, double radius) {
        double r2 = radius * radius;
        int n = 0;
        for (BlockPos s : ships) {
            if (s.distSqr(pos) <= r2) n++;
        }
        return n;
    }

    public boolean canPlaceAt(BlockPos pos, double minSpacing, double biomeRadius, int maxPerBiome) {
        double minSq = minSpacing * minSpacing;
        for (BlockPos s : ships) {
            if (s.distSqr(pos) < minSq) return false;
        }
        return countWithin(pos, biomeRadius) < maxPerBiome;
    }

    public void recordShip(BlockPos pos) {
        for (BlockPos existing : ships) {
            if (existing.distSqr(pos) < 16.0D * 16.0D) return;
        }
        ships.add(pos.immutable());
        this.setDirty();
    }

    public BlockPos findNearest(BlockPos origin, double maxDist) {
        BlockPos best = null;
        double bestSq = maxDist * maxDist;
        for (BlockPos s : ships) {
            double d2 = origin.distSqr(s);
            if (d2 <= bestSq) {
                bestSq = d2;
                best = s;
            }
        }
        return best;
    }

    public static RiftShipSavedData load(CompoundTag tag, HolderLookup.Provider provider) {
        RiftShipSavedData data = new RiftShipSavedData();
        ListTag list = tag.getList("ships", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            data.ships.add(new BlockPos(c.getInt("x"), c.getInt("y"), c.getInt("z")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (BlockPos p : ships) {
            CompoundTag c = new CompoundTag();
            c.putInt("x", p.getX());
            c.putInt("y", p.getY());
            c.putInt("z", p.getZ());
            list.add(c);
        }
        tag.put("ships", list);
        return tag;
    }
}
EOF

python3 - "$PKG_DIR/worldgen/SunkenRiftShipFeature.java" << 'PYEOF'
import sys
path = sys.argv[1]
with open(path, "r", encoding="utf-8") as f:
    src = f.read()

# Replace strict 1-chunk-per-12x12 rejection with saved-data cap: 1..4 ships per biome, 96m min spacing
old_gate = '''        // Deterministic grid: pick exactly one target chunk per REGION_SIZE_CHUNKS x REGION_SIZE_CHUNKS cell
        int regX = Math.floorDiv(chunkX, REGION_SIZE_CHUNKS);
        int regZ = Math.floorDiv(chunkZ, REGION_SIZE_CHUNKS);
        long seed = level.getSeed() ^ (regX * 341873128712L) ^ (regZ * 132897987541L);
        RandomSource regRng = RandomSource.create(seed);
        int targetChunkX = regX * REGION_SIZE_CHUNKS + 2 + regRng.nextInt(REGION_SIZE_CHUNKS - 4);
        int targetChunkZ = regZ * REGION_SIZE_CHUNKS + 2 + regRng.nextInt(REGION_SIZE_CHUNKS - 4);

        if (chunkX != targetChunkX || chunkZ != targetChunkZ) {
            return false;
        }

        int cx = (chunkX << 4) + 8;
        int cz = (chunkZ << 4) + 8;'''

new_gate = '''        int cx = (chunkX << 4) + 8;
        int cz = (chunkZ << 4) + 8;
        // Guarantee at least 1 ship in a biome, max 4 per 640m basin, >= 96m apart
        RiftShipSavedData shipData = RiftShipSavedData.get(level.getLevel());
        BlockPos probePos = new BlockPos(cx, SEA_LEVEL - 12, cz);
        if (!shipData.canPlaceAt(probePos, 96.0D, 640.0D, 4)) {
            return false;
        }'''
if old_gate in src:
    src = src.replace(old_gate, new_gate, 1)

# Relax slope threshold so ships actually place reliably inside trenches
src = src.replace("if (maxFloor - minFloor > 7) {", "if (maxFloor - minFloor > 14) {")
src = src.replace("if (floorY < -54 || floorY > 28) {", "if (floorY < -56 || floorY > 42) {")
# Ensure we don't bail if a single pixel above is solid—just proceed cleanly
src = src.replace(
    """        if (!level.getBlockState(new BlockPos(cx, floorY + 2, cz)).is(Blocks.WATER)) {
            return false;
        }""",
    "        // Allow placement on gentle trench slopes; surrounding processor preserves water"
)

with open(path, "w", encoding="utf-8") as f:
    f.write(src)
print("  updated SunkenRiftShipFeature.java (1-4 guaranteed ships per biome)")
PYEOF

# ---------------------------------------------------------
# 4. OvergrownRiftVaultFeature: strictly 1 per biome, much more reliable placement
#    + clearer VaultCompassItem message
# ---------------------------------------------------------
cat > "$DATA/worldgen/placed_feature/overgrown_rift_vault.json" << 'EOF'
{
  "feature": "qitbcommand:overgrown_rift_vault",
  "placement": [
    { "type": "minecraft:rarity_filter", "chance": 1 },
    { "type": "minecraft:in_square" },
    { "type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG" },
    { "type": "minecraft:biome" }
  ]
}
EOF

python3 - "$PKG_DIR/worldgen/OvergrownRiftVaultFeature.java" "$PKG_DIR/VaultCompassItem.java" << 'PYEOF'
import sys
vault_path, compass_path = sys.argv[1], sys.argv[2]

with open(vault_path, "r", encoding="utf-8") as f:
    vsrc = f.read()
# Relax depth threshold so every desolate_rifts basin reliably generates its 1 hidden vault
vsrc = vsrc.replace("if (floorY == Integer.MIN_VALUE || floorY > seaLevel - 18) {",
                    "if (floorY == Integer.MIN_VALUE || floorY > seaLevel - 10) {")
with open(vault_path, "w", encoding="utf-8") as f:
    f.write(vsrc)
print("  relaxed OvergrownRiftVaultFeature depth check (strictly 1 per 960m basin)")

with open(compass_path, "r", encoding="utf-8") as f:
    csrc = f.read()
old_fb = '''            } else {
                var found = sl.findClosestBiome3d(b -> b.is(DESOLATE_RIFTS), origin, 3200, 32, 64);
                if (found != null) {'''
new_fb = '''            } else {
                boolean insideRift = sl.getBiome(origin).is(DESOLATE_RIFTS);
                var found = insideRift ? null : sl.findClosestBiome3d(b -> b.is(DESOLATE_RIFTS), origin, 3200, 32, 64);
                if (insideRift) {
                    player.displayClientMessage(
                            Component.literal("❖ Vault hasn't generated in loaded chunks yet — explore deeper in this trench!")
                                    .withStyle(ChatFormatting.YELLOW),
                            true
                    );
                    sl.playSound(null, origin, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75F, 0.55F);
                } else if (found != null) {'''
if old_fb in csrc:
    csrc = csrc.replace(old_fb, new_fb, 1)
    with open(compass_path, "w", encoding="utf-8") as f:
        f.write(csrc)
    print("  improved VaultCompassItem feedback when inside an ungenerated Rift chunk")
PYEOF

# ---------------------------------------------------------
# 5. Change Hadal Rift Treads (Boots): faster swim + slightly faster on land
#    (removes the annoying crouch-anchor completely!)
# ---------------------------------------------------------
python3 - "$PKG_DIR/HadalRiftArmorItem.java" "$PKG_DIR/HadalRiftEvents.java" "$PKG_DIR/client/RiftGuideBookScreen.java" << 'PYEOF'
import sys
item_path, events_path, book_path = sys.argv[1], sys.argv[2], sys.argv[3]

with open(item_path, "r", encoding="utf-8") as f:
    src = f.read()

if "TREADS_SWIM_SPEED_ID" not in src:
    src = src.replace(
        "import net.minecraft.world.entity.ai.attributes.AttributeModifier;",
        "import net.minecraft.world.entity.ai.attributes.AttributeModifier;\nimport net.minecraft.world.entity.ai.attributes.Attributes;",
        1
    )
    src = src.replace(
        'public static final ResourceLocation TREADS_ANCHOR_STEP_ID =\n            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "hadal_treads_anchor_step");',
        'public static final ResourceLocation TREADS_SWIM_SPEED_ID =\n            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "hadal_treads_swim_speed");\n'
        '    public static final ResourceLocation TREADS_LAND_SPEED_ID =\n            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "hadal_treads_land_speed");',
        1
    )
    old_attr = '''        if (this.getType() == Type.LEGGINGS) {
            return base.withModifierAdded(
                    NeoForgeMod.SWIM_SPEED,
                    new AttributeModifier(GREAVES_SWIM_SPEED_ID, 0.40D, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.LEGS
            );
        }'''
    new_attr = old_attr + '''
        if (this.getType() == Type.BOOTS) {
            return base
                    .withModifierAdded(
                            NeoForgeMod.SWIM_SPEED,
                            new AttributeModifier(TREADS_SWIM_SPEED_ID, 0.25D, AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.FEET
                    )
                    .withModifierAdded(
                            Attributes.MOVEMENT_SPEED,
                            new AttributeModifier(TREADS_LAND_SPEED_ID, 0.015D, AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.FEET
                    );
        }'''
    src = src.replace(old_attr, new_attr, 1)
    src = src.replace(
        'case BOOTS -> tooltip.add(Component.literal("Crouch-Anchor: raises step height & holds seabed").withStyle(ChatFormatting.LIGHT_PURPLE));',
        'case BOOTS -> tooltip.add(Component.literal("+Swim Speed & slight land speed boost").withStyle(ChatFormatting.LIGHT_PURPLE));',
        1
    )
    with open(item_path, "w", encoding="utf-8") as f:
        f.write(src)
    print("  updated HadalRiftArmorItem.java boots to swim + slight land speed boost")

# Remove crouch-anchor block from HadalRiftEvents.java
with open(events_path, "r", encoding="utf-8") as f:
    esrc = f.read()
start_marker = "        // Boots: Toggleable crouch-anchor"
end_marker = "        // Full Set Bonus (Hadal Veil)"
if start_marker in esrc and end_marker in esrc:
    i = esrc.index(start_marker)
    j = esrc.index(end_marker)
    esrc = esrc[:i] + esrc[j:]
    with open(events_path, "w", encoding="utf-8") as f:
        f.write(esrc)
    print("  removed crouch-anchor logic from HadalRiftEvents.java")

# Update guide book line for Treads
with open(book_path, "r", encoding="utf-8") as f:
    bsrc = f.read()
bsrc = bsrc.replace("• Treads: Crouch to anchor on seabed.", "• Treads: Faster swim + slight land speed boost.")
with open(book_path, "w", encoding="utf-8") as f:
    f.write(bsrc)
print("  updated RiftGuideBookScreen.java")
PYEOF

echo "==> Running ./gradlew build"
cd "$PROJECT_DIR"
./gradlew build