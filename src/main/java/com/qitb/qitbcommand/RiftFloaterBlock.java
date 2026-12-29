package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftFloaterBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(3.0D, 3.0D, 3.0D, 13.0D, 14.0D, 13.0D);

    public RiftFloaterBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(0.25F, 0.4F)
                .sound(SoundType.WART_BLOCK)
                .lightLevel(s -> 8)
                .noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, Boolean.TRUE));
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
        boolean inWater = ctx.getLevel().getFluidState(ctx.getClickedPos()).is(Fluids.WATER);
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
            state = state.setValue(WATERLOGGED, Boolean.TRUE);
        }
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && entity instanceof Player player
                && state.getValue(WATERLOGGED)
                && player.tickCount % 12 == 0
                && player.getAirSupply() < player.getMaxAirSupply()) {
            player.setAirSupply(Math.min(player.getMaxAirSupply(), player.getAirSupply() + 18));
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.BUBBLE_POP, player.getX(), player.getEyeY(), player.getZ(), 3, 0.2, 0.2, 0.2, 0.03);
            }
        }
        super.entityInside(state, level, pos, entity);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            double cx = pos.getX() + 0.5D;
            double cy = pos.getY() + 0.5D;
            double cz = pos.getZ() + 0.5D;
            sl.sendParticles(ParticleTypes.BUBBLE_POP, cx, cy, cz, 18, 0.45, 0.45, 0.45, 0.08);
            sl.sendParticles(ParticleTypes.PORTAL, cx, cy, cz, 14, 0.35, 0.35, 0.35, 0.12);
            sl.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.9F, 0.85F);

            // Refill 3.5 bubbles (~105 air) + gentle upward buoyancy lift for nearby players
            for (Player nearby : sl.getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(pos).inflate(4.5D))) {
                nearby.setAirSupply(Math.min(nearby.getMaxAirSupply(), nearby.getAirSupply() + 105));
                if (nearby.isInWater()) {
                    nearby.setDeltaMovement(nearby.getDeltaMovement().add(0.0D, 0.26D, 0.0D));
                    nearby.hurtMarked = true;
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.isClientSide || !state.getValue(WATERLOGGED)) return;
        double cx = pos.getX() + 0.5D + (random.nextDouble() - 0.5D) * 0.55D;
        double cy = pos.getY() + 0.2D + random.nextDouble() * 0.7D;
        double cz = pos.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 0.55D;
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.BUBBLE, cx, cy, cz, 0.0D, 0.03D, 0.0D);
        }
        if (random.nextInt(7) == 0) {
            level.addParticle(ParticleTypes.REVERSE_PORTAL, cx, cy - 0.15D, cz, 0.0D, 0.015D, 0.0D);
        }
    }
}
