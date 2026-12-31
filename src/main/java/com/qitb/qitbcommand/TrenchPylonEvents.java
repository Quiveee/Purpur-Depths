package com.qitb.qitbcommand;

import com.qitb.qitbcommand.worldgen.TrenchPylonSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Drives the passive aura of every active Trench Pylon:
 *  - Gently restores underwater air supply to players within 14 blocks
 *  - Repels small hostiles (rift_piranha) within 12 blocks
 *  - Emits subtle bioluminescent beacon particles
 */
@EventBusSubscriber(modid = QitBCommandMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class TrenchPylonEvents {

    private static final double AIR_RADIUS = 14.0D;
    private static final double REPEL_RADIUS = 12.0D;
    private static final ResourceLocation PIRANHA_ID =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "rift_piranha");

    private TrenchPylonEvents() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 != 0) {
            return;
        }
        for (ServerLevel level : event.getServer().getAllLevels()) {
            TrenchPylonSavedData data = TrenchPylonSavedData.get(level);
            if (data.getAll().isEmpty()) {
                continue;
            }
            List<BlockPos> stale = null;
            for (BlockPos pos : new ArrayList<>(data.getAll())) {
                if (!level.isLoaded(pos)) {
                    continue;
                }
                if (!TrenchPylonBlock.isActive(level.getBlockState(pos))) {
                    if (stale == null) stale = new ArrayList<>();
                    stale.add(pos);
                    continue;
                }

                double cx = pos.getX() + 0.5D;
                double cy = pos.getY() + 0.75D;
                double cz = pos.getZ() + 0.5D;

                // Subtle rising beacon aura
                level.sendParticles(ParticleTypes.WITCH, cx, cy, cz, 2, 0.35D, 0.55D, 0.35D, 0.01D);
                level.sendParticles(ParticleTypes.END_ROD, cx, cy + 0.4D, cz, 1, 0.15D, 0.3D, 0.15D, 0.02D);

                // Gently restore air to underwater players within AIR_RADIUS
                AABB airBox = new AABB(pos).inflate(AIR_RADIUS);
                for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, airBox)) {
                    if (player.isUnderWater() && player.getAirSupply() < player.getMaxAirSupply()) {
                        player.setAirSupply(Math.min(player.getMaxAirSupply(), player.getAirSupply() + 18));
                        level.sendParticles(ParticleTypes.BUBBLE,
                                player.getX(), player.getEyeY(), player.getZ(),
                                2, 0.25D, 0.2D, 0.25D, 0.03D);
                    }
                }

                // Repel rift_piranha within REPEL_RADIUS
                AABB repelBox = new AABB(pos).inflate(REPEL_RADIUS);
                Vec3 centerVec = new Vec3(cx, cy, cz);
                for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, repelBox)) {
                    ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
                    if (!PIRANHA_ID.equals(id)) {
                        continue;
                    }
                    Vec3 diff = mob.position().subtract(centerVec);
                    double dist = diff.length();
                    if (dist < 0.01D || dist > REPEL_RADIUS) {
                        continue;
                    }
                    Vec3 push = diff.normalize().scale(0.32D);
                    mob.setDeltaMovement(mob.getDeltaMovement().add(push.x, push.y * 0.35D, push.z));
                    mob.hurtMarked = true;
                }
            }
            if (stale != null) {
                for (BlockPos p : stale) {
                    data.remove(p);
                }
            }
        }
    }
}
