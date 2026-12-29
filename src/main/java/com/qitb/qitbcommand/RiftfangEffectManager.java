package com.qitb.qitbcommand;

import com.mojang.math.Transformation;
import com.qitb.qitbcommand.network.CombatFxPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@EventBusSubscriber(modid = QitBCommandMod.MODID)
public class RiftfangEffectManager {
    private static final String FX_TAG = "qitb_rift_fx";
    private static final List<Effect> EFFECTS = new ArrayList<>();

    public static void spawnWake(ServerLevel level, ServerPlayer owner, Vec3 dir) {
        EFFECTS.add(new WakeEffect(level, owner, dir));
    }

    public static void spawnRend(ServerLevel level, ServerPlayer owner, LivingEntity target) {
        EFFECTS.add(new RendEffect(level, owner, target));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (Effect effect : new ArrayList<>(EFFECTS)) {
            effect.age++;
            if (!effect.tick()) {
                effect.discard();
                EFFECTS.remove(effect);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        EFFECTS.forEach(Effect::discard);
        EFFECTS.clear();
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
        final UUID ownerId;
        final Vec3 origin;
        final List<Display.BlockDisplay> parts = new ArrayList<>();
        int age;

        Effect(ServerLevel level, UUID ownerId, Vec3 origin) {
            this.level = level;
            this.ownerId = ownerId;
            this.origin = origin;
        }

        /** Returns false once the effect is finished. */
        abstract boolean tick();

        ServerPlayer owner() {
            return level.getServer().getPlayerList().getPlayer(ownerId);
        }

        void addPart(BlockState state) {
            Display.BlockDisplay d = EntityType.BLOCK_DISPLAY.create(level);
            if (d == null) {
                throw new IllegalStateException("Could not create block display");
            }
            d.setPos(origin.x, origin.y, origin.z);
            d.addTag(FX_TAG);
            d.setBlockState(state);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(), new Quaternionf()));
            level.addFreshEntity(d);
            parts.add(d);
        }

        /** center is relative to the display's position; the block is centred on it. */
        void pose(int index, Vector3f center, Quaternionf rotation, Vector3f scale) {
            Display.BlockDisplay d = parts.get(index);
            Vector3f half = rotation.transform(new Vector3f(scale).mul(0.5F));
            d.setTransformationInterpolationDuration(2);
            d.setTransformationInterpolationDelay(0);
            d.setTransformation(new Transformation(new Vector3f(center).sub(half), new Quaternionf(rotation),
                    new Vector3f(scale), new Quaternionf()));
        }

        void discard() {
            parts.forEach(Display.BlockDisplay::discard);
            parts.clear();
        }
    }

    /** Jaws and fins left behind a lunging player, snapping shut one after another. */
    private static final class WakeEffect extends Effect {
        private static final int LIFE = 18;
        private static final int SEGMENTS = 6;
        private static final int PARTS = 4;
        private final Vec3 dir;
        private final Vec3[] anchors = new Vec3[SEGMENTS];

        WakeEffect(ServerLevel level, ServerPlayer owner, Vec3 dir) {
            super(level, owner.getUUID(), owner.position());
            this.dir = dir;
            for (int i = 0; i < SEGMENTS; i++) {
                addPart(Blocks.OBSIDIAN.defaultBlockState());
                addPart(Blocks.CRYING_OBSIDIAN.defaultBlockState());
                addPart(Blocks.AMETHYST_BLOCK.defaultBlockState());
                addPart(Blocks.RED_STAINED_GLASS.defaultBlockState());
            }
        }

        @Override
        boolean tick() {
            ServerPlayer owner = owner();
            if (age > LIFE || owner == null || owner.level() != level) {
                return false;
            }
            float yaw = (float) Math.atan2(dir.x, dir.z);
            for (int i = 0; i < SEGMENTS; i++) {
                int local = age - (i * 2 + 1);
                if (local < 0) {
                    continue;
                }
                if (local == 0) {
                    anchors[i] = owner.position().subtract(dir.scale(1.4));
                    level.sendParticles(ParticleTypes.SPLASH, anchors[i].x, anchors[i].y + 0.8, anchors[i].z,
                            6, 0.3, 0.3, 0.3, 0.12);
                }
                Vector3f at = anchors[i].subtract(origin).toVector3f();
                float size = Math.min(1.0F, (local + 1) / 2.0F) * Math.min(1.0F, (LIFE + 1 - age) / 5.0F);
                float snap = Math.min(1.0F, local / 4.0F);
                float gap = 0.85F - 0.7F * snap;
                float open = 0.6F - 0.55F * snap;
                int base = i * PARTS;
                pose(base, new Vector3f(at).add(0.0F, 0.9F + gap, 0.0F),
                        new Quaternionf().rotationY(yaw).rotateX(-open),
                        new Vector3f(0.95F, 0.24F, 0.85F).mul(size));
                pose(base + 1, new Vector3f(at).add(0.0F, 0.9F - gap, 0.0F),
                        new Quaternionf().rotationY(yaw).rotateX(open),
                        new Vector3f(0.8F, 0.2F, 0.75F).mul(size));
                pose(base + 2, new Vector3f(at).add(0.0F, 1.45F + gap, 0.0F),
                        new Quaternionf().rotationY(yaw).rotateX(-0.7F),
                        new Vector3f(0.12F, 0.85F, 0.4F).mul(size));
                pose(base + 3, new Vector3f(at).add(0.0F, 0.9F, 0.0F),
                        new Quaternionf().rotationY(yaw),
                        new Vector3f(0.6F, gap * 1.6F, 0.25F).mul(size));
            }
            return true;
        }
    }

    /** Twin crossing slash planes that follow the prey, then collapse and tear it. */
    private static final class RendEffect extends Effect {
        private static final int LINGER = 20;
        private static final int COLLAPSE = 4;
        private final LivingEntity target;
        private final float yaw;
        private final float length;
        private Vec3 center;

        RendEffect(ServerLevel level, ServerPlayer owner, LivingEntity target) {
            super(level, owner.getUUID(), target.position());
            this.target = target;
            Vec3 facing = target.position().subtract(owner.position());
            this.yaw = (float) Math.atan2(facing.x, facing.z);
            this.length = Math.max(2.4F, Math.max(target.getBbWidth() * 2.5F, target.getBbHeight() * 1.4F));
            this.center = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
            for (int i = 0; i < 2; i++) {
                addPart(Blocks.RED_STAINED_GLASS.defaultBlockState());
                addPart(Blocks.AMETHYST_BLOCK.defaultBlockState());
            }
        }

        @Override
        boolean tick() {
            ServerPlayer owner = owner();
            if (owner == null) {
                return false;
            }
            boolean preyPresent = target.isAlive() && target.level() == level;
            if (age >= LINGER + COLLAPSE) {
                if (preyPresent) {
                    tear(owner);
                }
                return false;
            }
            if (preyPresent) {
                center = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
            }

            float stretch;
            float thickness;
            if (age <= LINGER) {
                stretch = Math.min(1.0F, age / 3.0F);
                thickness = 1.0F + 0.2F * (float) Math.sin(age * 0.9F);
            } else {
                float k = (age - LINGER) / (float) COLLAPSE;
                stretch = 1.0F - 0.95F * k;
                thickness = 1.0F + 1.5F * k;
            }
            Vector3f at = center.subtract(origin).toVector3f();
            for (int i = 0; i < 2; i++) {
                float roll = (float) (i == 0 ? Math.PI / 4.0 : -Math.PI / 4.0);
                Quaternionf rot = new Quaternionf().rotationY(yaw).rotateZ(roll);
                pose(i * 2, at, rot, new Vector3f(length * stretch, 0.38F * thickness, 0.06F + i * 0.01F));
                pose(i * 2 + 1, at, rot, new Vector3f(length * stretch * 0.95F, 0.1F * thickness, 0.11F + i * 0.01F));
            }
            return true;
        }

        private void tear(ServerPlayer owner) {
            float damage = RiftfangItem.isFrenzy(target, owner) ? 13.0F : 10.0F;
            target.invulnerableTime = 0;
            target.hurt(level.damageSources().playerAttack(owner), damage);
            if (target.isDeadOrDying()) {
                RiftfangItem.repair(owner, 3);
            }
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 3, 0.4, 0.4, 0.4, 0.0);
            level.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.2F, 0.6F);
            level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 0.7F);
            PacketDistributor.sendToPlayersNear(level, null, center.x, center.y, center.z, 32.0,
                    new CombatFxPayload(1, center.x, center.y, center.z, owner.getYRot(), 12599551, 3.0F, 0.0F, 30));
        }
    }
}
