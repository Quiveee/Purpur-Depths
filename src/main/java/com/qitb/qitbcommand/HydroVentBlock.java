package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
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

import java.util.Random;

public class HydroVentBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final Random RNG = new Random();
    private static final int MAX_PLUME_HEIGHT = 16;

    public HydroVentBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(2.5f, 6.0f)
                .sound(SoundType.BASALT)
                .lightLevel(s -> 12)
                .noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, Boolean.FALSE));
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

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.isClientSide) return;

        boolean submerged = state.getValue(WATERLOGGED) || level.getFluidState(pos).is(FluidTags.WATER);
        BlockPos mouthPos = pos.above();
        FluidState mouthFluid = level.getFluidState(mouthPos);
        BlockState mouthState = level.getBlockState(mouthPos);
        if (!submerged || !mouthFluid.is(FluidTags.WATER) || !mouthState.getCollisionShape(level, mouthPos).isEmpty()) {
            return;
        }

        double mouthY = pos.getY() + 1.65;
        int openWaterBlocks = 0;
        for (int dy = 1; dy <= MAX_PLUME_HEIGHT; dy++) {
            BlockPos checkPos = pos.above(dy);
            FluidState fs = level.getFluidState(checkPos);
            BlockState bs = level.getBlockState(checkPos);
            if (!fs.is(FluidTags.WATER) || !bs.getCollisionShape(level, checkPos).isEmpty()) {
                break;
            }
            openWaterBlocks++;
        }

        double waterCeilingY = pos.getY() + 1.0 + openWaterBlocks;
        double maxSpawnY = waterCeilingY - 0.35;
        if (maxSpawnY <= mouthY - 0.1) {
            return;
        }

        double availableHeight = Math.max(0.0, waterCeilingY - mouthY);
        double scaledVelY = Math.min(0.06, Math.max(0.015, availableHeight * 0.008));

        double cx = pos.getX() + 0.5;
        double cz = pos.getZ() + 0.5;

        double ox = (random.nextDouble() - 0.5) * 0.16;
        double oz = (random.nextDouble() - 0.5) * 0.16;
        level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, cx + ox, mouthY, cz + oz, 0.0, scaledVelY, 0.0);

        int extraPuffs = Math.min(3, Math.max(1, openWaterBlocks / 3));
        for (int i = 0; i < extraPuffs; i++) {
            double t = random.nextDouble();
            double py = mouthY + t * (maxSpawnY - mouthY);
            if (py >= maxSpawnY) continue;

            double spread = 0.12 + t * 0.25;
            double px = cx + (random.nextDouble() - 0.5) * spread;
            double pz = cz + (random.nextDouble() - 0.5) * spread;
            double remaining = Math.max(0.0, maxSpawnY - py);
            double puffVelY = Math.min(0.045, Math.max(0.01, remaining * 0.008));

            level.addParticle(
                    random.nextBoolean() ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.LARGE_SMOKE,
                    px, py, pz,
                    0.0, puffVelY, 0.0
            );
        }
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!entity.isSteppingCarefully() && entity instanceof LivingEntity le) {
            le.hurt(level.damageSources().hotFloor(), 1.0f);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            sl.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 1.1f);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 16, 0.35, 0.5, 0.35, 0.04);
            sl.destroyBlock(pos, false);

            sp.giveExperiencePoints(25);
            give(sp, new ItemStack(Items.COAL, 4 + RNG.nextInt(5)));
            give(sp, new ItemStack(Items.GUNPOWDER, 2 + RNG.nextInt(4)));
            give(sp, new ItemStack(Items.REDSTONE, 4 + RNG.nextInt(5)));

            int bonus = RNG.nextInt(100);
            if (bonus < 20) {
                give(sp, new ItemStack(Items.MAGMA_CREAM, 1 + RNG.nextInt(2)));
            } else if (bonus < 45) {
                give(sp, new ItemStack(Items.QUARTZ, 3 + RNG.nextInt(4)));
            } else if (bonus < 55) {
                give(sp, new ItemStack(Items.OBSIDIAN, 1 + RNG.nextInt(2)));
            }
            sp.displayClientMessage(Component.literal("§6[Thermal Vent] §fHarvested deep-sea minerals!"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void give(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) sp.drop(stack, false);
    }
}
