package com.qitb.qitbcommand;

import com.qitb.qitbcommand.entity.LuminaRayEntity;
import com.qitb.qitbcommand.entity.RiftPiranhaEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.List;

public final class RiftMobIdentityEvents {

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LuminaRayEntity ray)) return;
        Level level = ray.level();
        if (!level.isClientSide || !ray.isInWater()) return;
        if (ray.tickCount % 3 != 0) return;

        Vec3 vel = ray.getDeltaMovement();
        if (vel.lengthSqr() < 0.0004D) return;

        // Faint bioluminescent trail drifting behind the ray
        double tx = ray.getX() - vel.x * 1.8D + (level.random.nextDouble() - 0.5D) * 0.35D;
        double ty = ray.getY() + ray.getBbHeight() * 0.45D + (level.random.nextDouble() - 0.5D) * 0.15D;
        double tz = ray.getZ() - vel.z * 1.8D + (level.random.nextDouble() - 0.5D) * 0.35D;
        level.addParticle(
                level.random.nextInt(3) == 0 ? ParticleTypes.GLOW : ParticleTypes.END_ROD,
                tx, ty, tz,
                0.0D, 0.01D, 0.0D
        );
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        Player player = event.getPlayer();
        if (player == null || player.getAbilities().instabuild) return;

        Block block = event.getState().getBlock();
        if (block == ModBlocks.RIFT_FLOATER.get() || block == ModBlocks.RIFT_SALVAGE_CRATE.get()) {
            alertPiranhaSwarm(sl, event.getPos(), player);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        Player player = event.getEntity();
        if (player.getAbilities().instabuild) return;

        Block block = sl.getBlockState(event.getPos()).getBlock();
        if (block == ModBlocks.RIFT_SALVAGE_CRATE.get()) {
            alertPiranhaSwarm(sl, event.getPos(), player);
        }
    }

    private static void alertPiranhaSwarm(ServerLevel level, BlockPos pos, Player target) {
        AABB box = new AABB(pos).inflate(20.0D);
        List<RiftPiranhaEntity> swarm = level.getEntitiesOfClass(RiftPiranhaEntity.class, box, p -> p.isAlive());
        if (swarm.isEmpty()) return;

        for (RiftPiranhaEntity piranha : swarm) {
            piranha.setTarget(target);
            piranha.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 1, false, false, false));
            level.sendParticles(ParticleTypes.BUBBLE_POP, piranha.getX(), piranha.getEyeY(), piranha.getZ(), 4, 0.25, 0.2, 0.25, 0.04);
        }

        level.playSound(null, pos, SoundEvents.DOLPHIN_SPLASH, SoundSource.HOSTILE, 0.65F, 0.65F);
    }

    private RiftMobIdentityEvents() {}
}
