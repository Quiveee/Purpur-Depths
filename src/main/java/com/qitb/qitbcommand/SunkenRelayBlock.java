package com.qitb.qitbcommand;


import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Random;

public class SunkenRelayBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final Random RNG = new Random();

    public SunkenRelayBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(2.5f, 6.0f)
                .sound(SoundType.METAL)
                .noOcclusion()
                .lightLevel(s -> 15));
        this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, Boolean.FALSE));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        long time = level.getGameTime();
        int depth = Mth.clamp(level.getSeaLevel() - pos.getY(), 0, 192);
        double depthScale = 1.0D + depth / 100.0D;
        double pulse = 0.5D + 0.5D * Math.sin(time * 0.11D);

        if (time % 4L == 0L) {
            level.addParticle(ParticleTypes.GLOW,
                    pos.getX() + 0.5D + random.nextGaussian() * 0.2D,
                    pos.getY() + 0.7D + pulse * 0.3D,
                    pos.getZ() + 0.5D + random.nextGaussian() * 0.2D,
                    0.0D, 0.012D * depthScale, 0.0D);
        }

        if (random.nextFloat() < 0.22F + (float)(pulse * 0.15D)) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                    pos.getX() + 0.5D + Math.cos(angle) * 0.35D,
                    pos.getY() + 0.7D + random.nextDouble() * 0.5D,
                    pos.getZ() + 0.5D + Math.sin(angle) * 0.35D,
                    Math.cos(angle) * 0.015D,
                    0.01D * depthScale,
                    Math.sin(angle) * 0.015D);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            sl.playSound(null, pos, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 1.0f, 1.0f);
            sl.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8f, 1.3f);
            sl.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 26, 0.6, 0.6, 0.6, 0.05);
            sl.destroyBlock(pos, false);

            sp.giveExperiencePoints(80);
            give(sp, new ItemStack(ModItems.CAPTAINS_LOG.get()));
            give(sp, new ItemStack(Items.DIAMOND, 2 + RNG.nextInt(3)));
            give(sp, new ItemStack(Items.IRON_INGOT, 8 + RNG.nextInt(9)));
            give(sp, new ItemStack(Items.COPPER_INGOT, 12 + RNG.nextInt(12)));
            give(sp, new ItemStack(Items.REDSTONE, 14 + RNG.nextInt(10)));
            give(sp, new ItemStack(Items.PRISMARINE_CRYSTALS, 6 + RNG.nextInt(6)));

            int rare = RNG.nextInt(100);
            if (rare < 35) {
                give(sp, new ItemStack(ModItems.TIDEBREAKER.get()));
                sp.sendSystemMessage(Component.literal("[Sunken Relay] Signal decoded! Recovered the TIDEBREAKER!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            } else if (rare < 60) {
                give(sp, new ItemStack(ModItems.RECALL_BEACON.get()));
                sp.sendSystemMessage(Component.literal("[Sunken Relay] Signal decoded! Salvaged an Emergency Recall Beacon!").withStyle(ChatFormatting.GOLD));
            } else if (rare < 75) {
                give(sp, new ItemStack(ModItems.ABYSSAL_CHARM.get()));
                sp.sendSystemMessage(Component.literal("[Sunken Relay] Signal decoded! Salvaged an Abyssal Dive Charm!").withStyle(ChatFormatting.AQUA));
            } else if (rare < 88) {
                give(sp, new ItemStack(Items.HEART_OF_THE_SEA, 1));
                sp.sendSystemMessage(Component.literal("[Sunken Relay] Signal decoded! Recovered a Heart of the Sea!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            } else {
                give(sp, new ItemStack(Items.GOLDEN_APPLE, 2));
                sp.sendSystemMessage(Component.literal("[Sunken Relay] Black-box decoded! Recovered high-value relay salvage.").withStyle(ChatFormatting.AQUA));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void give(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) {
            sp.drop(stack, false);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        boolean inWater = ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER;
        return this.defaultBlockState().setValue(WATERLOGGED, inWater);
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
        } else if (neighborState.getFluidState().is(Fluids.WATER)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            return state.setValue(WATERLOGGED, Boolean.TRUE);
        }
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }
}
