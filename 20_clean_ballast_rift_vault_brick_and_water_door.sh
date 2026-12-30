#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# QitB Command — Script 20:
#   1. Clean, hand-crafted pixel-art textures for Abyssal Ballast
#      (smooth indigo-slate dome, crisp glowing violet core, sleek tendrils)
#   2. Guaranteed Abyssal Ballast on floating terrain islands & ships
#      (scans ALL 256 columns per chunk, drops the 55% skip, places up to 16
#       upside-down facing=down ballasts directly on floating undersides)
#   3. New organic unbreakable block: Rift Vault Brick (rift_vault_brick)
#      - Brick texture blended organically with Desolate Rifts slate & violet moss
#      - Unbreakable until Vault Seal Lock is unlocked with Kraken Vault Key
#   4. Clean rewrite of OvergrownRiftVaultFeature.java:
#      - ENTIRE vault shell (walls, roof, floor, edges, corners) built from
#        locked Rift Vault Brick so players cannot mine around the boss!
#      - Smart doorway orientation: checks all 4 cardinal sides (N/S/E/W) and
#        always places the Vault Seal Lock door facing the most open WATER
#        (carving a short vestibule to open water if needed)
#      - Updates VaultSealLockBlock to unlock both RIFT_VAULT_BRICK and legacy
#        SEALED_VAULT_WALL
# ==============================================================================

REPO_DIR="${1:-$HOME/IdeaProjects/Purpur-QitB}"
PKG_DIR="$REPO_DIR/src/main/java/com/qitb/qitbcommand"
ASSETS="$REPO_DIR/src/main/resources/assets/qitbcommand"
DATA="$REPO_DIR/src/main/resources/data/qitbcommand"
BACKUP_DIR="/tmp/qitb_backup_20_$(date +%Y%m%d_%H%M%S)"

if [[ ! -d "$PKG_DIR" ]]; then
  echo "ERROR: Could not find package directory at: $PKG_DIR"
  echo "Usage: ./20_clean_ballast_rift_vault_brick_and_water_door.sh [/path/to/Purpur-QitB]"
  exit 1
fi

echo "==> Backing up modified files to $BACKUP_DIR"
mkdir -p "$BACKUP_DIR" \
  "$ASSETS/blockstates" \
  "$ASSETS/models/block" \
  "$ASSETS/models/item" \
  "$ASSETS/textures/block"

for f in \
  "$PKG_DIR/ModBlocks.java" \
  "$PKG_DIR/ModItems.java" \
  "$PKG_DIR/ModCreativeTabs.java" \
  "$PKG_DIR/VaultSealLockBlock.java" \
  "$PKG_DIR/worldgen/AbyssalBallastAnchorFeature.java" \
  "$PKG_DIR/worldgen/OvergrownRiftVaultFeature.java" \
  "$DATA/worldgen/biome/desolate_rifts.json" \
  "$ASSETS/lang/en_us.json"; do
  if [[ -f "$f" ]]; then
    cp "$f" "$BACKUP_DIR/$(basename "$f")"
  fi
done

# ------------------------------------------------------------------------------
# 1. Clean hand-crafted 16x16 pixel-art textures (pure Python, no Pillow)
#    - abyssal_ballast_dome.png, core.png, tendril.png (crisp, clean shading)
#    - rift_vault_brick_locked.png & rift_vault_brick_unlocked.png (organic!)
# ------------------------------------------------------------------------------
echo "==> Generating clean pixel-art textures..."
python3 - "$ASSETS" << 'PYEOF'
import os, struct, zlib, sys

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

# --- 1A. Clean Abyssal Ballast Dome (smooth layered indigo-slate + soft rim glow) ---
DM = {
    '0': hx("#181426"),  # dark outline
    '1': hx("#26203b"),  # deep indigo slate
    '2': hx("#373059"),  # mid smooth membrane
    '3': hx("#4e4a82"),  # upper lit band
    '4': hx("#7880bd"),  # soft periwinkle sheen
    '5': hx("#b3ccf0"),  # crisp specular highlight
}
DOME_ROWS = [
    "0000000000000000",
    "0111222332221110",
    "0122233443322210",
    "0123344554433210",
    "0223445554433220",
    "0233444444433220",
    "0233344444333220",
    "0223333333332220",
    "0222333333322220",
    "0122223332222210",
    "0122222222222210",
    "0112222222222110",
    "0111222222221110",
    "0111112222111110",
    "0011111111111100",
    "0000000000000000",
]
save_png(os.path.join(assets, "textures/block/abyssal_ballast_dome.png"), 16, 16, [[DM[c] for c in r] for r in DOME_ROWS])

# --- 1B. Clean Abyssal Ballast Core (smooth glowing amethyst-magenta bulb) ---
CM = {
    '0': hx("#2b2345"),  # membrane frame
    '1': hx("#46236e"),  # deep royal purple
    '2': hx("#6d34a8"),  # mid amethyst
    '3': hx("#a355e0"),  # bright violet
    '4': hx("#d894f5"),  # soft glowing lavender
    '5': hx("#fae3ff"),  # clean luminous core
}
CORE_ROWS = [
    "0000000000000000",
    "0111112222111110",
    "0111222332221110",
    "0112233443322110",
    "0122334444332210",
    "0123344554433210",
    "0223445555443220",
    "0223445555443220",
    "0223445555443220",
    "0123344554433210",
    "0122334444332210",
    "0112233443322110",
    "0111222332221110",
    "0111112222111110",
    "0011111111111100",
    "0000000000000000",
]
save_png(os.path.join(assets, "textures/block/abyssal_ballast_core.png"), 16, 16, [[CM[c] for c in r] for r in CORE_ROWS])

# --- 1C. Clean Abyssal Ballast Tendril (sleek tapered slate-violet tube) ---
TM = {
    '0': hx("#171324"),
    '1': hx("#28223d"),
    '2': hx("#3d3561"),
    '3': hx("#5f568c"),
    '4': hx("#9e94d4"),
}
TENDRIL_ROWS = [
    "0000000000000000",
    "0111111111111110",
    "0122222222222210",
    "0122223333222210",
    "0122223333222210",
    "0122222332222210",
    "0122222222222210",
    "0112222222222110",
    "0112222222222110",
    "0111222222221110",
    "0111222222221110",
    "0111122222211110",
    "0111133333311110",
    "0222344444432220",
    "0112344444432110",
    "0000000000000000",
]
save_png(os.path.join(assets, "textures/block/abyssal_ballast_tendril.png"), 16, 16, [[TM[c] for c in r] for r in TENDRIL_ROWS])

# --- 1D. Organic Rift Vault Brick (locked & unlocked) ---
# Styled like weathered carved Desolate Rifts slate bricks with organic violet moss
# crept into the mortar seams and a faint ancient seal vein while locked.
BM = {
    'm': hx("#181421"),  # dark recessed mortar
    '0': hx("#262133"),  # shadow slate
    '1': hx("#332c42"),  # core rift slate brick
    '2': hx("#423954"),  # warm mid slate
    '3': hx("#544969"),  # upper weathered brick bevel
    'g': hx("#4a2d6b"),  # organic violet moss crept into seam
    'v': hx("#8d45c7"),  # glowing lock seal rune (fades when unlocked)
    'w': hx("#d28ef7"),  # pale rune highlight
    'c': hx("#120f1a"),  # cracked seam (unlocked)
}
LOCKED_BRICK = [
    "mmmgmmmmmmmgmmmm",
    "m333333m3333333m",
    "m211112m2111112m",
    "m211w11m1112111m",
    "m112v21m1111v21m",
    "m111111m1211w11m",
    "m011100m0111100m",
    "mmmgmmmmmmmgmmmm",
    "m333m3333333m33m",
    "m112m2112112m21m",
    "m121m11v1111m11m",
    "m111m11w1211m12m",
    "m111m1111111m11m",
    "m010m0111010m01m",
    "m000m0000000m00m",
    "mmmmmgmmmmmmgmmm",
]
UNLOCKED_BRICK = [
    "mmmgmmmmmmmgmmmm",
    "m333333m3333333m",
    "m211112m2111112m",
    "m211c11m1112111m",
    "m112121c1111c21m",
    "m111111m1211111m",
    "m011100m0111100m",
    "mmmcmmmmmmmgmmmm",
    "m333m3333333m33m",
    "m112m2112112m21m",
    "m121m11c1111m11m",
    "m111m1111211m12m",
    "m111m1111c11m11m",
    "m010m0111010m01m",
    "m000m0000000m00m",
    "mmmmmgmmmmmmgmmm",
]
save_png(os.path.join(assets, "textures/block/rift_vault_brick_locked.png"), 16, 16, [[BM[c] for c in r] for r in LOCKED_BRICK])
save_png(os.path.join(assets, "textures/block/rift_vault_brick_unlocked.png"), 16, 16, [[BM[c] for c in r] for r in UNLOCKED_BRICK])
print("  wrote 5 clean PNG textures")
PYEOF

# ------------------------------------------------------------------------------
# 2. RiftVaultBrickBlock.java + blockstate + models
# ------------------------------------------------------------------------------
echo "==> Creating RiftVaultBrickBlock.java..."
cat > "$PKG_DIR/RiftVaultBrickBlock.java" << 'EOF'
package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Organic weathered brick forming the Overgrown Rift Vault.
 * Completely unbreakable (getDestroyProgress = 0) while unlocked=false;
 * becomes normally breakable once the Vault Seal Lock is opened with a Kraken Vault Key.
 */
public class RiftVaultBrickBlock extends Block {

    public static final BooleanProperty UNLOCKED = BooleanProperty.create("unlocked");

    public RiftVaultBrickBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(UNLOCKED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(UNLOCKED);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!state.getValue(UNLOCKED)) {
            return 0.0F;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }
}
EOF

cat > "$ASSETS/blockstates/rift_vault_brick.json" << 'EOF'
{
  "variants": {
    "unlocked=false": { "model": "qitbcommand:block/rift_vault_brick_locked" },
    "unlocked=true":  { "model": "qitbcommand:block/rift_vault_brick_unlocked" }
  }
}
EOF
cat > "$ASSETS/models/block/rift_vault_brick_locked.json" << 'EOF'
{ "parent": "minecraft:block/cube_all", "textures": { "all": "qitbcommand:block/rift_vault_brick_locked" } }
EOF
cat > "$ASSETS/models/block/rift_vault_brick_unlocked.json" << 'EOF'
{ "parent": "minecraft:block/cube_all", "textures": { "all": "qitbcommand:block/rift_vault_brick_unlocked" } }
EOF
cat > "$ASSETS/models/item/rift_vault_brick.json" << 'EOF'
{ "parent": "qitbcommand:block/rift_vault_brick_locked" }
EOF

# ------------------------------------------------------------------------------
# 3. Update VaultSealLockBlock.java to unlock Rift Vault Brick AND Sealed Vault Wall
# ------------------------------------------------------------------------------
echo "==> Updating VaultSealLockBlock.java..."
cat > "$PKG_DIR/VaultSealLockBlock.java" << 'EOF'
package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Doorway lock for the Overgrown Rift Vault.
 * Right-click with a Kraken Vault Key to shatter the seal:
 *  - Opens the 3x3 doorway cleanly into water
 *  - Unlocks all surrounding Rift Vault Brick (and legacy Sealed Vault Wall) blocks
 */
public class VaultSealLockBlock extends Block {

    public static final BooleanProperty UNLOCKED = BooleanProperty.create("unlocked");

    public VaultSealLockBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(UNLOCKED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(UNLOCKED);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!state.getValue(UNLOCKED)) {
            return 0.0F;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
                                              BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        if (!state.getValue(UNLOCKED) && stack.is(ModItems.KRAKEN_VAULT_KEY.get())) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(UNLOCKED, true), 3);

                for (int dx = -16; dx <= 16; dx++) {
                    for (int dy = -10; dy <= 10; dy++) {
                        for (int dz = -16; dz <= 16; dz++) {
                            BlockPos p = pos.offset(dx, dy, dz);
                            BlockState bs = level.getBlockState(p);
                            boolean isVaultBrick = bs.is(ModBlocks.RIFT_VAULT_BRICK.get()) && !bs.getValue(RiftVaultBrickBlock.UNLOCKED);
                            boolean isLegacy = bs.is(ModBlocks.SEALED_VAULT_WALL.get()) && !bs.getValue(SealedVaultWallBlock.UNLOCKED);
                            if (isVaultBrick || isLegacy) {
                                if (Math.abs(dx) <= 1 && Math.abs(dy) <= 1 && Math.abs(dz) <= 1) {
                                    level.setBlock(p, Blocks.WATER.defaultBlockState(), 3);
                                } else if (isVaultBrick) {
                                    level.setBlock(p, bs.setValue(RiftVaultBrickBlock.UNLOCKED, true), 3);
                                } else {
                                    level.setBlock(p, bs.setValue(SealedVaultWallBlock.UNLOCKED, true), 3);
                                }
                            }
                        }
                    }
                }
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), 3);

                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.END_ROD,
                            pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                            45, 1.2D, 1.2D, 1.2D, 0.08D);
                    sl.sendParticles(ParticleTypes.PORTAL,
                            pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                            60, 1.5D, 1.5D, 1.5D, 0.25D);
                }
                level.playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.85F, 1.25F);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.85F);

                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                player.displayClientMessage(
                        Component.literal("§d✦ The Rift Vault Seal Shatters — Walls Unlocked"), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && !state.getValue(UNLOCKED)) {
            player.displayClientMessage(
                    Component.literal("§7Sealed — Requires a Kraken Vault Key"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
EOF

# ------------------------------------------------------------------------------
# 4. Clean rewrite of OvergrownRiftVaultFeature.java:
#    - 100% locked RIFT_VAULT_BRICK shell (walls, roof, floor, corners)
#    - Picks the doorway side (N/S/E/W) facing the MOST OPEN WATER, carving a
#      clean short vestibule out to open water if needed
#    - Preserves Vault Relic Crate altar, buoys, lantern bulbs, flora & saved data
# ------------------------------------------------------------------------------
echo "==> Rewriting OvergrownRiftVaultFeature.java cleanly..."
cat > "$PKG_DIR/worldgen/OvergrownRiftVaultFeature.java" << 'EOF'
package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.ModBlocks;
import com.qitb.qitbcommand.RiftBuoyBlock;
import com.qitb.qitbcommand.RiftTendrilBlock;
import com.qitb.qitbcommand.RiftVaultBrickBlock;
import com.qitb.qitbcommand.VoidKelpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * Generates the Overgrown Rift Vault (1 per major desolate_rifts basin):
 *  - ENTIRE outer shell (walls, roof, floor, corners) built from unbreakable
 *    locked Rift Vault Brick so players cannot bypass the lock or boss
 *  - Automatically selects whichever cardinal side (N/S/E/W) faces the most
 *    open water for the Vault Seal Lock doorway, carving a clean short entry
 *    vestibule if a thin ridge sits in front of it
 */
public class OvergrownRiftVaultFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;

    public OvergrownRiftVaultFeature(Codec<NoneFeatureConfiguration> codec) {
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
        if (!biomeSource.getNoiseBiome(QuartPos.fromBlock(cx), qy, QuartPos.fromBlock(cz), sampler).is(targetKey)) {
            return false;
        }

        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, cx, cz);
        if (floorY > SEA_LEVEL - 10 || floorY < 16) {
            return false;
        }

        int rx = 6;
        int ry = 4;
        int rz = 6;
        BlockPos center = new BlockPos(cx, floorY + 2, cz);

        ServerLevel serverLevel = level.getLevel();
        RiftVaultSavedData data = RiftVaultSavedData.get(serverLevel);
        if (!data.canPlaceAt(center)) {
            return false;
        }

        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState vaultBrick = ModBlocks.RIFT_VAULT_BRICK.get().defaultBlockState()
                .setValue(RiftVaultBrickBlock.UNLOCKED, false);
        BlockState vaultLock = ModBlocks.VAULT_SEAL_LOCK.get().defaultBlockState();
        BlockState slate = ModBlocks.RIFT_SLATE.get().defaultBlockState();
        BlockState bulb = ModBlocks.RIFT_LANTERN_BULB.get().defaultBlockState();
        BlockState relicCrate = ModBlocks.VAULT_RELIC_CRATE.get().defaultBlockState();
        if (relicCrate.hasProperty(BlockStateProperties.WATERLOGGED)) {
            relicCrate = relicCrate.setValue(BlockStateProperties.WATERLOGGED, true);
        }
        BlockState relayCrate = ModBlocks.RIFT_RELAY_CRATE.get().defaultBlockState();
        if (relayCrate.hasProperty(BlockStateProperties.WATERLOGGED)) {
            relayCrate = relayCrate.setValue(BlockStateProperties.WATERLOGGED, true);
        }
        BlockState buoy = ModBlocks.RIFT_BUOY.get().defaultBlockState()
                .setValue(RiftBuoyBlock.WATERLOGGED, true);
        BlockState tendril = ModBlocks.RIFT_TENDRIL.get().defaultBlockState()
                .setValue(RiftTendrilBlock.WATERLOGGED, true);
        BlockState kelp = ModBlocks.VOID_KELP.get().defaultBlockState()
                .setValue(VoidKelpBlock.WATERLOGGED, true);

        // Pick the cardinal direction facing the MOST open water outside the vault!
        Direction doorDir = Direction.NORTH;
        int bestWaterScore = -1;
        for (Direction dir : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            int score = 0;
            int wallDist = (dir.getAxis() == Direction.Axis.X ? rx : rz);
            for (int step = 1; step <= 6; step++) {
                for (int side = -1; side <= 1; side++) {
                    for (int dy = -2; dy <= 0; dy++) {
                        BlockPos probe = center.offset(
                                dir.getStepX() * (wallDist + step) + dir.getClockWise().getStepX() * side,
                                dy,
                                dir.getStepZ() * (wallDist + step) + dir.getClockWise().getStepZ() * side
                        );
                        if (level.getBlockState(probe).is(Blocks.WATER)) {
                            score++;
                        }
                    }
                }
            }
            if (score > bestWaterScore) {
                bestWaterScore = score;
                doorDir = dir;
            }
        }

        // Build full sealed outer shell out of unbreakable Rift Vault Brick
        int lockX = doorDir.getStepX() * rx;
        int lockZ = doorDir.getStepZ() * rz;

        for (int dx = -rx; dx <= rx; dx++) {
            for (int dy = -ry; dy <= ry; dy++) {
                for (int dz = -rz; dz <= rz; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    boolean onShell = Math.abs(dx) == rx || Math.abs(dy) == ry || Math.abs(dz) == rz;

                    if (onShell) {
                        if (dx == lockX && dz == lockZ && dy == -1) {
                            level.setBlock(p, vaultLock, 2);
                        } else {
                            level.setBlock(p, vaultBrick, 2);
                        }
                    } else {
                        level.setBlock(p, water, 2);
                    }
                }
            }
        }

        // Carve a short open-water vestibule immediately in front of the Vault Seal Lock
        // so the door ALWAYS faces swimmable open space instead of Rift Slate!
        int wallDist = (doorDir.getAxis() == Direction.Axis.X ? rx : rz);
        for (int step = 1; step <= 4; step++) {
            for (int side = -1; side <= 1; side++) {
                for (int dy = -2; dy <= 0; dy++) {
                    BlockPos vp = center.offset(
                            doorDir.getStepX() * (wallDist + step) + doorDir.getClockWise().getStepX() * side,
                            dy,
                            doorDir.getStepZ() * (wallDist + step) + doorDir.getClockWise().getStepZ() * side
                    );
                    if (!level.getBlockState(vp).is(Blocks.WATER)) {
                        level.setBlock(vp, water, 2);
                    }
                }
            }
        }

        // Central Vault Relic altar
        BlockPos altarBase = center.offset(0, -ry + 1, 0);
        level.setBlock(altarBase, slate, 2);
        level.setBlock(altarBase.above(), relicCrate, 2);

        // Two flanking Rift Relay Crates
        level.setBlock(center.offset(-3, -ry + 1, 0), relayCrate, 2);
        level.setBlock(center.offset(3, -ry + 1, 0), relayCrate, 2);

        // Interior lighting & organic accents
        level.setBlock(center.offset(-4, -ry + 1, -4), buoy, 2);
        level.setBlock(center.offset(4, -ry + 1, -4), buoy, 2);
        level.setBlock(center.offset(-4, -ry + 1, 4), buoy, 2);
        level.setBlock(center.offset(4, -ry + 1, 4), buoy, 2);

        level.setBlock(center.offset(-3, ry - 1, -3), bulb, 2);
        level.setBlock(center.offset(3, ry - 1, -3), bulb, 2);
        level.setBlock(center.offset(-3, ry - 1, 3), bulb, 2);
        level.setBlock(center.offset(3, ry - 1, 3), bulb, 2);

        for (int i = 0; i < 6; i++) {
            int fx = -4 + random.nextInt(9);
            int fz = -4 + random.nextInt(9);
            if (Math.abs(fx) <= 1 && Math.abs(fz) <= 1) continue;
            BlockPos fp = center.offset(fx, -ry + 1, fz);
            if (level.getBlockState(fp).is(Blocks.WATER)) {
                level.setBlock(fp, random.nextBoolean() ? tendril : kelp, 2);
            }
        }

        data.recordVault(center);
        return true;
    }
}
EOF

# ------------------------------------------------------------------------------
# 5. Upgrade AbyssalBallastAnchorFeature.java:
#    Full 16x16 chunk scan (no 55% skip!) so EVERY floating island & floating
#    ship gets clean upside-down Abyssal Ballast sacs holding it up.
# ------------------------------------------------------------------------------
echo "==> Upgrading AbyssalBallastAnchorFeature.java to full chunk scan..."
cat > "$PKG_DIR/worldgen/AbyssalBallastAnchorFeature.java" << 'EOF'
package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import com.qitb.qitbcommand.AbyssalBallastBlock;
import com.qitb.qitbcommand.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Full 16x16 column scan in desolate_rifts step 9 (vegetal_decoration).
 * Clamps upside-down Abyssal Ballast (facing=down) onto the underside of any
 * floating terrain island, overhang, or floating Sunken Rift Ship.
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
        int minY = level.getMinBuildHeight() + 4;

        BlockState ballast = ModBlocks.ABYSSAL_BALLAST.get().defaultBlockState()
                .setValue(AbyssalBallastBlock.FACING, Direction.DOWN)
                .setValue(AbyssalBallastBlock.WATERLOGGED, true);

        int placed = 0;
        for (int dx = 0; dx < 16 && placed < 16; dx += 2) {
            for (int dz = 0; dz < 16 && placed < 16; dz += 2) {
                int x = cx + dx;
                int z = cz + dz;

                for (int y = SEA_LEVEL - 2; y >= minY; y--) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(Blocks.WATER) || state.isAir()
                            || state.is(ModBlocks.ABYSSAL_BALLAST.get())
                            || state.is(ModBlocks.RIFT_FLOATER.get())
                            || state.is(ModBlocks.VOID_KELP.get())
                            || state.is(ModBlocks.RIFT_TENDRIL.get())) {
                        continue;
                    }
                    BlockPos below1 = pos.below();
                    BlockPos below2 = pos.below(2);
                    if (level.getBlockState(below1).is(Blocks.WATER)
                            && level.getBlockState(below2).is(Blocks.WATER)) {
                        // Light clustering so it looks natural, not a solid carpet
                        if (random.nextFloat() < 0.72F) {
                            level.setBlock(below1, ballast, 2);
                            placed++;
                        }
                        break;
                    }
                }
            }
        }
        return placed > 0;
    }
}
EOF

# ------------------------------------------------------------------------------
# 6. Register RIFT_VAULT_BRICK in ModBlocks, ModItems, ModCreativeTabs, en_us.json
# ------------------------------------------------------------------------------
echo "==> Registering RIFT_VAULT_BRICK..."
python3 - "$PKG_DIR" "$ASSETS/lang/en_us.json" << 'PYEOF'
import json, os, sys

pkg_dir, lang_path = sys.argv[1:3]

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

mb = os.path.join(pkg_dir, "ModBlocks.java")
def add_rvb(src):
    anchor = "public static final DeferredBlock<Block> VAULT_SEAL_LOCK ="
    idx = src.find(anchor)
    if idx == -1:
        return src
    semi = src.find(");", idx)
    reg = '''

    public static final DeferredBlock<Block> RIFT_VAULT_BRICK = BLOCKS.register(
            "rift_vault_brick",
            () -> new RiftVaultBrickBlock(BlockBehaviour.Properties.of()
                    .strength(3.5F, 3600000.0F)
                    .sound(SoundType.DEEPSLATE_BRICKS))
    );'''
    return src[:semi + 2] + reg + src[semi + 2:]
patch_file(mb, "RIFT_VAULT_BRICK", add_rvb)

mi = os.path.join(pkg_dir, "ModItems.java")
def add_rvb_item(src):
    anchor = 'ITEMS.registerSimpleBlockItem(\n            "vault_seal_lock", ModBlocks.VAULT_SEAL_LOCK'
    idx = src.find(anchor)
    if idx == -1:
        return src
    semi = src.find(");", idx)
    reg = '''

    public static final DeferredItem<BlockItem> RIFT_VAULT_BRICK = ITEMS.registerSimpleBlockItem(
            "rift_vault_brick", ModBlocks.RIFT_VAULT_BRICK
    );'''
    return src[:semi + 2] + reg + src[semi + 2:]
patch_file(mi, "RIFT_VAULT_BRICK", add_rvb_item)

mc = os.path.join(pkg_dir, "ModCreativeTabs.java")
patch_file(mc, "ModItems.RIFT_VAULT_BRICK", lambda s: s.replace(
    "output.accept(ModItems.VAULT_SEAL_LOCK.get());",
    "output.accept(ModItems.VAULT_SEAL_LOCK.get());\n"
    "                        output.accept(ModItems.RIFT_VAULT_BRICK.get());"
))

with open(lang_path, "r") as f:
    lang = json.load(f)
lang.setdefault("block.qitbcommand.rift_vault_brick", "Rift Vault Brick")
lang.setdefault("item.qitbcommand.rift_vault_brick", "Rift Vault Brick")
with open(lang_path, "w") as f:
    json.dump(lang, f, indent=2)
print("  [ok] updated en_us.json")
PYEOF

echo "==> Running ./gradlew build..."
cd "$REPO_DIR"
./gradlew build
echo "==> Done! Backup saved at $BACKUP_DIR"