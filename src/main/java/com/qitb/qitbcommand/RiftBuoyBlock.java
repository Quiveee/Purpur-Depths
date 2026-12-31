package com.qitb.qitbcommand;

import com.qitb.qitbcommand.worldgen.RiftShipSavedData;
import com.qitb.qitbcommand.worldgen.RiftVaultSavedData;
import com.qitb.qitbcommand.worldgen.TrenchPylonSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftBuoyBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(4.0D, 2.0D, 4.0D, 12.0D, 14.0D, 12.0D);

    public RiftBuoyBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(1.0F, 2.0F)
                .sound(SoundType.LANTERN)
                .lightLevel(s -> 12)
                .noOcclusion()
                .randomTicks());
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
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide) {
            level.scheduleTick(pos, this, 20);
        }
    }

    public static BlockPos findNearestTarget(ServerLevel level, BlockPos pos) {
        BlockPos nearest = null;
        double bestDistSq = Double.MAX_VALUE;

        for (BlockPos p : TrenchPylonSavedData.get(level).getAll()) {
            double d2 = pos.distSqr(p);
            if (d2 < bestDistSq) {
                bestDistSq = d2;
                nearest = p;
            }
        }

        BlockPos ship = RiftShipSavedData.get(level).findNearest(pos, 4000.0D);
        if (ship != null) {
            double d2 = pos.distSqr(ship);
            if (d2 < bestDistSq) {
                bestDistSq = d2;
                nearest = ship;
            }
        }

        BlockPos vault = RiftVaultSavedData.get(level).findNearest(pos, 4000.0D);
        if (vault != null) {
            double d2 = pos.distSqr(vault);
            if (d2 < bestDistSq) {
                bestDistSq = d2;
                nearest = vault;
            }
        }

        return nearest;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
                                              BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            BlockPos target = findNearestTarget(sl, pos);
            if (target != null) {
                int distM = (int) Math.sqrt(pos.distSqr(target));
                player.displayClientMessage(
                        Component.literal("§b✦ Buoy Resonance — Nearest Structure/Vault ~" + distM + "m away (Y=" + target.getY() + ")"), true);
                sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 1.15F);

                Vec3 start = new Vec3(pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5);
                Vec3 end = new Vec3(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
                Vec3 dir = end.subtract(start).normalize();
                double maxD = Math.min(12.0, start.distanceTo(end));
                for (double d = 1.0; d <= maxD; d += 1.5) {
                    Vec3 p = start.add(dir.scale(d));
                    sl.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.01);
                }
            } else {
                player.displayClientMessage(
                        Component.literal("§7Buoy Resonance — No target detected nearby"), true);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            BlockPos target = findNearestTarget(sl, pos);
            if (target != null) {
                int distM = (int) Math.sqrt(pos.distSqr(target));
                player.displayClientMessage(
                        Component.literal("§b✦ Buoy Resonance — Nearest Target ~" + distM + "m away (Y=" + target.getY() + ")"), true);
                sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.85F, 1.1F);

                Vec3 start = new Vec3(pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5);
                Vec3 end = new Vec3(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
                Vec3 dir = end.subtract(start).normalize();
                double maxD = Math.min(12.0, start.distanceTo(end));
                for (double d = 1.0; d <= maxD; d += 1.5) {
                    Vec3 p = start.add(dir.scale(d));
                    sl.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.01);
                }
            } else {
                player.displayClientMessage(
                        Component.literal("§7Buoy Resonance — No target detected nearby"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(WATERLOGGED)) {
            for (Player player : level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(5.0D))) {
                if (player.isUnderWater() && player.getAirSupply() < player.getMaxAirSupply()) {
                    player.setAirSupply(Math.min(player.getMaxAirSupply(), player.getAirSupply() + 30));
                    level.sendParticles(ParticleTypes.BUBBLE_POP, player.getX(), player.getEyeY(), player.getZ(), 2, 0.2, 0.2, 0.2, 0.02);
                }
            }
            if (level.getGameTime() % 80L == 0L) {
                BlockPos target = findNearestTarget(level, pos);
                if (target != null) {
                    Vec3 start = new Vec3(pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5);
                    Vec3 end = new Vec3(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
                    Vec3 dir = end.subtract(start).normalize();
                    Vec3 p = start.add(dir.scale(2.0));
                    level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 2, 0.05, 0.05, 0.05, 0.01);
                }
            }
        }
        level.scheduleTick(pos, this, 20);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.isClientSide) return;
        double cx = pos.getX() + 0.5D;
        double cy = pos.getY() + 0.85D;
        double cz = pos.getZ() + 0.5D;
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.END_ROD,
                    cx + (random.nextDouble() - 0.5D) * 0.2D,
                    cy,
                    cz + (random.nextDouble() - 0.5D) * 0.2D,
                    0.0D, 0.06D, 0.0D);
        }
        if (state.getValue(WATERLOGGED) && random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP,
                    cx + (random.nextDouble() - 0.5D) * 0.35D,
                    cy + 0.1D,
                    cz + (random.nextDouble() - 0.5D) * 0.35D,
                    0.0D, 0.08D, 0.0D);
        }
    }
}
