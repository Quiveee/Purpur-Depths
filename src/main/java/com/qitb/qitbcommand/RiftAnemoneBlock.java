package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

public class RiftAnemoneBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 10.0, 14.0);

    public RiftAnemoneBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(0.7f, 1.2f)
                .sound(SoundType.CORAL_BLOCK)
                .lightLevel(s -> 10)
                .noCollission()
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
        BlockState candidate = this.defaultBlockState().setValue(WATERLOGGED, inWater);
        return candidate.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? candidate : null;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return Block.canSupportCenter(level, below, Direction.UP)
                || level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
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
        if (dir == Direction.DOWN && !state.canSurvive(level, pos)) {
            return state.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.isClientSide) return;

        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.65;
        double cz = pos.getZ() + 0.5;

        double ox = (random.nextDouble() - 0.5) * 0.7;
        double oz = (random.nextDouble() - 0.5) * 0.7;
        level.addParticle(
                random.nextBoolean() ? ParticleTypes.PORTAL : ParticleTypes.REVERSE_PORTAL,
                cx + ox, cy + random.nextDouble() * 0.5, cz + oz,
                0.0, 0.025, 0.0
        );

        if (random.nextInt(4) != 0) return;
        Player nearest = level.getNearestPlayer(cx, cy, cz, 4.0, false);
        if (nearest == null) return;

        Vec3 target = findNearestRiftTarget(level, pos, 36);
        if (target == null) return;

        Vec3 dir = target.subtract(cx, cy, cz).normalize().scale(0.14);
        for (int i = 0; i < 3; i++) {
            double jx = (random.nextDouble() - 0.5) * 0.2;
            double jy = (random.nextDouble() - 0.5) * 0.2;
            double jz = (random.nextDouble() - 0.5) * 0.2;
            level.addParticle(ParticleTypes.REVERSE_PORTAL, cx + jx, cy + jy, cz + jz, dir.x, dir.y + 0.02, dir.z);
        }
    }

    private static Vec3 findNearestRiftTarget(Level level, BlockPos origin, int radius) {
        Vec3 bestPos = null;
        double bestDistSq = radius * radius;
        Vec3 center = Vec3.atCenterOf(origin);

        List<LivingEntity> entities = level.getEntitiesOfClass(
                LivingEntity.class,
                new AABB(origin).inflate(radius),
                e -> e.getClass().getSimpleName().equals("RiftSharkEntity")
        );
        for (LivingEntity e : entities) {
            double dSq = e.position().distanceToSqr(center);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                bestPos = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
            }
        }

        int step = 2;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx += step) {
            for (int dz = -radius; dz <= radius; dz += step) {
                if (dx * dx + dz * dz >= bestDistSq) continue;
                for (int dy = -12; dy <= 12; dy += step) {
                    mp.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    if (level.getBlockState(mp).getBlock() instanceof SunkenRelayBlock) {
                        double dSq = dx * dx + dy * dy + dz * dz;
                        if (dSq < bestDistSq) {
                            bestDistSq = dSq;
                            bestPos = Vec3.atCenterOf(mp);
                        }
                    }
                }
            }
        }
        return bestPos;
    }
}
