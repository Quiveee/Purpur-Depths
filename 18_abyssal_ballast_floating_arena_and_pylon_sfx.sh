#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# QitB Command — Script 18:
#   1. New block: Abyssal Ballast (abyssal_ballast)
#      - Inspired by Subnautica's Ancient Floater (electric cyan veined dome,
#        mottled violet-pink glowing core, 8 outward anchor tendrils)
#      - Waterloggable, light level 12, gentle upward buoyancy on contact/swim
#   2. Updated KrakenArenaFeature (Floating Island Boss Arena)
#      - Embraces the suspended underwater floating-island look from your test
#      - Sculpted rocky underside hull held aloft by clusters of Abyssal Ballast
#      - Replaces floating Rift Tendrils with floating Rift Floaters around the rim
#   3. AbyssalBallastAnchorFeature (worldgen pass in step 9 vegetal_decoration)
#      - Automatically latches Abyssal Ballast onto undersides of floating terrain
#        islands and floating Sunken Rift Ships (with 3+ blocks of water below)
#   4. 4 cohesive harmonic activation sound variants on TrenchPylonBlock
# ==============================================================================

REPO_DIR="${1:-$HOME/IdeaProjects/Purpur-QitB}"
PKG_DIR="$REPO_DIR/src/main/java/com/qitb/qitbcommand"
ASSETS="$REPO_DIR/src/main/resources/assets/qitbcommand"
DATA="$REPO_DIR/src/main/resources/data/qitbcommand"
BACKUP_DIR="/tmp/qitb_backup_18_$(date +%Y%m%d_%H%M%S)"

if [[ ! -d "$PKG_DIR" ]]; then
  echo "ERROR: Could not find package directory at: $PKG_DIR"
  echo "Usage: ./18_abyssal_ballast_floating_arena_and_pylon_sfx.sh [/path/to/Purpur-QitB]"
  exit 1
fi

echo "==> Backing up modified files to $BACKUP_DIR"
mkdir -p "$BACKUP_DIR" \
  "$PKG_DIR/worldgen" \
  "$ASSETS/blockstates" \
  "$ASSETS/models/block" \
  "$ASSETS/models/item" \
  "$ASSETS/textures/block" \
  "$DATA/worldgen/configured_feature" \
  "$DATA/worldgen/placed_feature" \
  "$DATA/loot_table/blocks" \
  "$DATA/loot_tables/blocks"

for f in \
  "$PKG_DIR/ModBlocks.java" \
  "$PKG_DIR/ModItems.java" \
  "$PKG_DIR/ModCreativeTabs.java" \
  "$PKG_DIR/TrenchPylonBlock.java" \
  "$PKG_DIR/worldgen/ModFeatures.java" \
  "$PKG_DIR/worldgen/KrakenArenaFeature.java" \
  "$ASSETS/lang/en_us.json" \
  "$DATA/worldgen/biome/desolate_rifts.json"; do
  if [[ -f "$f" ]]; then
    cp "$f" "$BACKUP_DIR/$(basename "$f")"
  fi
done

# ------------------------------------------------------------------------------
# 1. Pure-Python PNG textures for Abyssal Ballast (Subnautica Ancient Floater)
# ------------------------------------------------------------------------------
echo "==> Generating Abyssal Ballast textures (pure Python, no Pillow)..."
python3 - "$ASSETS" << 'PYEOF'
import math, os, struct, zlib, sys

assets = sys.argv[1]

def save_png(path, w, h, pixels):
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            raw.extend(pixels[y][x])
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)

def hx(c, a=255):
    c = c.lstrip("#")
    return (int(c[0:2], 16), int(c[2:4], 16), int(c[4:6], 16), a)

def hash2(x, y):
    n = (x * 374761393 + y * 668265263) & 0xffffffff
    n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
    return ((n ^ (n >> 16)) & 0xffff) / 65535.0

# 1A. Outer electric cyan veined membrane dome
C0 = hx("#084d6b")
C1 = hx("#0f7ba3")
C2 = hx("#1ab4dc")
C3 = hx("#4ee2ff")
C4 = hx("#aef8ff")

dome_px = [[C1 for _ in range(16)] for _ in range(16)]
for y in range(16):
    for x in range(16):
        dx = (x - 7.5) / 7.5
        dy = (y - 7.5) / 7.5
        r = math.sqrt(dx * dx + dy * dy)
        # Organic cracked/webbed membrane pattern
        vein = abs(math.sin((x + y * 0.6) * 0.9) + math.cos((x * 0.7 - y) * 1.1))
        n = hash2(x, y)
        if r > 0.95 or y in (0, 15):
            dome_px[y][x] = C0
        elif vein < 0.35:
            dome_px[y][x] = C3 if n > 0.3 else C4
        elif r < 0.45:
            dome_px[y][x] = C3 if n > 0.4 else C2
        elif n > 0.72:
            dome_px[y][x] = C2
        else:
            dome_px[y][x] = C1
save_png(os.path.join(assets, "textures/block/abyssal_ballast_dome.png"), 16, 16, dome_px)

# 1B. Mottled purple-violet cellular core (visible through translucent cyan dome!)
V0 = hx("#3d1f66")
V1 = hx("#63339e")
V2 = hx("#934fd1")
V3 = hx("#c783f0")
V4 = hx("#f0c2ff")

core_px = [[V1 for _ in range(16)] for _ in range(16)]
centers = [(4, 4), (11, 5), (6, 11), (12, 12), (8, 7), (3, 12), (12, 2)]
for y in range(16):
    for x in range(16):
        dists = sorted([math.hypot(x - cx, y - cy) for cx, cy in centers])
        d0, d1 = dists[0], dists[1]
        edge = d1 - d0
        if x in (0, 15) or y in (0, 15):
            core_px[y][x] = C1  # cyan membrane rim wrapping the purple core
        elif edge < 0.65:
            core_px[y][x] = C2  # faint cyan cellular seam
        elif d0 < 1.6:
            core_px[y][x] = V4 if (x + y) % 2 == 0 else V3
        elif d0 < 2.6:
            core_px[y][x] = V2
        else:
            core_px[y][x] = V1 if hash2(x, y) > 0.35 else V0
save_png(os.path.join(assets, "textures/block/abyssal_ballast_core.png"), 16, 16, core_px)

# 1C. Cyan-teal suction anchor tendrils
T0 = hx("#06384f")
T1 = hx("#0d6b8e")
T2 = hx("#1daed4")
T3 = hx("#62ecff")

tendril_px = [[T1 for _ in range(16)] for _ in range(16)]
for y in range(16):
    for x in range(16):
        if y < 3:
            tendril_px[y][x] = T0
        elif y > 12:
            tendril_px[y][x] = T3 if (x % 3 != 0) else T2
        elif (x + y) % 5 == 0:
            tendril_px[y][x] = T2
        elif x in (0, 15):
            tendril_px[y][x] = T0
        else:
            tendril_px[y][x] = T1
save_png(os.path.join(assets, "textures/block/abyssal_ballast_tendril.png"), 16, 16, tendril_px)

print("  wrote 3 Abyssal Ballast PNG textures cleanly")
PYEOF

# ------------------------------------------------------------------------------
# 2. AbyssalBallastBlock.java (waterloggable, strong glow, gentle lift buoyancy)
# ------------------------------------------------------------------------------
echo "==> Creating AbyssalBallastBlock.java..."
cat > "$PKG_DIR/AbyssalBallastBlock.java" << 'EOF'
package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Heavy-duty bioluminescent buoyancy organism inspired by Subnautica's Ancient Floater.
 * Holds up floating Desolate Rifts islands, the suspended Kraken Arena, and floating shipwrecks.
 */
public class AbyssalBallastBlock extends Block implements SimpleWaterloggedBlock {

    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 14.0D, 15.0D);

    public AbyssalBallastBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        FluidState fluid = ctx.getLevel().getFluidState(ctx.getClickedPos());
        return this.defaultBlockState().setValue(WATERLOGGED, fluid.getType() == Fluids.WATER);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        // Gentle buoyant rebound when swimming/stepping onto a ballast sac
        Vec3 v = entity.getDeltaMovement();
        if (v.y < 0.35D) {
            entity.setDeltaMovement(v.x, Math.max(v.y, 0.42D), v.z);
            entity.resetFallDistance();
        }
        super.stepOn(level, pos, state, entity);
    }
}
EOF

# ------------------------------------------------------------------------------
# 3. 3D Model (Ancient Floater dome + mottled purple core + 8 anchor tendrils)
# ------------------------------------------------------------------------------
echo "==> Writing Abyssal Ballast blockstate, 3D model, item model, loot table..."
cat > "$ASSETS/blockstates/abyssal_ballast.json" << 'EOF'
{
  "variants": {
    "": { "model": "qitbcommand:block/abyssal_ballast" }
  }
}
EOF

cat > "$ASSETS/models/block/abyssal_ballast.json" << 'EOF'
{
  "textures": {
    "particle": "qitbcommand:block/abyssal_ballast_dome",
    "dome": "qitbcommand:block/abyssal_ballast_dome",
    "core": "qitbcommand:block/abyssal_ballast_core",
    "tendril": "qitbcommand:block/abyssal_ballast_tendril"
  },
  "elements": [
    {
      "from": [2, 3, 2],
      "to": [14, 9, 14],
      "shade": false,
      "faces": {
        "north": {"texture": "#core", "neoforge_data": {"block_light": 12, "sky_light": 12}},
        "south": {"texture": "#core", "neoforge_data": {"block_light": 12, "sky_light": 12}},
        "east":  {"texture": "#core", "neoforge_data": {"block_light": 12, "sky_light": 12}},
        "west":  {"texture": "#core", "neoforge_data": {"block_light": 12, "sky_light": 12}},
        "up":    {"texture": "#core", "neoforge_data": {"block_light": 12, "sky_light": 12}},
        "down":  {"texture": "#dome", "neoforge_data": {"block_light": 10, "sky_light": 10}}
      }
    },
    {
      "from": [3, 9, 3],
      "to": [13, 12.5, 13],
      "shade": false,
      "faces": {
        "north": {"texture": "#dome", "neoforge_data": {"block_light": 12, "sky_light": 12}},
        "south": {"texture": "#dome", "neoforge_data": {"block_light": 12, "sky_light": 12}},
        "east":  {"texture": "#dome", "neoforge_data": {"block_light": 12, "sky_light": 12}},
        "west":  {"texture": "#dome", "neoforge_data": {"block_light": 12, "sky_light": 12}},
        "up":    {"texture": "#dome", "neoforge_data": {"block_light": 12, "sky_light": 12}},
        "down":  {"texture": "#dome"}
      }
    },
    {
      "from": [5, 12.5, 5],
      "to": [11, 14.5, 11],
      "shade": false,
      "faces": {
        "north": {"texture": "#dome", "neoforge_data": {"block_light": 13, "sky_light": 13}},
        "south": {"texture": "#dome", "neoforge_data": {"block_light": 13, "sky_light": 13}},
        "east":  {"texture": "#dome", "neoforge_data": {"block_light": 13, "sky_light": 13}},
        "west":  {"texture": "#dome", "neoforge_data": {"block_light": 13, "sky_light": 13}},
        "up":    {"texture": "#core", "neoforge_data": {"block_light": 14, "sky_light": 14}},
        "down":  {"texture": "#dome"}
      }
    },
    {
      "from": [1, 1, 1],
      "to": [15, 3, 15],
      "faces": {
        "north": {"texture": "#dome"},
        "south": {"texture": "#dome"},
        "east":  {"texture": "#dome"},
        "west":  {"texture": "#dome"},
        "up":    {"texture": "#dome"},
        "down":  {"texture": "#tendril"}
      }
    },
    { "from": [6.5, 0, -2], "to": [9.5, 2, 2], "faces": { "north":{"texture":"#tendril"}, "south":{"texture":"#tendril"}, "east":{"texture":"#tendril"}, "west":{"texture":"#tendril"}, "up":{"texture":"#tendril"}, "down":{"texture":"#tendril"} } },
    { "from": [6.5, 0, 14], "to": [9.5, 2, 18], "faces": { "north":{"texture":"#tendril"}, "south":{"texture":"#tendril"}, "east":{"texture":"#tendril"}, "west":{"texture":"#tendril"}, "up":{"texture":"#tendril"}, "down":{"texture":"#tendril"} } },
    { "from": [-2, 0, 6.5], "to": [2, 2, 9.5], "faces": { "north":{"texture":"#tendril"}, "south":{"texture":"#tendril"}, "east":{"texture":"#tendril"}, "west":{"texture":"#tendril"}, "up":{"texture":"#tendril"}, "down":{"texture":"#tendril"} } },
    { "from": [14, 0, 6.5], "to": [18, 2, 9.5], "faces": { "north":{"texture":"#tendril"}, "south":{"texture":"#tendril"}, "east":{"texture":"#tendril"}, "west":{"texture":"#tendril"}, "up":{"texture":"#tendril"}, "down":{"texture":"#tendril"} } },
    { "from": [-1, 0.5, -1], "to": [2.5, 2.5, 2.5], "faces": { "north":{"texture":"#tendril"}, "south":{"texture":"#tendril"}, "east":{"texture":"#tendril"}, "west":{"texture":"#tendril"}, "up":{"texture":"#tendril"}, "down":{"texture":"#tendril"} } },
    { "from": [13.5, 0.5, -1], "to": [17, 2.5, 2.5], "faces": { "north":{"texture":"#tendril"}, "south":{"texture":"#tendril"}, "east":{"texture":"#tendril"}, "west":{"texture":"#tendril"}, "up":{"texture":"#tendril"}, "down":{"texture":"#tendril"} } },
    { "from": [-1, 0.5, 13.5], "to": [2.5, 2.5, 17], "faces": { "north":{"texture":"#tendril"}, "south":{"texture":"#tendril"}, "east":{"texture":"#tendril"}, "west":{"texture":"#tendril"}, "up":{"texture":"#tendril"}, "down":{"texture":"#tendril"} } },
    { "from": [13.5, 0.5, 13.5], "to": [17, 2.5, 17], "faces": { "north":{"texture":"#tendril"}, "south":{"texture":"#tendril"}, "east":{"texture":"#tendril"}, "west":{"texture":"#tendril"}, "up":{"texture":"#tendril"}, "down":{"texture":"#tendril"} } }
  ]
}
EOF

cat > "$ASSETS/models/item/abyssal_ballast.json" << 'EOF'
{
  "parent": "qitbcommand:block/abyssal_ballast"
}
EOF

BALLAST_LOOT='{
  "type": "minecraft:block",
  "pools": [
    {
      "rolls": 1,
      "entries": [
        { "type": "minecraft:item", "name": "qitbcommand:abyssal_ballast" }
      ],
      "conditions": [
        { "condition": "minecraft:survives_explosion" }
      ]
    }
  ]
}'
echo "$BALLAST_LOOT" > "$DATA/loot_table/blocks/abyssal_ballast.json"
echo "$BALLAST_LOOT" > "$DATA/loot_tables/blocks/abyssal_ballast.json"

# ------------------------------------------------------------------------------
# 4. Update KrakenArenaFeature.java -> Floating Island Arena held up by
#    Abyssal Ballast clusters + floating Rift Floaters (NO floating tendrils)
# ------------------------------------------------------------------------------
echo "==> Updating KrakenArenaFeature.java (floating island + Abyssal Ballast + Rift Floaters)..."
cat > "$PKG_DIR/worldgen/KrakenArenaFeature.java" << 'EOF'
package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.AbyssalBallastBlock;
import com.qitb.qitbcommand.ModBlocks;
import com.qitb.qitbcommand.TrenchPylonBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Generates the Rift Kraken's suspended Floating Island Arena:
 *  - Sculpted tapered rocky hull hovering underwater with open abyss below
 *  - Held aloft by large glowing clusters of Abyssal Ballast (Subnautica Ancient Floater style)
 *  - Rim surrounded by floating Rift Floaters (no floating Rift Tendrils)
 *  - 4 dormant Trench Pylon pedestals + 6 weathered ruin pillars + center anchor ring
 */
public class KrakenArenaFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;
    private static final double INNER_RADIUS = 12.0D;
    private static final double RIM_OUTER_RADIUS = 16.5D;

    public KrakenArenaFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        int cx = origin.getX();
        int cz = origin.getZ();

        ResourceKey<Biome> targetKey = ResourceKey.create(Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "desolate_rifts"));
        BiomeSource biomeSource = ctx.chunkGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getLevel().getChunkSource().randomState().sampler();
        int qy = QuartPos.fromBlock(SEA_LEVEL);
        int[][] checks = {{0, 0}, {16, 0}, {-16, 0}, {0, 16}, {0, -16}};
        for (int[] off : checks) {
            if (!biomeSource.getNoiseBiome(
                    QuartPos.fromBlock(cx + off[0]),
                    qy,
                    QuartPos.fromBlock(cz + off[1]),
                    sampler).is(targetKey)) {
                return false;
            }
        }

        int sumY = 0;
        int samples = 0;
        for (int dx = -12; dx <= 12; dx += 6) {
            for (int dz = -12; dz <= 12; dz += 6) {
                sumY += level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, cx + dx, cz + dz);
                samples++;
            }
        }
        int avgFloor = sumY / Math.max(1, samples);

        // Position the floating arena clearly suspended underwater with open space beneath
        int arenaY = Math.max(24, Math.min(SEA_LEVEL - 14, avgFloor + 10));
        BlockPos center = new BlockPos(cx, arenaY, cz);

        ServerLevel serverLevel = level.getLevel();
        RiftKrakenArenaSavedData data = RiftKrakenArenaSavedData.get(serverLevel);
        if (!data.canPlaceAt(center)) {
            return false;
        }

        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState stone = ModBlocks.RIFT_STONE.get().defaultBlockState();
        BlockState slate = ModBlocks.RIFT_SLATE.get().defaultBlockState();
        BlockState moss = ModBlocks.RIFT_MOSS.get().defaultBlockState();
        BlockState bulb = ModBlocks.RIFT_LANTERN_BULB.get().defaultBlockState();
        BlockState ballast = ModBlocks.ABYSSAL_BALLAST.get().defaultBlockState()
                .setValue(AbyssalBallastBlock.WATERLOGGED, true);
        BlockState floater = ModBlocks.RIFT_FLOATER.get().defaultBlockState();
        if (floater.hasProperty(BlockStateProperties.WATERLOGGED)) {
            floater = floater.setValue(BlockStateProperties.WATERLOGGED, true);
        }
        BlockState pylonDormant = ModBlocks.TRENCH_PYLON.get().defaultBlockState()
                .setValue(TrenchPylonBlock.ACTIVE, false)
                .setValue(TrenchPylonBlock.WATERLOGGED, true);

        int scan = (int) Math.ceil(RIM_OUTER_RADIUS + 4);
        double phase = random.nextDouble() * Math.PI * 2.0D;

        for (int dx = -scan; dx <= scan; dx++) {
            for (int dz = -scan; dz <= scan; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                double angle = Math.atan2(dz, dx);
                double wobble = Math.sin(angle * 3.0D + phase) * 1.25D
                        + Math.cos(angle * 5.0D - phase * 0.7D) * 0.6D;
                double effDist = dist + wobble;

                int wx = cx + dx;
                int wz = cz + dz;

                if (effDist <= RIM_OUTER_RADIUS) {
                    // Clear space directly above the combat deck so it stays clean & readable
                    int clearTop = Math.min(SEA_LEVEL - 1, arenaY + 11);
                    for (int y = arenaY + 1; y <= clearTop; y++) {
                        BlockPos cp = new BlockPos(wx, y, wz);
                        if (!level.getBlockState(cp).isAir()) {
                            level.setBlock(cp, water, 2);
                        }
                    }

                    // Surface deck material
                    BlockState floorBlock;
                    if (Math.abs(dist - 3.2D) < 0.7D) {
                        floorBlock = (dx == 0 || dz == 0) ? bulb : slate;
                    } else if (dist < 2.2D) {
                        floorBlock = slate;
                    } else if (dist < 8.0D) {
                        floorBlock = random.nextFloat() < 0.68F ? slate : stone;
                    } else if (effDist <= INNER_RADIUS) {
                        float r = random.nextFloat();
                        floorBlock = r < 0.48F ? stone : (r < 0.78F ? moss : slate);
                    } else {
                        floorBlock = random.nextFloat() < 0.55F ? stone : moss;
                    }
                    level.setBlock(new BlockPos(wx, arenaY, wz), floorBlock, 2);

                    // Sculpted tapered rocky hull underneath the island
                    double norm = Math.min(1.0D, effDist / RIM_OUTER_RADIUS);
                    int depth = Math.max(1, (int) Math.round((1.0D - norm * norm) * 6.5D + (random.nextFloat() * 1.4D)));
                    for (int d = 1; d <= depth; d++) {
                        BlockPos hp = new BlockPos(wx, arenaY - d, wz);
                        level.setBlock(hp, (d <= 2) ? stone : slate, 2);
                    }

                    // Latch Abyssal Ballast underneath the hull belly & rim to hold it up
                    BlockPos under = new BlockPos(wx, arenaY - depth - 1, wz);
                    if (under.getY() > 8 && level.getBlockState(under).is(Blocks.WATER)) {
                        boolean bellyRing = (Math.abs(effDist - 5.0D) < 1.2D || Math.abs(effDist - 11.5D) < 1.3D);
                        boolean centerAnchor = (dist < 2.2D && random.nextFloat() < 0.45F);
                        if (centerAnchor || (bellyRing && random.nextFloat() < 0.30F)) {
                            level.setBlock(under, ballast, 2);
                        }
                    }
                } else if (effDist <= RIM_OUTER_RADIUS + 3.5D) {
                    // Scatter floating Rift Floaters around the outer island edge (strictly in water)
                    if (random.nextFloat() < 0.11F) {
                        int fy = arenaY + random.nextInt(5) - 2;
                        if (fy < SEA_LEVEL - 3) {
                            BlockPos fp = new BlockPos(wx, fy, wz);
                            if (level.getBlockState(fp).is(Blocks.WATER)) {
                                level.setBlock(fp, floater, 2);
                            }
                        }
                    }
                }
            }
        }

        // 4 raised dormant Trench Pylon pedestals on diagonal axes
        int[][] pylonOffsets = {{7, 7}, {7, -7}, {-7, 7}, {-7, -7}};
        for (int[] off : pylonOffsets) {
            BlockPos plinth = new BlockPos(cx + off[0], arenaY + 1, cz + off[1]);
            level.setBlock(plinth.below(), slate, 2);
            level.setBlock(plinth, slate, 2);
            level.setBlock(plinth.above(), pylonDormant, 2);
        }

        // 6 weathered ruin pillars behind the combat ring
        for (int i = 0; i < 6; i++) {
            double ang = (Math.PI * 2.0D * i) / 6.0D + 0.25D;
            int px = cx + (int) Math.round(Math.cos(ang) * 13.5D);
            int pz = cz + (int) Math.round(Math.sin(ang) * 13.5D);
            int height = 3 + random.nextInt(4);
            for (int h = 1; h <= height; h++) {
                BlockState b = (h == height && random.nextFloat() < 0.65F) ? bulb
                        : (h % 2 == 0 ? slate : stone);
                level.setBlock(new BlockPos(px, arenaY + h, pz), b, 2);
            }
        }

        data.recordArena(center);
        return true;
    }
}
EOF

# ------------------------------------------------------------------------------
# 5. AbyssalBallastAnchorFeature.java — latches Abyssal Ballast onto undersides
#    of random floating islands and floating Sunken Rift Ships
# ------------------------------------------------------------------------------
echo "==> Creating AbyssalBallastAnchorFeature.java..."
cat > "$PKG_DIR/worldgen/AbyssalBallastAnchorFeature.java" << 'EOF'
package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.AbyssalBallastBlock;
import com.qitb.qitbcommand.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Scans underwater columns inside desolate_rifts for floating undersides
 * (floating terrain islands, overhangs, or floating sunken ships) and attaches
 * glowing Abyssal Ballast blocks underneath them.
 */
public class AbyssalBallastAnchorFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;

    public AbyssalBallastAnchorFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        int cx = (origin.getX() >> 4) << 4;
        int cz = (origin.getZ() >> 4) << 4;

        BlockState ballast = ModBlocks.ABYSSAL_BALLAST.get().defaultBlockState()
                .setValue(AbyssalBallastBlock.WATERLOGGED, true);

        int placed = 0;
        for (int i = 0; i < 18 && placed < 4; i++) {
            int x = cx + random.nextInt(16);
            int z = cz + random.nextInt(16);

            for (int y = SEA_LEVEL - 4; y >= 18; y--) {
                BlockPos pos = new BlockPos(x, y, z);
                BlockState state = level.getBlockState(pos);
                if (state.is(Blocks.WATER) || state.isAir() || state.is(ModBlocks.ABYSSAL_BALLAST.get())) {
                    continue;
                }
                // Found a solid underside candidate — require at least 3 open water blocks beneath
                BlockPos below1 = pos.below();
                if (!level.getBlockState(below1).is(Blocks.WATER)) {
                    continue;
                }
                boolean deepOpen = true;
                for (int d = 2; d <= 3; d++) {
                    if (!level.getBlockState(pos.below(d)).is(Blocks.WATER)) {
                        deepOpen = false;
                        break;
                    }
                }
                if (deepOpen) {
                    level.setBlock(below1, ballast, 2);
                    placed++;
                    break;
                }
            }
        }
        return placed > 0;
    }
}
EOF

# ------------------------------------------------------------------------------
# 6. Worldgen JSONs for abyssal_ballast_anchor
# ------------------------------------------------------------------------------
cat > "$DATA/worldgen/configured_feature/abyssal_ballast_anchor.json" << 'EOF'
{
  "type": "qitbcommand:abyssal_ballast_anchor",
  "config": {}
}
EOF

cat > "$DATA/worldgen/placed_feature/abyssal_ballast_anchor.json" << 'EOF'
{
  "feature": "qitbcommand:abyssal_ballast_anchor",
  "placement": [
    { "type": "minecraft:count", "count": 1 },
    { "type": "minecraft:in_square" },
    { "type": "minecraft:biome" }
  ]
}
EOF

# ------------------------------------------------------------------------------
# 7. Patch TrenchPylonBlock.java (4 subtle cohesive activation sound variants)
#    + ModBlocks, ModItems, ModCreativeTabs, ModFeatures, desolate_rifts, en_us
# ------------------------------------------------------------------------------
echo "==> Updating TrenchPylonBlock.java with 4 cohesive activation sound variants..."
python3 - "$PKG_DIR" "$DATA/worldgen/biome/desolate_rifts.json" "$ASSETS/lang/en_us.json" << 'PYEOF'
import json, os, sys

pkg_dir, biome_path, lang_path = sys.argv[1:4]

def patch_file(path, marker, transform):
    with open(path, "r") as f:
        src = f.read()
    if marker in src:
        print(f"  [skip] {os.path.basename(path)} already contains {marker}")
        return
    new_src = transform(src)
    if new_src == src:
        print(f"  [warn] anchor not found in {os.path.basename(path)} for {marker}")
        return
    with open(path, "w") as f:
        f.write(new_src)
    print(f"  [ok] patched {os.path.basename(path)} ({marker})")

# TrenchPylonBlock.java — 4 subtle harmonic sound variants per pylon
tp = os.path.join(pkg_dir, "TrenchPylonBlock.java")
def add_four_sounds(src):
    old = '''                level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 1.15F);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.9F);'''
    new = '''                int variant = Math.floorMod(pos.getX() * 31 + pos.getY() * 17 + pos.getZ() * 13, 4);
                switch (variant) {
                    case 0 -> {
                        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.95F, 1.00F);
                        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.90F, 0.90F);
                    }
                    case 1 -> {
                        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.95F, 1.12F);
                        level.playSound(null, pos, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 0.85F, 0.95F);
                    }
                    case 2 -> {
                        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.95F, 0.92F);
                        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.95F, 1.05F);
                    }
                    default -> {
                        level.playSound(null, pos, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 0.90F, 1.08F);
                        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.95F, 1.16F);
                    }
                }'''
    return src.replace(old, new)
patch_file(tp, "CONDUIT_ACTIVATE", add_four_sounds)

# ModBlocks.java
mb = os.path.join(pkg_dir, "ModBlocks.java")
def add_ballast_block(src):
    anchor = "public static final DeferredBlock<Block> TRENCH_PYLON ="
    idx = src.find(anchor)
    if idx == -1:
        return src
    semi = src.find(");", idx)
    if semi == -1:
        return src
    reg = '''

    public static final DeferredBlock<Block> ABYSSAL_BALLAST = BLOCKS.register(
            "abyssal_ballast",
            () -> new AbyssalBallastBlock(BlockBehaviour.Properties.of()
                    .strength(2.0F, 6.0F)
                    .sound(SoundType.SLIME_BLOCK)
                    .noOcclusion()
                    .lightLevel(state -> 12))
    );'''
    return src[:semi + 2] + reg + src[semi + 2:]
patch_file(mb, "ABYSSAL_BALLAST", add_ballast_block)

# ModItems.java
mi = os.path.join(pkg_dir, "ModItems.java")
def add_ballast_item(src):
    anchor = 'ITEMS.registerSimpleBlockItem(\n            "trench_pylon", ModBlocks.TRENCH_PYLON'
    idx = src.find(anchor)
    if idx == -1:
        return src
    semi = src.find(");", idx)
    if semi == -1:
        return src
    reg = '''

    public static final DeferredItem<BlockItem> ABYSSAL_BALLAST = ITEMS.registerSimpleBlockItem(
            "abyssal_ballast", ModBlocks.ABYSSAL_BALLAST
    );'''
    return src[:semi + 2] + reg + src[semi + 2:]
patch_file(mi, "ABYSSAL_BALLAST", add_ballast_item)

# ModCreativeTabs.java
mc = os.path.join(pkg_dir, "ModCreativeTabs.java")
patch_file(mc, "ModItems.ABYSSAL_BALLAST", lambda s: s.replace(
    "output.accept(ModItems.TRENCH_PYLON.get());",
    "output.accept(ModItems.TRENCH_PYLON.get());\n                        output.accept(ModItems.ABYSSAL_BALLAST.get());"
))

# ModFeatures.java
mf = os.path.join(pkg_dir, "worldgen/ModFeatures.java")
def add_ballast_feature(src):
    anchor = "public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> KRAKEN_ARENA ="
    idx = src.find(anchor)
    if idx == -1:
        return src
    semi = src.find(";", idx)
    reg = '''

    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> ABYSSAL_BALLAST_ANCHOR =
            FEATURES.register("abyssal_ballast_anchor", () -> new AbyssalBallastAnchorFeature(NoneFeatureConfiguration.CODEC));'''
    return src[:semi + 1] + reg + src[semi + 1:]
patch_file(mf, "ABYSSAL_BALLAST_ANCHOR", add_ballast_feature)

# desolate_rifts.json (step 9 = vegetal_decoration, runs after surface_structures & ships)
with open(biome_path, "r") as f:
    bdata = json.load(f)
features = bdata.get("features", [])
while len(features) <= 9:
    features.append([])
if "qitbcommand:abyssal_ballast_anchor" not in features[9]:
    features[9].append("qitbcommand:abyssal_ballast_anchor")
    bdata["features"] = features
    with open(biome_path, "w") as f:
        json.dump(bdata, f, indent=2)
    print("  [ok] added qitbcommand:abyssal_ballast_anchor to desolate_rifts.json (step 9)")
else:
    print("  [skip] desolate_rifts.json already contains qitbcommand:abyssal_ballast_anchor")

# en_us.json
with open(lang_path, "r") as f:
    lang = json.load(f)
lang.setdefault("block.qitbcommand.abyssal_ballast", "Abyssal Ballast")
lang.setdefault("item.qitbcommand.abyssal_ballast", "Abyssal Ballast")
with open(lang_path, "w") as f:
    json.dump(lang, f, indent=2)
print("  [ok] updated en_us.json")
PYEOF

echo "==> Running ./gradlew build..."
cd "$REPO_DIR"
./gradlew build
echo "==> Done! Backup saved at $BACKUP_DIR"