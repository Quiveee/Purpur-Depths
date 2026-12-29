package com.qitb.qitbcommand;

import com.mojang.math.Transformation;
import com.qitb.qitbcommand.entity.RiftPiranhaEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

public class ThermalFlareItem extends Item {
    private static final int FLARE_LIFETIME_TICKS = 240;
    private static final int LIGHT_LEVEL = 13;
    private static final int REPEL_INTERVAL_TICKS = 15;
    private static final double REPEL_RADIUS = 7.0;

    public ThermalFlareItem() {
        super(new Item.Properties().stacksTo(16).rarity(Rarity.COMMON));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            Vec3 look = player.getLookAngle().normalize();
            Vec3 spawnPos = player.getEyePosition().add(look.scale(0.65));

            Display.BlockDisplay display = EntityType.BLOCK_DISPLAY.create(serverLevel);
            if (display != null) {
                display.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, player.getYRot(), player.getXRot());
                display.setBlockState(Blocks.SHROOMLIGHT.defaultBlockState());
                display.setTransformation(new Transformation(
                        new Vector3f(-0.175f, -0.175f, -0.175f),
                        new Quaternionf(),
                        new Vector3f(0.35f, 0.35f, 0.35f),
                        new Quaternionf()
                ));
                display.setTransformationInterpolationDuration(2);
                display.setTransformationInterpolationDelay(0);
                display.setNoGravity(true);
                serverLevel.addFreshEntity(display);

                Vec3 initialVelocity = look.scale(0.72).add(0.0, 0.12, 0.0);
                FlareManager.spawn(serverLevel.dimension(), display.getUUID(), spawnPos, initialVelocity);
            }

            serverLevel.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.FIRECHARGE_USE,
                    SoundSource.PLAYERS,
                    0.55f,
                    1.25f + serverLevel.random.nextFloat() * 0.2f
            );

            player.getCooldowns().addCooldown(this, 10);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private static final class ActiveFlare {
        final ResourceKey<Level> dimension;
        final UUID displayUuid;
        double x;
        double y;
        double z;
        double vx;
        double vy;
        double vz;
        int age;
        boolean settled;
        BlockPos lightPos;
        BlockState savedBlockState;

        ActiveFlare(ResourceKey<Level> dimension, UUID displayUuid, Vec3 pos, Vec3 vel) {
            this.dimension = dimension;
            this.displayUuid = displayUuid;
            this.x = pos.x;
            this.y = pos.y;
            this.z = pos.z;
            this.vx = vel.x;
            this.vy = vel.y;
            this.vz = vel.z;
        }
    }

    @EventBusSubscriber(modid = QitBCommandMod.MODID, bus = EventBusSubscriber.Bus.GAME)
    public static final class FlareManager {
        private static final List<ActiveFlare> ACTIVE_FLARES = new ArrayList<>();

        private FlareManager() {}

        static void spawn(ResourceKey<Level> dimension, UUID displayUuid, Vec3 pos, Vec3 vel) {
            ACTIVE_FLARES.add(new ActiveFlare(dimension, displayUuid, pos, vel));
        }

        @SubscribeEvent
        public static void onServerTick(ServerTickEvent.Post event) {
            if (ACTIVE_FLARES.isEmpty()) {
                return;
            }
            MinecraftServer server = event.getServer();
            Iterator<ActiveFlare> iterator = ACTIVE_FLARES.iterator();
            while (iterator.hasNext()) {
                ActiveFlare flare = iterator.next();
                ServerLevel level = server.getLevel(flare.dimension);
                if (level == null) {
                    iterator.remove();
                    continue;
                }

                flare.age++;
                if (flare.age >= FLARE_LIFETIME_TICKS) {
                    cleanupFlare(level, flare);
                    iterator.remove();
                    continue;
                }

                var entity = level.getEntity(flare.displayUuid);
                if (!(entity instanceof Display.BlockDisplay display) || !display.isAlive()) {
                    restoreLight(level, flare);
                    iterator.remove();
                    continue;
                }

                if (!flare.settled) {
                    BlockPos curPos = BlockPos.containing(flare.x, flare.y, flare.z);
                    boolean inWater = level.getFluidState(curPos).is(Fluids.WATER);

                    flare.vy -= inWater ? 0.028 : 0.045;
                    double drag = inWater ? 0.90 : 0.98;
                    flare.vx *= drag;
                    flare.vy *= drag;
                    flare.vz *= drag;

                    double nextX = flare.x + flare.vx;
                    double nextY = flare.y + flare.vy;
                    double nextZ = flare.z + flare.vz;

                    BlockPos nextPos = BlockPos.containing(nextX, nextY, nextZ);
                    if (!level.getBlockState(nextPos).getCollisionShape(level, nextPos).isEmpty()) {
                        BlockPos belowPos = BlockPos.containing(flare.x, flare.y - 0.25, flare.z);
                        if (!level.getBlockState(belowPos).getCollisionShape(level, belowPos).isEmpty() || flare.vy <= 0.0) {
                            flare.settled = true;
                            flare.vx = 0.0;
                            flare.vy = 0.0;
                            flare.vz = 0.0;
                            flare.y = Math.floor(flare.y) + 0.20;
                        } else {
                            flare.vx *= -0.2;
                            flare.vz *= -0.2;
                        }
                    } else {
                        flare.x = nextX;
                        flare.y = nextY;
                        flare.z = nextZ;
                    }

                    display.moveTo(flare.x, flare.y, flare.z, (flare.age * 12.0f) % 360.0f, 0.0f);
                } else {
                    float pulse = 0.34f + 0.04f * (float) Math.sin(flare.age * 0.25);
                    display.setTransformation(new Transformation(
                            new Vector3f(-pulse * 0.5f, -pulse * 0.5f, -pulse * 0.5f),
                            new Quaternionf(),
                            new Vector3f(pulse, pulse, pulse),
                            new Quaternionf()
                    ));
                    display.setTransformationInterpolationDelay(0);
                }

                updateLight(level, flare);

                BlockPos particlePos = BlockPos.containing(flare.x, flare.y, flare.z);
                boolean isUnderwater = level.getFluidState(particlePos).is(Fluids.WATER);
                if (flare.age % 2 == 0) {
                    if (isUnderwater) {
                        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, flare.x, flare.y + 0.16, flare.z, 1, 0.07, 0.05, 0.07, 0.02);
                    }
                    level.sendParticles(ParticleTypes.SMALL_FLAME, flare.x, flare.y + 0.12, flare.z, 1, 0.06, 0.04, 0.06, 0.01);
                }
                if (flare.age % 6 == 0) {
                    level.sendParticles(ParticleTypes.FLAME, flare.x, flare.y + 0.14, flare.z, 1, 0.08, 0.06, 0.08, 0.015);
                }

                if (flare.age % REPEL_INTERVAL_TICKS == 0) {
                    AABB box = new AABB(
                            flare.x - REPEL_RADIUS, flare.y - REPEL_RADIUS, flare.z - REPEL_RADIUS,
                            flare.x + REPEL_RADIUS, flare.y + REPEL_RADIUS, flare.z + REPEL_RADIUS
                    );
                    List<RiftPiranhaEntity> nearby = level.getEntitiesOfClass(RiftPiranhaEntity.class, box);
                    for (RiftPiranhaEntity piranha : nearby) {
                        double dx = piranha.getX() - flare.x;
                        double dz = piranha.getZ() - flare.z;
                        double distSq = dx * dx + dz * dz;
                        if (distSq < 1.0e-4) {
                            dx = level.random.nextDouble() - 0.5;
                            dz = level.random.nextDouble() - 0.5;
                            distSq = dx * dx + dz * dz;
                        }
                        double dist = Math.sqrt(distSq);
                        if (dist <= REPEL_RADIUS) {
                            double strength = 0.24 * (1.0 - (dist / (REPEL_RADIUS + 1.5)));
                            piranha.push((dx / dist) * strength, 0.03, (dz / dist) * strength);
                            piranha.hurtMarked = true;
                        }
                    }
                }
            }
        }

        @SubscribeEvent
        public static void onServerStopping(ServerStoppingEvent event) {
            MinecraftServer server = event.getServer();
            for (ActiveFlare flare : ACTIVE_FLARES) {
                ServerLevel level = server.getLevel(flare.dimension);
                if (level != null) {
                    cleanupFlare(level, flare);
                }
            }
            ACTIVE_FLARES.clear();
        }

        private static void updateLight(ServerLevel level, ActiveFlare flare) {
            BlockPos targetPos = BlockPos.containing(flare.x, flare.y, flare.z);
            if (targetPos.equals(flare.lightPos)) {
                return;
            }
            restoreLight(level, flare);

            BlockState current = level.getBlockState(targetPos);
            boolean isWater = current.is(Blocks.WATER);
            boolean isAir = current.is(Blocks.AIR) || current.is(Blocks.CAVE_AIR);
            if (isWater || isAir) {
                flare.lightPos = targetPos;
                flare.savedBlockState = current;
                BlockState lightState = Blocks.LIGHT.defaultBlockState()
                        .setValue(LightBlock.LEVEL, LIGHT_LEVEL)
                        .setValue(LightBlock.WATERLOGGED, isWater);
                level.setBlock(targetPos, lightState, 3);
            }
        }

        private static void restoreLight(ServerLevel level, ActiveFlare flare) {
            if (flare.lightPos != null && flare.savedBlockState != null) {
                if (level.getBlockState(flare.lightPos).is(Blocks.LIGHT)) {
                    level.setBlock(flare.lightPos, flare.savedBlockState, 3);
                }
                flare.lightPos = null;
                flare.savedBlockState = null;
            }
        }

        private static void cleanupFlare(ServerLevel level, ActiveFlare flare) {
            restoreLight(level, flare);
            var entity = level.getEntity(flare.displayUuid);
            if (entity != null) {
                entity.discard();
            }
        }
    }
}
