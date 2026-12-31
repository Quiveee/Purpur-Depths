package com.qitb.qitbcommand;

import com.qitb.qitbcommand.worldgen.RiftVaultSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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

import java.util.ArrayList;
import java.util.List;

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
            if (ModConfig.perPlayerVaultLoot.get()) {
                RiftVaultSavedData vaultData = RiftVaultSavedData.get(sl);
                RiftVaultSavedData.VaultEntry entry = vaultData.findNearestEntry(pos, 24.0D);
                if (entry != null) {
                    if (entry.claimedVaultPlayers().contains(player.getUUID())) {
                        player.displayClientMessage(Component.literal("§c✦ You have already claimed this Vault's relic reward!"), true);
                        return InteractionResult.sidedSuccess(false);
                    }
                    entry.claimedVaultPlayers().add(player.getUUID());
                    vaultData.setDirty();
                    giveRelicLootToPlayer(sl, pos, player);
                    player.displayClientMessage(Component.literal("§d✦ Claimed Overgrown Rift Vault Relic Reward!"), true);
                    return InteractionResult.sidedSuccess(true);
                }
            }
            dropRelicLoot(sl, pos);
            sl.setBlock(pos, state.getValue(WATERLOGGED)
                    ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            if (ModConfig.perPlayerVaultLoot.get()) {
                RiftVaultSavedData vaultData = RiftVaultSavedData.get(sl);
                RiftVaultSavedData.VaultEntry entry = vaultData.findNearestEntry(pos, 24.0D);
                if (entry != null && player != null) {
                    if (!entry.claimedVaultPlayers().contains(player.getUUID())) {
                        entry.claimedVaultPlayers().add(player.getUUID());
                        vaultData.setDirty();
                        giveRelicLootToPlayer(sl, pos, player);
                        player.displayClientMessage(Component.literal("§d✦ Claimed Overgrown Rift Vault Relic Reward!"), true);
                    }
                    return super.playerWillDestroy(level, pos, state, player);
                }
            }
            dropRelicLoot(sl, pos);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    private static void giveRelicLootToPlayer(ServerLevel sl, BlockPos pos, Player player) {
        RandomSource r = sl.random;
        List<ItemStack> loot = new ArrayList<>();
        loot.add(new ItemStack(ModItems.RIAFTANT_ORE.get(), 6 + r.nextInt(5)));
        loot.add(new ItemStack(Items.DIAMOND, 4 + r.nextInt(3)));
        loot.add(new ItemStack(Items.NETHERITE_SCRAP, 2 + r.nextInt(2)));
        loot.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
        loot.add(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1));
        loot.add(new ItemStack(ModItems.HADAL_TONIC.get(), 2));
        loot.add(new ItemStack(ModItems.RIFT_BUOY.get(), 2));
        loot.add(new ItemStack(Items.GOLD_BLOCK, 1 + r.nextInt(2)));
        loot.add(new ItemStack(Items.EXPERIENCE_BOTTLE, 6 + r.nextInt(7)));
        if (r.nextFloat() < 0.50F) {
            loot.add(new ItemStack(Items.TOTEM_OF_UNDYING, 1));
        }
        if (r.nextFloat() < 0.35F) {
            loot.add(new ItemStack(Items.TRIDENT, 1));
        }
        for (ItemStack stack : loot) {
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }
        sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5D, pos.getY() + 0.8D, pos.getZ() + 0.5D, 28, 0.5, 0.5, 0.5, 0.14);
        sl.sendParticles(ParticleTypes.PORTAL, pos.getX() + 0.5D, pos.getY() + 0.7D, pos.getZ() + 0.5D, 24, 0.45, 0.45, 0.45, 0.15);
        sl.playSound(null, pos, SoundEvents.TOTEM_USE, SoundSource.BLOCKS, 0.55F, 1.15F);
        sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.85F, 1.25F);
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
