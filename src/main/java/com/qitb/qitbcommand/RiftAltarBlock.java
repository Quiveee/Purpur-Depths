package com.qitb.qitbcommand;

import com.qitb.qitbcommand.entity.RiftKrakenEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Central anchor altar inside the Desolate Rifts Kraken Arena.
 * Offer a Rift Core to awaken and summon the anchored Rift Kraken.
 * Automatically resets to dormant when the Kraken is slain or removed.
 */
public class RiftAltarBlock extends Block implements SimpleWaterloggedBlock {

    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private static final VoxelShape BASE_SHAPE = Shapes.or(
            Block.box(1.0D, 0.0D, 1.0D, 15.0D, 4.0D, 15.0D),
            Block.box(2.5D, 4.0D, 2.5D, 13.5D, 11.0D, 13.5D),
            Block.box(1.5D, 11.0D, 1.5D, 14.5D, 14.0D, 14.5D)
    );

    public RiftAltarBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(ACTIVE, false)
                .setValue(WATERLOGGED, false));
    }

    public static boolean isActive(BlockState state) {
        return state.hasProperty(ACTIVE) && state.getValue(ACTIVE);
    }

    /**
     * Powers down the Rift Altar at {@code pos} if it is still present and active.
     */
    public static void deactivateAt(ServerLevel level, BlockPos pos) {
        if (pos == null || !level.isLoaded(pos)) return;
        BlockState state = level.getBlockState(pos);
        if (state.is(ModBlocks.RIFT_ALTAR.get()) && state.getValue(ACTIVE)) {
            level.setBlock(pos, state.setValue(ACTIVE, false), 3);
            level.sendParticles(ParticleTypes.SOUL,
                    pos.getX() + 0.5D, pos.getY() + 1.1D, pos.getZ() + 0.5D,
                    22, 0.45D, 0.5D, 0.45D, 0.04D);
            level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),
                    SoundSource.BLOCKS, 1.0F, 0.7F);
        }
    }

    private static boolean hasLiveKrakenNear(ServerLevel level, BlockPos pos) {
        AABB box = new AABB(pos).inflate(40.0D);
        List<RiftKrakenEntity> found = level.getEntitiesOfClass(RiftKrakenEntity.class, box,
                k -> k.isAlive() && !k.isRemoved());
        return !found.isEmpty();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        FluidState fluid = ctx.getLevel().getFluidState(ctx.getClickedPos());
        return this.defaultBlockState()
                .setValue(ACTIVE, false)
                .setValue(WATERLOGGED, fluid.getType() == Fluids.WATER);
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
        return BASE_SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double cx = pos.getX() + 0.5D;
        double cy = pos.getY() + 1.05D;
        double cz = pos.getZ() + 0.5D;
        if (state.getValue(ACTIVE)) {
            if (random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.REVERSE_PORTAL,
                        cx + (random.nextDouble() - 0.5D) * 0.7D,
                        cy + random.nextDouble() * 0.6D,
                        cz + (random.nextDouble() - 0.5D) * 0.7D,
                        0.0D, 0.08D, 0.0D);
            }
            if (random.nextInt(4) == 0) {
                level.addParticle(ParticleTypes.END_ROD,
                        cx + (random.nextDouble() - 0.5D) * 0.5D,
                        cy + 0.2D,
                        cz + (random.nextDouble() - 0.5D) * 0.5D,
                        0.0D, 0.05D, 0.0D);
            }
        } else if (random.nextInt(5) == 0) {
            level.addParticle(ParticleTypes.PORTAL,
                    cx + (random.nextDouble() - 0.5D) * 0.6D,
                    cy + 0.1D,
                    cz + (random.nextDouble() - 0.5D) * 0.6D,
                    (random.nextDouble() - 0.5D) * 0.1D,
                    0.05D,
                    (random.nextDouble() - 0.5D) * 0.1D);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
                                              BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        if (stack.is(ModItems.RIFT_CORE.get())) {
            if (!level.isClientSide && level instanceof ServerLevel sl) {
                if (hasLiveKrakenNear(sl, pos)) {
                    player.displayClientMessage(
                            Component.literal("§c✦ A Rift Kraken is already anchored to this altar!"), true);
                    return ItemInteractionResult.CONSUME;
                }

                // Clear stale active state if no Kraken is alive, then summon a fresh anchored boss
                RiftKrakenEntity kraken = ModEntities.RIFT_KRAKEN.get().create(sl);
                if (kraken == null) {
                    return ItemInteractionResult.FAIL;
                }

                level.setBlock(pos, state.setValue(ACTIVE, true), 3);

                double sx = pos.getX() + 0.5D;
                double sy = pos.getY() + 1.4D;
                double sz = pos.getZ() + 0.5D;
                kraken.moveTo(sx, sy, sz, player.getYRot() + 180.0F, 0.0F);
                kraken.setAnchorPos(pos);
                kraken.beginSummonIntro();
                sl.addFreshEntity(kraken);

                // Dramatic summoning spectacle
                sl.playSound(null, pos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.1F, 0.62F);
                sl.playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.9F, 0.72F);
                sl.playSound(null, pos, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 1.2F, 0.65F);

                for (int i = 0; i < 36; i++) {
                    double angle = (Math.PI * 2.0D * i) / 36.0D;
                    double rx = sx + Math.cos(angle) * 2.4D;
                    double rz = sz + Math.sin(angle) * 2.4D;
                    sl.sendParticles(ParticleTypes.REVERSE_PORTAL, rx, pos.getY() + 1.1D, rz,
                            2, 0.1D, 0.5D, 0.1D, 0.15D);
                    sl.sendParticles(ParticleTypes.END_ROD, rx, pos.getY() + 1.4D, rz,
                            1, 0.05D, 0.3D, 0.05D, 0.06D);
                }
                sl.sendParticles(ParticleTypes.SQUID_INK, sx, sy + 1.2D, sz, 45, 2.0D, 1.8D, 2.0D, 0.08D);
                sl.sendParticles(ParticleTypes.DRAGON_BREATH, sx, sy + 1.0D, sz, 55, 2.2D, 1.8D, 2.2D, 0.06D);

                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }

                AABB notifyBox = new AABB(pos).inflate(48.0D);
                for (Player nearby : sl.getEntitiesOfClass(Player.class, notifyBox)) {
                    nearby.displayClientMessage(
                            Component.literal("§5✦ The Rift Altar awakens — the Rift Kraken rises!"), true);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            if (state.getValue(ACTIVE)) {
                if (hasLiveKrakenNear(sl, pos)) {
                    player.displayClientMessage(
                            Component.literal("§5✦ Rift Altar Resonating — Defeat the anchored Rift Kraken"), true);
                } else {
                    // Self-heal if boss vanished via unexpected removal
                    level.setBlock(pos, state.setValue(ACTIVE, false), 3);
                    player.displayClientMessage(
                            Component.literal("§7Altar dormant — Offer a Rift Core to summon the Rift Kraken"), true);
                }
            } else {
                player.displayClientMessage(
                        Component.literal("§7Offer a Rift Core to summon the Rift Kraken"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
