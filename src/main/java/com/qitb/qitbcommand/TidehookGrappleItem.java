package com.qitb.qitbcommand;

import com.mojang.math.Transformation;
import com.qitb.qitbcommand.entity.RiftPiranhaEntity;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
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
import java.util.Optional;
import java.util.UUID;

public class TidehookGrappleItem extends Item {
    private static final double MAX_RANGE = 18.0;
    private static final float SNAG_DAMAGE = 3.0f;
    private static final int COOLDOWN_UNDERWATER = 55;
    private static final int COOLDOWN_LAND = 80;
    private static final int ROPE_LIFETIME_TICKS = 10;
    private static final int MAX_SEGMENTS = 16;

    public TidehookGrappleItem() {
        super(new Item.Properties().stacksTo(1).durability(320).rarity(Rarity.RARE));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            Vec3 eyePos = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();
            Vec3 maxEnd = eyePos.add(look.scale(MAX_RANGE));

            BlockHitResult blockHit = serverLevel.clip(new ClipContext(
                    eyePos,
                    maxEnd,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    player
            ));
            boolean hasBlockHit = blockHit.getType() == HitResult.Type.BLOCK;
            double blockDist = hasBlockHit ? eyePos.distanceTo(blockHit.getLocation()) : MAX_RANGE;
            Vec3 searchEnd = hasBlockHit ? blockHit.getLocation() : maxEnd;

            // Find closest living entity along the ray
            AABB searchBox = new AABB(eyePos, searchEnd).inflate(0.85);
            LivingEntity hitEntity = null;
            Vec3 entityHitPos = null;
            double bestEntityDist = blockDist;

            for (LivingEntity candidate : serverLevel.getEntitiesOfClass(
                    LivingEntity.class,
                    searchBox,
                    e -> e != player && e.isAlive() && !e.isSpectator()
            )) {
                AABB entityBox = candidate.getBoundingBox().inflate(0.45);
                Optional<Vec3> clip = entityBox.clip(eyePos, searchEnd);
                if (clip.isPresent()) {
                    double d = eyePos.distanceTo(clip.get());
                    if (d < bestEntityDist) {
                        bestEntityDist = d;
                        hitEntity = candidate;
                        entityHitPos = clip.get();
                    }
                }
            }

            if (hitEntity == null && !hasBlockHit) {
                serverLevel.playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        SoundEvents.FISHING_BOBBER_THROW,
                        SoundSource.PLAYERS,
                        0.45f,
                        0.8f
                );
                return InteractionResultHolder.pass(stack);
            }

            Vec3 anchor = hitEntity != null ? entityHitPos : blockHit.getLocation();
            Vec3 ropeStart = eyePos.add(0.0, -0.25, 0.0);
            spawnRopeSegments(serverLevel, ropeStart, anchor);

            boolean inWater = player.isUnderWater();
            if (hitEntity != null) {
                hitEntity.hurt(serverLevel.damageSources().playerAttack(player), SNAG_DAMAGE);

                Vec3 toPlayer = player.position().subtract(hitEntity.position());
                double dist = Math.max(0.1, toPlayer.length());
                if (hitEntity instanceof RiftPiranhaEntity) {
                    Vec3 pull = toPlayer.normalize().scale(Math.min(0.85, dist * 0.35));
                    hitEntity.push(pull.x, 0.08, pull.z);
                    hitEntity.hurtMarked = true;
                }

                Vec3 toTarget = hitEntity.position().subtract(player.position());
                double tDist = Math.max(0.1, toTarget.length());
                double pullStrength = Math.min(inWater ? 1.55 : 1.15, tDist * 0.14 + 0.35);
                Vec3 dir = toTarget.normalize();
                player.setDeltaMovement(dir.x * pullStrength, Math.max(0.28, dir.y * pullStrength + 0.18), dir.z * pullStrength);
                player.hurtMarked = true;
                player.resetFallDistance();

                serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.85f, 1.15f);
                serverLevel.playSound(null, anchor.x, anchor.y, anchor.z,
                        SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.7f, 1.25f);
            } else {
                Vec3 toAnchor = anchor.subtract(player.position());
                double dist = Math.max(0.1, toAnchor.length());
                Vec3 dir = toAnchor.normalize();
                double speed = Math.min(inWater ? 1.85 : 1.38, dist * 0.16 + (inWater ? 0.65 : 0.45));
                double vy = Math.max(inWater ? 0.32 : 0.44, dir.y * speed + (inWater ? 0.24 : 0.28));
                player.setDeltaMovement(dir.x * speed, Math.min(vy, 1.25), dir.z * speed);
                player.hurtMarked = true;
                player.resetFallDistance();

                serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.85f, 1.0f);
                serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.65f, 1.2f);
            }

            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            player.getCooldowns().addCooldown(this, inWater ? COOLDOWN_UNDERWATER : COOLDOWN_LAND);
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private static void spawnRopeSegments(ServerLevel level, Vec3 start, Vec3 end) {
        Vec3 diff = end.subtract(start);
        double totalLen = diff.length();
        if (totalLen < 0.2) {
            return;
        }
        int segments = Math.min(MAX_SEGMENTS, Math.max(2, (int) Math.ceil(totalLen / 1.15)));
        Vec3 dirNorm = diff.normalize();
        float segLen = (float) (totalLen / segments);
        Quaternionf rot = new Quaternionf().rotationTo(
                new Vector3f(0.0f, 0.0f, 1.0f),
                new Vector3f((float) dirNorm.x, (float) dirNorm.y, (float) dirNorm.z)
        );
        Vector3f halfOffset = rot.transform(new Vector3f(-0.04f, -0.04f, -segLen * 0.5f));
        Transformation transformation = new Transformation(
                halfOffset,
                rot,
                new Vector3f(0.08f, 0.08f, segLen),
                new Quaternionf()
        );

        int expireTick = level.getServer().getTickCount() + ROPE_LIFETIME_TICKS;
        for (int i = 0; i < segments; i++) {
            double t = (i + 0.5) / segments;
            Vec3 mid = start.add(diff.scale(t));
            Display.BlockDisplay display = EntityType.BLOCK_DISPLAY.create(level);
            if (display != null) {
                display.moveTo(mid.x, mid.y, mid.z, 0.0f, 0.0f);
                display.setBlockState((i % 2 == 0 ? Blocks.COPPER_BLOCK : Blocks.PRISMARINE).defaultBlockState());
                display.setTransformation(transformation);
                display.setTransformationInterpolationDuration(1);
                display.setTransformationInterpolationDelay(0);
                display.setNoGravity(true);
                level.addFreshEntity(display);
                GrappleManager.track(level.dimension(), display.getUUID(), expireTick);
            }
        }
    }

    private record RopeSegment(ResourceKey<Level> dimension, UUID uuid, int expireTick) {}

    @EventBusSubscriber(modid = QitBCommandMod.MODID)
    public static final class GrappleManager {
        private static final List<RopeSegment> SEGMENTS = new ArrayList<>();

        private GrappleManager() {}

        static void track(ResourceKey<Level> dimension, UUID uuid, int expireTick) {
            SEGMENTS.add(new RopeSegment(dimension, uuid, expireTick));
        }

        @SubscribeEvent
        public static void onServerTick(ServerTickEvent.Post event) {
            if (SEGMENTS.isEmpty()) {
                return;
            }
            MinecraftServer server = event.getServer();
            int now = server.getTickCount();
            Iterator<RopeSegment> it = SEGMENTS.iterator();
            while (it.hasNext()) {
                RopeSegment seg = it.next();
                if (now >= seg.expireTick()) {
                    ServerLevel level = server.getLevel(seg.dimension());
                    if (level != null) {
                        var entity = level.getEntity(seg.uuid());
                        if (entity != null) {
                            entity.discard();
                        }
                    }
                    it.remove();
                }
            }
        }

        @SubscribeEvent
        public static void onServerStopping(ServerStoppingEvent event) {
            MinecraftServer server = event.getServer();
            for (RopeSegment seg : SEGMENTS) {
                ServerLevel level = server.getLevel(seg.dimension());
                if (level != null) {
                    var entity = level.getEntity(seg.uuid());
                    if (entity != null) {
                        entity.discard();
                    }
                }
            }
            SEGMENTS.clear();
        }
    }
}
