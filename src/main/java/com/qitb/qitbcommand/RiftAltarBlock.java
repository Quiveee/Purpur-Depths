package com.qitb.qitbcommand;

import com.qitb.qitbcommand.client.CombatFxClient;
import com.qitb.qitbcommand.entity.RiftKrakenEntity;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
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

    private static final long ACTIVE_PULSE_INTERVAL = 24L;
    private static final long DORMANT_PULSE_INTERVAL = 80L;
    private static final long WARNING_INTERVAL = 140L;
    private static final double WARNING_RADIUS = 22.0D;

    // Client-side visual pacing is per block position; these maps are never touched on a server.
    private static final Map<BlockPos, Long> LAST_FX_TICK = new HashMap<>();
    private static final Map<BlockPos, Long> LAST_WARNING_TICK = new HashMap<>();

    public record AltarKey(ResourceKey<Level> dimension, long posLong) {}
    private static final Set<AltarKey> ACTIVE_ALTARS = ConcurrentHashMap.newKeySet();

    public static Set<AltarKey> getActiveAltars() {
        return Collections.unmodifiableSet(ACTIVE_ALTARS);
    }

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
            ACTIVE_ALTARS.remove(new AltarKey(level.dimension(), pos.asLong()));
            level.sendParticles(ParticleTypes.SOUL,
                    pos.getX() + 0.5D, pos.getY() + 1.1D, pos.getZ() + 0.5D,
                    22, 0.45D, 0.5D, 0.45D, 0.04D);
            level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),
                    SoundSource.BLOCKS, 1.0F, 0.7F);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (level instanceof ServerLevel sl) {
                ACTIVE_ALTARS.remove(new AltarKey(sl.dimension(), pos.asLong()));
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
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
        if (!level.isClientSide) {
            return;
        }
        double cx = pos.getX() + 0.5D;
        double cy = pos.getY() + 1.05D;
        double cz = pos.getZ() + 0.5D;
        long gameTime = level.getGameTime();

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
            if (random.nextInt(6) == 0) {
                level.addParticle(ParticleTypes.GLOW,
                        cx + (random.nextDouble() - 0.5D) * 0.8D,
                        cy + random.nextDouble() * 0.5D,
                        cz + (random.nextDouble() - 0.5D) * 0.8D,
                        0.0D, 0.04D, 0.0D);
            }

            Long lastPulse = LAST_FX_TICK.get(pos);
            if (lastPulse == null || gameTime - lastPulse >= ACTIVE_PULSE_INTERVAL) {
                LAST_FX_TICK.put(pos, gameTime);
                CombatFxClient.spawnShockwaveRing(cx, pos.getY() + 0.18D, cz,
                        1.1F, 5.8F, 1.05F,
                        CombatFxClient.RIFT_MAGENTA, CombatFxClient.VOID_CYAN,
                        0.34F, 26, true);
                long pulsePhase = gameTime / ACTIVE_PULSE_INTERVAL;
                if (pulsePhase % 2L == 0L) {
                    CombatFxClient.spawnGlowHalo(cx, cy, cz,
                            1.0F, 3.8F,
                            CombatFxClient.CORE_FLASH, CombatFxClient.RIFT_MAGENTA,
                            0.30F, 22);
                }
                if (pulsePhase % 4L == 0L) {
                    CombatFxClient.spawnRiftPillar(cx, pos.getY(), cz,
                            0.45F, 0.18F, 4.2F,
                            CombatFxClient.RIFT_MAGENTA, CombatFxClient.VOID_CYAN,
                            0.24F, 28);
                }
            }

            Long lastWarning = LAST_WARNING_TICK.get(pos);
            if (lastWarning == null || gameTime - lastWarning >= WARNING_INTERVAL) {
                LAST_WARNING_TICK.put(pos, gameTime);
                Player nearby = level.getNearestPlayer(cx, cy, cz, WARNING_RADIUS, false);
                if (nearby != null) {
                    level.playLocalSound(cx, cy, cz,
                            SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS,
                            0.28F, 0.52F, false);
                    nearby.displayClientMessage(
                            Component.literal("§5✦ Rift Altar active — Rift Kraken anchored nearby"), true);
                }
            }
        } else {
            if (random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.WHITE_ASH,
                        cx + (random.nextDouble() - 0.5D) * 1.0D,
                        pos.getY() + 0.12D + random.nextDouble() * 0.28D,
                        cz + (random.nextDouble() - 0.5D) * 1.0D,
                        (random.nextDouble() - 0.5D) * 0.02D,
                        0.008D + random.nextDouble() * 0.012D,
                        (random.nextDouble() - 0.5D) * 0.02D);
            }
            if (random.nextInt(5) == 0) {
                level.addParticle(ParticleTypes.PORTAL,
                        cx + (random.nextDouble() - 0.5D) * 0.6D,
                        cy + 0.1D,
                        cz + (random.nextDouble() - 0.5D) * 0.6D,
                        (random.nextDouble() - 0.5D) * 0.1D,
                        0.05D,
                        (random.nextDouble() - 0.5D) * 0.1D);
            }
            if (random.nextInt(8) == 0) {
                level.addParticle(ParticleTypes.WARPED_SPORE,
                        cx + (random.nextDouble() - 0.5D) * 0.8D,
                        pos.getY() + 0.2D + random.nextDouble() * 0.5D,
                        cz + (random.nextDouble() - 0.5D) * 0.8D,
                        0.0D, 0.012D, 0.0D);
            }

            Long lastPulse = LAST_FX_TICK.get(pos);
            if (lastPulse == null || gameTime - lastPulse >= DORMANT_PULSE_INTERVAL) {
                LAST_FX_TICK.put(pos, gameTime);
                CombatFxClient.spawnGlowHalo(cx, pos.getY() + 0.35D, cz,
                        0.8F, 3.0F,
                        CombatFxClient.DEEP_PURPLE, CombatFxClient.ABYSS_TEAL,
                        0.14F, 54);
                CombatFxClient.spawnShockwaveRing(cx, pos.getY() + 0.12D, cz,
                        0.55F, 2.6F, 0.85F,
                        CombatFxClient.DEEP_PURPLE, CombatFxClient.ABYSS_TEAL,
                        0.18F, 42, false);
            }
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
                ACTIVE_ALTARS.add(new AltarKey(sl.dimension(), pos.asLong()));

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
