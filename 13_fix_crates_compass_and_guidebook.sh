#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="/home/quivee/IdeaProjects/Purpur-QitB"
PKG_DIR="$PROJECT_DIR/src/main/java/com/qitb/qitbcommand"
RES_ROOT="$PROJECT_DIR/src/main/resources"
ASSETS="$RES_ROOT/assets/qitbcommand"
DATA="$RES_ROOT/data/qitbcommand"
BACKUP_DIR="/tmp/qitb_part13_backup_$(date +%Y%m%d_%H%M%S)"

mkdir -p "$BACKUP_DIR" "$PKG_DIR/client" "$PKG_DIR/worldgen" "$DATA/recipe" "$ASSETS/textures/item" "$ASSETS/models/item"

echo "==> Backing up modified files to $BACKUP_DIR"
for f in \
  "$PKG_DIR/RiftRelayCrateBlock.java" \
  "$PKG_DIR/VaultRelicCrateBlock.java" \
  "$PKG_DIR/TrenchCompassItem.java" \
  "$PKG_DIR/worldgen/SunkenRiftShipFeature.java" \
  "$PKG_DIR/ModItems.java" \
  "$PKG_DIR/ModCreativeTabs.java" \
  "$ASSETS/lang/en_us.json"; do
  if [[ -f "$f" ]]; then
    rel="${f#$PROJECT_DIR/}"
    mkdir -p "$BACKUP_DIR/$(dirname "$rel")"
    cp -a "$f" "$BACKUP_DIR/$rel"
    echo "  backed up: $rel"
  fi
done

# ---------------------------------------------------------
# 1. RiftRelayCrateBlock.java (Tier 2 — decoupled from SalvageCrateBlock so
#    its OP loot ALWAYS fires on right-click OR break!)
# ---------------------------------------------------------
cat > "$PKG_DIR/RiftRelayCrateBlock.java" << 'EOF'
package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftRelayCrateBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 14.0D, 15.0D);

    public RiftRelayCrateBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(2.5F, 4.0F)
                .sound(SoundType.NETHERITE_BLOCK)
                .lightLevel(s -> 7)
                .noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, Boolean.FALSE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(WATERLOGGED,
                ctx.getLevel().getFluidState(ctx.getClickedPos()).is(Fluids.WATER));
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
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            dropRelayLoot(sl, pos);
            sl.setBlock(pos, state.getValue(WATERLOGGED)
                    ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            dropRelayLoot(sl, pos);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    private static void dropRelayLoot(ServerLevel sl, BlockPos pos) {
        RandomSource r = sl.random;
        popResource(sl, pos, new ItemStack(ModItems.RIAFTANT_ORE.get(), 3 + r.nextInt(3)));
        popResource(sl, pos, new ItemStack(Items.DIAMOND, 2 + r.nextInt(2)));
        popResource(sl, pos, new ItemStack(ModItems.HADAL_TONIC.get(), 1 + r.nextInt(2)));
        popResource(sl, pos, new ItemStack(ModItems.RIFT_FLOATER_MEMBRANE.get(), 1 + r.nextInt(2)));
        popResource(sl, pos, new ItemStack(ModItems.RIFT_BUOY.get(), 1));
        popResource(sl, pos, new ItemStack(Items.EXPERIENCE_BOTTLE, 3 + r.nextInt(4)));
        if (r.nextFloat() < 0.45F) {
            popResource(sl, pos, new ItemStack(Items.NETHERITE_SCRAP, 1));
        }
        if (r.nextFloat() < 0.55F) {
            popResource(sl, pos, new ItemStack(Items.IRON_BLOCK, 1 + r.nextInt(2)));
        }
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5D, pos.getY() + 0.7D, pos.getZ() + 0.5D, 24, 0.4, 0.4, 0.4, 0.12);
        sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 1.0F, 0.8F);
        sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 1.1F);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.isClientSide) return;
        if (random.nextInt(5) == 0) {
            level.addParticle(ParticleTypes.REVERSE_PORTAL,
                    pos.getX() + 0.2D + random.nextDouble() * 0.6D,
                    pos.getY() + 0.85D,
                    pos.getZ() + 0.2D + random.nextDouble() * 0.6D,
                    0.0D, 0.03D, 0.0D);
        }
    }
}
EOF

# ---------------------------------------------------------
# 2. VaultRelicCrateBlock.java (Tier 3 — final-tier OP Vault loot!)
# ---------------------------------------------------------
cat > "$PKG_DIR/VaultRelicCrateBlock.java" << 'EOF'
package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class VaultRelicCrateBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 14.0D, 15.0D);

    public VaultRelicCrateBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(3.5F, 6.0F)
                .sound(SoundType.NETHERITE_BLOCK)
                .lightLevel(s -> 11)
                .noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, Boolean.FALSE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(WATERLOGGED,
                ctx.getLevel().getFluidState(ctx.getClickedPos()).is(Fluids.WATER));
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
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            dropRelicLoot(sl, pos);
            sl.setBlock(pos, state.getValue(WATERLOGGED)
                    ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            dropRelicLoot(sl, pos);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    private static void dropRelicLoot(ServerLevel sl, BlockPos pos) {
        RandomSource r = sl.random;
        popResource(sl, pos, new ItemStack(ModItems.RIAFTANT_ORE.get(), 6 + r.nextInt(5)));
        popResource(sl, pos, new ItemStack(Items.DIAMOND, 4 + r.nextInt(3)));
        popResource(sl, pos, new ItemStack(Items.NETHERITE_SCRAP, 2 + r.nextInt(2)));
        popResource(sl, pos, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
        popResource(sl, pos, new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1));
        popResource(sl, pos, new ItemStack(ModItems.HADAL_TONIC.get(), 2));
        popResource(sl, pos, new ItemStack(ModItems.RIFT_BUOY.get(), 2));
        popResource(sl, pos, new ItemStack(Items.GOLD_BLOCK, 1 + r.nextInt(2)));
        popResource(sl, pos, new ItemStack(Items.EXPERIENCE_BOTTLE, 6 + r.nextInt(7)));
        if (r.nextFloat() < 0.50F) {
            popResource(sl, pos, new ItemStack(Items.TOTEM_OF_UNDYING, 1));
        }
        if (r.nextFloat() < 0.35F) {
            popResource(sl, pos, new ItemStack(Items.TRIDENT, 1));
        }
        sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5D, pos.getY() + 0.8D, pos.getZ() + 0.5D, 28, 0.5, 0.5, 0.5, 0.14);
        sl.sendParticles(ParticleTypes.PORTAL, pos.getX() + 0.5D, pos.getY() + 0.7D, pos.getZ() + 0.5D, 24, 0.45, 0.45, 0.45, 0.15);
        sl.playSound(null, pos, SoundEvents.TOTEM_USE, SoundSource.BLOCKS, 0.55F, 1.15F);
        sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.85F, 1.25F);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.isClientSide) return;
        if (random.nextInt(3) == 0) {
            level.addParticle(
                    random.nextBoolean() ? ParticleTypes.END_ROD : ParticleTypes.PORTAL,
                    pos.getX() + 0.15D + random.nextDouble() * 0.7D,
                    pos.getY() + 0.9D,
                    pos.getZ() + 0.15D + random.nextDouble() * 0.7D,
                    0.0D, 0.04D, 0.0D);
        }
    }
}
EOF

# ---------------------------------------------------------
# 3. RiftShipSavedData.java + record real spawned ships in SunkenRiftShipFeature
#    + fix TrenchCompassItem to point ONLY to real generated ships (or vaults)!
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

# Record ship position in SunkenRiftShipFeature ONLY after successful placement
python3 - "$PKG_DIR/worldgen/SunkenRiftShipFeature.java" << 'PYEOF'
import sys
path = sys.argv[1]
with open(path, "r", encoding="utf-8") as f:
    src = f.read()
if "RiftShipSavedData" not in src:
    anchor = "        template.placeInWorld(level, placeOrigin, placeOrigin, settings, random, BLOCK_FLAGS);"
    assert anchor in src, "template.placeInWorld anchor not found"
    src = src.replace(
        anchor,
        anchor + "\n        RiftShipSavedData.get(serverLevel).recordShip(new BlockPos(cx, floorY, cz));",
        1
    )
    with open(path, "w", encoding="utf-8") as f:
        f.write(src)
    print("  patched SunkenRiftShipFeature.java to record real ship locations")
PYEOF

# Rewrite TrenchCompassItem.java to use real RiftShipSavedData & RiftVaultSavedData
cat > "$PKG_DIR/TrenchCompassItem.java" << 'EOF'
package com.qitb.qitbcommand;

import com.qitb.qitbcommand.worldgen.RiftShipSavedData;
import com.qitb.qitbcommand.worldgen.RiftVaultSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.util.List;

public class TrenchCompassItem extends Item {
    private static final ResourceKey<Biome> DESOLATE_RIFTS =
            ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "desolate_rifts"));

    public TrenchCompassItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide && level instanceof ServerLevel sl) {
            BlockPos origin = player.blockPosition();

            // 1. Real generated Overgrown Rift Vault within 800m
            BlockPos vaultPos = RiftVaultSavedData.get(sl).findNearest(origin, 800.0D);
            if (vaultPos != null) {
                int dist = (int) Math.sqrt(origin.distSqr(vaultPos));
                String dir = cardinalDirection(origin, vaultPos);
                player.displayClientMessage(
                        Component.literal("❖ Overgrown Rift Vault: " + dir + " (~" + dist + "m, Y=" + vaultPos.getY() + ")")
                                .withStyle(ChatFormatting.GOLD),
                        true
                );
                sl.playSound(null, origin, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85F, 0.65F);
                player.getCooldowns().addCooldown(this, 100);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }

            // 2. Real generated Sunken Rift Ship within 1200m (never guesses unspawned chunks!)
            BlockPos shipPos = RiftShipSavedData.get(sl).findNearest(origin, 1200.0D);
            if (shipPos != null) {
                int dist = (int) Math.sqrt(origin.distSqr(shipPos));
                String dir = cardinalDirection(origin, shipPos);
                player.displayClientMessage(
                        Component.literal("✦ Sunken Rift Ship: " + dir + " (~" + dist + "m, Y=" + shipPos.getY() + ")")
                                .withStyle(ChatFormatting.LIGHT_PURPLE),
                        true
                );
                sl.playSound(null, origin, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 0.78F);
                player.getCooldowns().addCooldown(this, 100);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }

            // 3. Fallback: tell player honestly to explore further in the basin
            var found = sl.findClosestBiome3d(b -> b.is(DESOLATE_RIFTS), origin, 1600, 32, 64);
            if (found != null && !sl.getBiome(origin).is(DESOLATE_RIFTS)) {
                BlockPos bp = found.getFirst();
                int dist = (int) Math.sqrt(origin.distSqr(bp));
                String dir = cardinalDirection(origin, bp);
                player.displayClientMessage(
                        Component.literal("✦ Nearest Desolate Rifts: " + dir + " (~" + dist + "m)").withStyle(ChatFormatting.DARK_PURPLE),
                        true
                );
            } else {
                player.displayClientMessage(
                        Component.literal("No generated Rift Ship discovered yet nearby — explore deeper!").withStyle(ChatFormatting.GRAY),
                        true
                );
            }
            sl.playSound(null, origin, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.65F, 0.55F);
            player.getCooldowns().addCooldown(this, 100);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static String cardinalDirection(BlockPos from, BlockPos to) {
        double angle = Math.toDegrees(Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX()));
        if (angle >= -22.5 && angle < 22.5) return "E";
        if (angle >= 22.5 && angle < 67.5) return "SE";
        if (angle >= 67.5 && angle < 112.5) return "S";
        if (angle >= 112.5 && angle < 157.5) return "SW";
        if (angle >= -67.5 && angle < -22.5) return "NE";
        if (angle >= -112.5 && angle < -67.5) return "N";
        if (angle >= -157.5 && angle < -112.5) return "NW";
        return "W";
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Points ONLY to real discovered Sunken Rift Ships & Vaults").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.literal("Pairs with Salvage Sonar (pings nearby crates)").withStyle(ChatFormatting.DARK_GRAY));
    }
}
EOF

# ---------------------------------------------------------
# 4. Guide Book (RiftGuideBookItem.java + client screen opener)
#    Opens a crisp vanilla BookViewScreen covering all mod mechanics!
# ---------------------------------------------------------
cat > "$PKG_DIR/client/RiftGuideBookScreen.java" << 'EOF'
package com.qitb.qitbcommand.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

import java.util.List;

public final class RiftGuideBookScreen {
    private static final List<Component> PAGES = List.of(
            Component.literal(
                    "QitB Field Manual\n\n" +
                    "Guide to the Desolate Rifts — massive bioluminescent ocean trenches carved deep into the Overworld.\n\n" +
                    "Trial Chambers are blocked inside the Rift. Expect heavy darkness, deep-sea currents, and hostile swarms."
            ),
            Component.literal(
                    "Flora & Oxygen\n\n" +
                    "• Rift Floater: Floats >=5 blocks above terrain. Pop it for +3.5 air & Floater Membrane.\n" +
                    "• Void Kelp: Swaying trench kelp used in diving elixirs.\n" +
                    "• Rift Tendril: Grows upward from the seabed; used in armor & buoys."
            ),
            Component.literal(
                    "Waypoints & Tonics\n\n" +
                    "• Bioluminescent Buoy: Crafted from Membrane + Tendril + Riaftant Ore. Light 12 waypoint that restores air in 5m.\n" +
                    "• Hadal Breath Tonic: Membrane + Void Kelp + Bottle. Grants Water Breathing, Night Vision & Dolphin's Grace."
            ),
            Component.literal(
                    "Hadal Rift Gear\n\n" +
                    "• Mask: Underwater Night Vision + highlights hostiles (16m).\n" +
                    "• Shell: -30% aquatic/corrosive damage & dimmed aggro.\n" +
                    "• Greaves: +Swim Speed & bubble drag resistance.\n" +
                    "• Treads: Crouch to anchor on seabed."
            ),
            Component.literal(
                    "Hadal Veil & Sabre\n\n" +
                    "Full Set Bonus:\n" +
                    "• Steady air restore near light >= 7.\n" +
                    "• Press [G] for a 6m forward Blink (6s cooldown).\n\n" +
                    "Void-Trench Sabre:\n" +
                    "• Passive: Underwater mining speed + Dolphin's Grace.\n" +
                    "• Right-Click: Siphon Rift wave (pulls 3m, 4 magic dmg, +2 air/hit)."
            ),
            Component.literal(
                    "Loot & Structures\n\n" +
                    "• Salvage Crate: Common trench/ruin supplies.\n" +
                    "• Rift Relay Crate (Ships): Riaftant Ore, Diamonds, Tonics, Scrap!\n" +
                    "• Vault Relic Crate (Hidden Vault): 6-10 Ore, Scrap, Enchanted Apple, Upgrade Template, Totem/Trident chance!"
            ),
            Component.literal(
                    "Compasses & Wildlife\n\n" +
                    "• Salvage Sonar: Pings nearby crates.\n" +
                    "• Trench Compass: Real discovered Ships & nearby Vaults.\n" +
                    "• Vault Compass: Expensive compass locking Vaults up to 4000m.\n\n" +
                    "Tip: Popping floaters or opening crates alerts nearby Rift Piranha packs!"
            )
    );

    public static void open() {
        BookViewScreen.BookAccess access = new BookViewScreen.BookAccess(PAGES);
        Minecraft.getInstance().setScreen(new BookViewScreen(access));
    }

    private RiftGuideBookScreen() {}
}
EOF

cat > "$PKG_DIR/RiftGuideBookItem.java" << 'EOF'
package com.qitb.qitbcommand;

import com.qitb.qitbcommand.client.RiftGuideBookScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class RiftGuideBookItem extends Item {
    public RiftGuideBookItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            RiftGuideBookScreen.open();
        } else {
            level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.0F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Right-click to read all Desolate Rifts mechanics").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
EOF

# Register RIFT_GUIDE_BOOK in ModItems & ModCreativeTabs
python3 - "$PKG_DIR" << 'PYEOF'
import os, sys
pkg_dir = sys.argv[1]

mi = os.path.join(pkg_dir, "ModItems.java")
with open(mi, "r", encoding="utf-8") as f:
    s = f.read()
if "RIFT_GUIDE_BOOK" not in s:
    s = s[:s.rfind("}")] + """
    public static final DeferredItem<Item> RIFT_GUIDE_BOOK = ITEMS.register(
            "rift_guide_book",
            RiftGuideBookItem::new
    );
}
"""
    with open(mi, "w", encoding="utf-8") as f:
        f.write(s)
    print("  registered RIFT_GUIDE_BOOK in ModItems.java")

mt = os.path.join(pkg_dir, "ModCreativeTabs.java")
with open(mt, "r", encoding="utf-8") as f:
    s = f.read()
if "RIFT_GUIDE_BOOK" not in s:
    s = s.replace(
        "output.accept(ModItems.DISPATCH_DESK.get());",
        "output.accept(ModItems.RIFT_GUIDE_BOOK.get());\n                        output.accept(ModItems.DISPATCH_DESK.get());",
        1
    )
    with open(mt, "w", encoding="utf-8") as f:
        f.write(s)
    print("  added RIFT_GUIDE_BOOK to ModCreativeTabs.java")
PYEOF

# Guide Book texture, model, recipe, lang
python3 - "$ASSETS/textures/item/rift_guide_book.png" << 'PYEOF'
import struct, sys, zlib
path = sys.argv[1]
def write_png(p, w, h, px):
    raw = bytearray()
    for row in px:
        raw.append(0)
        for r,g,b,a in row: raw.extend((r,g,b,a))
    def ch(t,d): return struct.pack("!I", len(d))+t+d+struct.pack("!I", zlib.crc32(t+d)&0xFFFFFFFF)
    out = b"\x89PNG\r\n\x1a\n"+ch(b"IHDR",struct.pack("!IIBBBBB",w,h,8,6,0,0,0))+ch(b"IDAT",zlib.compress(bytes(raw),9))+ch(b"IEND",b"")
    with open(p,"wb") as f: f.write(out)
def hx(c):
    c=c.lstrip("#"); return (int(c[0:2],16),int(c[2:4],16),int(c[4:6],16),255)
T=(0,0,0,0); M0=hx("#363242"); M2=hx("#423d50"); M4=hx("#544f65"); V3=hx("#8c44c0"); V5=hx("#d890e8"); V6=hx("#f0c8f8"); PG=hx("#dfd8e8")
PAL={'.':T,'0':M0,'2':M2,'4':M4,'m':V3,'l':V5,'w':V6,'p':PG}
rows = [
    "................",
    "....000000000...",
    "...04222222240..",
    "..04222mwwm220..",
    "..02222lwwl220..",
    "..022222mm2220..",
    "..022222222220..",
    "..022222222220..",
    "..022222222220..",
    "..022222222220..",
    "..042222222240..",
    "..00pppppppp00..",
    "...0pppppppp0...",
    "....000000000...",
    "................",
    "................",
]
write_png(path, 16, 16, [[PAL[c] for c in r] for r in rows])
print("  generated rift_guide_book.png")
PYEOF

cat > "$ASSETS/models/item/rift_guide_book.json" << 'EOF'
{
  "parent": "minecraft:item/generated",
  "textures": {
    "layer0": "qitbcommand:item/rift_guide_book"
  }
}
EOF

cat > "$DATA/recipe/rift_guide_book.json" << 'EOF'
{
  "type": "minecraft:crafting_shapeless",
  "ingredients": [
    { "item": "minecraft:book" },
    { "item": "qitbcommand:void_kelp" }
  ],
  "result": { "id": "qitbcommand:rift_guide_book", "count": 1 }
}
EOF

python3 - "$ASSETS/lang/en_us.json" << 'PYEOF'
import json, sys
path = sys.argv[1]
with open(path, "r", encoding="utf-8") as f:
    lang = json.load(f)
lang["item.qitbcommand.rift_guide_book"] = "QitB Field Manual"
with open(path, "w", encoding="utf-8") as f:
    json.dump(lang, f, indent=2, ensure_ascii=False)
print("  updated en_us.json")
PYEOF

echo "==> Running ./gradlew build"
cd "$PROJECT_DIR"
./gradlew build