package com.qitb.qitbcommand;

import com.mojang.math.Transformation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class WaveEffectManager {
    private static final String FX_TAG = "qitb_fx";
    private static final String MARK_KEY = "qitb_undertow_until";
    private static final int MARK_TICKS = 120;
    private static final List<Effect> EFFECTS = new ArrayList<>();
    private static final Map<UUID, MarkEffect> MARKS = new HashMap<>();

    public static void spawnWave(ServerLevel level, ServerPlayer owner, Vec3 start, Vec3 dir) {
        EFFECTS.add(new WaveEffect(level, owner.getUUID(), start, dir));
    }

    public static void spawnPressureRing(ServerLevel level, Vec3 center) {
        EFFECTS.add(new PressureEffect(level, center));
    }

    public static void applyUndertowMark(ServerLevel level, LivingEntity target) {
        removeMarkVisual(target.getUUID());
        target.getPersistentData().putLong(MARK_KEY, level.getGameTime() + MARK_TICKS);
        MarkEffect mark = new MarkEffect(level, target);
        MARKS.put(target.getUUID(), mark);
        EFFECTS.add(mark);
    }

    /** Removes the mark and returns true if it was still active. */
    public static boolean consumeUndertowMark(LivingEntity target) {
        CompoundTag data = target.getPersistentData();
        long until = data.getLong(MARK_KEY);
        data.remove(MARK_KEY);
        removeMarkVisual(target.getUUID());
        return until > target.level().getGameTime();
    }

    private static void removeMarkVisual(UUID id) {
        MarkEffect mark = MARKS.remove(id);
        if (mark != null) {
            mark.discard();
            EFFECTS.remove(mark);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (Effect effect : new ArrayList<>(EFFECTS)) {
            effect.age++;
            if (!effect.tick()) {
                effect.discard();
                EFFECTS.remove(effect);
                if (effect instanceof MarkEffect mark) {
                    MARKS.remove(mark.target.getUUID(), mark);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        EFFECTS.forEach(Effect::discard);
        EFFECTS.clear();
        MARKS.clear();
    }

    /** Effect displays that were saved with a chunk (crash, unload) must never come back. */
    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().getTags().contains(FX_TAG)) {
            event.setCanceled(true);
        }
    }

    private abstract static class Effect {
        final ServerLevel level;
        final List<Display.BlockDisplay> parts = new ArrayList<>();
        int age;

        Effect(ServerLevel level) {
            this.level = level;
        }

        /** Returns false once the effect is finished. */
        abstract boolean tick();

        void addPart(Vec3 origin, BlockState state) {
            Display.BlockDisplay d = EntityType.BLOCK_DISPLAY.create(level);
            if (d == null) {
                throw new IllegalStateException("Could not create block display");
            }
            d.setPos(origin.x, origin.y, origin.z);
            d.addTag(FX_TAG);
            d.setBlockState(state);
            // Zero scale until the first tick, so no full-size block flashes on spawn
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(), new Quaternionf()));
            level.addFreshEntity(d);
            parts.add(d);
        }

        /** center is relative to the display's position; the block is centred on it. */
        void pose(int index, Vector3f center, Quaternionf rotation, Vector3f scale, int lerpTicks) {
            Display.BlockDisplay d = parts.get(index);
            Vector3f half = rotation.transform(new Vector3f(scale).mul(0.5F));
            d.setTransformationInterpolationDuration(lerpTicks);
            d.setTransformationInterpolationDelay(0);
            d.setTransformation(new Transformation(new Vector3f(center).sub(half), new Quaternionf(rotation),
                    new Vector3f(scale), new Quaternionf()));
        }

        void discard() {
            parts.forEach(Display.BlockDisplay::discard);
            parts.clear();
        }
    }

    private static final class WaveEffect extends Effect {
        private static final int LIFE = 24;
        private static final int COLUMNS = 9;
        private static final double SPEED = 0.75;
        private final UUID ownerId;
        private final Vec3 start;
        private final Vec3 dir;
        private final Vec3 right;
        private final Set<UUID> hit = new HashSet<>();

        WaveEffect(ServerLevel level, UUID ownerId, Vec3 start, Vec3 dir) {
            super(level);
            this.ownerId = ownerId;
            this.start = start;
            this.dir = dir;
            this.right = new Vec3(-dir.z, 0.0, dir.x);
            for (int i = 0; i < COLUMNS; i++) {
                addPart(start, Blocks.PRISMARINE.defaultBlockState());
                addPart(start, Blocks.BLUE_ICE.defaultBlockState());
                addPart(start, Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
            }
        }

        /** How far the flanks trail the middle, giving the curved front. */
        private static double curve(double side) {
            return side * side / 5.2;
        }

        @Override
        boolean tick() {
            if (age > LIFE) {
                return false;
            }
            double travelled = age * SPEED;
            float envelope = Math.min(1.0F, age / 4.0F) * Math.min(1.0F, (LIFE - age + 1) / 6.0F);
            float yaw = (float) Math.atan2(dir.x, dir.z);
            for (int i = 0; i < COLUMNS; i++) {
                double side = (i - COLUMNS / 2) * 0.7;
                double front = travelled - curve(side);
                float h = (float) (2.0 + (1.0 - Math.abs(side) / 3.2) * 1.8) * envelope;
                layer(i * 3, yaw, side, front, h * 0.20F, 0.0F, 0.75F, h * 0.40F, 0.9F);
                layer(i * 3 + 1, yaw, side, front + 0.15, h * 0.58F, 0.2F, 0.72F, h * 0.38F, 0.65F);
                layer(i * 3 + 2, yaw, side, front + 0.55, h * 0.84F, 0.7F, 0.78F, h * 0.22F, 0.95F);
                if ((age + i) % 3 == 0) {
                    Vec3 p = start.add(dir.scale(front + 0.6)).add(right.scale(side));
                    level.sendParticles(ParticleTypes.SPLASH, p.x, p.y + h, p.z, 4, 0.25, 0.1, 0.25, 0.1);
                }
            }
            hitTargets(travelled);
            return true;
        }

        private void layer(int index, float yaw, double side, double forward, float y, float lean,
                           float width, float height, float depth) {
            Vector3f center = new Vector3f(
                    (float) (right.x * side + dir.x * forward), y, (float) (right.z * side + dir.z * forward));
            pose(index, center, new Quaternionf().rotationY(yaw).rotateX(lean), new Vector3f(width, height, depth), 2);
        }

        private void hitTargets(double travelled) {
            Vec3 c = start.add(dir.scale(travelled));
            AABB box = new AABB(c.x - 4.5, c.y - 1.0, c.z - 4.5, c.x + 4.5, c.y + 3.8, c.z + 4.5);
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
            // The first tick also covers the gap between the caster and the spawn point
            double back = age == 1 ? 2.5 : 1.2;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                    ex -> ex.isAlive() && !ex.getUUID().equals(ownerId) && !hit.contains(ex.getUUID()))) {
                Vec3 rel = e.position().subtract(start);
                double side = rel.x * right.x + rel.z * right.z;
                double offset = rel.x * dir.x + rel.z * dir.z - (travelled - curve(side));
                if (Math.abs(side) > 3.2 || offset < -back || offset > 1.2) {
                    continue;
                }
                hit.add(e.getUUID());
                e.hurt(owner != null ? level.damageSources().playerAttack(owner) : level.damageSources().magic(), 9.0F);
                e.push(dir.x * 1.4, 0.55, dir.z * 1.4);
                e.hurtMarked = true;
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 1, false, true));
            }
        }
    }

    private static final class PressureEffect extends Effect {
        private static final int LIFE = 16;
        private static final int SLABS = 16;

        PressureEffect(ServerLevel level, Vec3 center) {
            super(level);
            for (int i = 0; i < SLABS; i++) {
                addPart(center, (i % 2 == 0 ? Blocks.PRISMARINE : Blocks.BLUE_ICE).defaultBlockState());
            }
            addPart(center, Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
            addPart(center, Blocks.BLUE_ICE.defaultBlockState());
        }

        @Override
        boolean tick() {
            if (age > LIFE) {
                return false;
            }
            float p = age / (float) LIFE;
            float radius = 0.8F + 4.7F * (1.0F - (1.0F - p) * (1.0F - p));
            float fade = age > 11 ? (LIFE + 1 - age) / 6.0F : 1.0F;
            float rise = (float) Math.sin(Math.PI * p) * 0.5F;
            float length = (float) (Math.PI * 2.0) * radius / SLABS * 0.85F;
            for (int i = 0; i < SLABS; i++) {
                float a = (float) (Math.PI * 2.0) * i / SLABS;
                float cos = (float) Math.cos(a);
                float sin = (float) Math.sin(a);
                Quaternionf rot = new Quaternionf().rotationY((float) Math.atan2(cos, sin)).rotateX(-0.6F);
                pose(i, new Vector3f(cos * radius, 0.25F + rise, sin * radius), rot,
                        new Vector3f(length, 0.25F * fade, 0.85F * fade), 2);
            }

            // Column: compress (ticks 1-4), erupt (5-11), thin out (12-16)
            float width;
            float height;
            if (age <= 4) {
                float k = age / 4.0F;
                height = 2.0F - 1.65F * k;
                width = 0.8F + 0.8F * k;
            } else if (age <= 11) {
                float k = (age - 4) / 7.0F;
                float eased = 1.0F - (1.0F - k) * (1.0F - k);
                height = 0.35F + 5.15F * eased;
                width = 1.6F - 0.9F * k;
            } else {
                height = 5.5F;
                width = 0.7F * (LIFE - age) / 5.0F;
            }
            pose(SLABS, new Vector3f(0.0F, height * 0.5F, 0.0F), new Quaternionf().rotationY(age * 0.35F),
                    new Vector3f(width, height, width), 2);
            pose(SLABS + 1, new Vector3f(0.0F, height * 0.45F, 0.0F), new Quaternionf().rotationY(age * -0.5F),
                    new Vector3f(width * 0.5F, height * 0.9F, width * 0.5F), 2);
            return true;
        }
    }

    private static final class MarkEffect extends Effect {
        private static final int SEGMENTS = 6;
        private final LivingEntity target;
        private Vec3 origin;

        MarkEffect(ServerLevel level, LivingEntity target) {
            super(level);
            this.target = target;
            this.origin = target.position();
            for (int i = 0; i < SEGMENTS; i++) {
                addPart(origin, (i % 2 == 0 ? Blocks.BLUE_ICE : Blocks.PRISMARINE).defaultBlockState());
            }
        }

        @Override
        boolean tick() {
            if (!target.isAlive() || target.level() != level
                    || target.getPersistentData().getLong(MARK_KEY) <= level.getGameTime()) {
                return false;
            }
            int lerp = 2;
            // Re-anchor if the target has strayed far, so the displays stay tracked and lit
            if (target.position().distanceToSqr(origin) > 256.0) {
                origin = target.position();
                parts.forEach(d -> d.setPos(origin.x, origin.y, origin.z));
                lerp = 0;
            }
            Vec3 rel = target.position().subtract(origin);
            float radius = Math.max(0.45F, target.getBbWidth() * 0.7F);
            float y = (float) rel.y + target.getBbHeight() + 0.45F;
            for (int i = 0; i < SEGMENTS; i++) {
                float a = age * 0.25F + (float) (Math.PI * 2.0) * i / SEGMENTS;
                float cos = (float) Math.cos(a);
                float sin = (float) Math.sin(a);
                pose(i, new Vector3f((float) rel.x + cos * radius, y, (float) rel.z + sin * radius),
                        new Quaternionf().rotationY((float) Math.atan2(cos, sin)),
                        new Vector3f(radius * 0.65F, 0.1F, 0.12F), lerp);
            }
            return true;
        }
    }
}
