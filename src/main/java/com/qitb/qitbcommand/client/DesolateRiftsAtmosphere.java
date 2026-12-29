package com.qitb.qitbcommand.client;

import com.qitb.qitbcommand.QitBCommandMod;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class DesolateRiftsAtmosphere {
    private static final ResourceKey<Biome> DESOLATE_RIFTS =
            ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "desolate_rifts"));
    private static int ambientCooldown = 260;

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || mc.isPaused()) return;
        if (!player.isUnderWater()) return;

        BlockPos pos = player.blockPosition();
        if (!level.getBiome(pos).is(DESOLATE_RIFTS)) return;

        RandomSource rand = level.random;
        // Gentle bioluminescent plankton / violet spore drift around player
        if (rand.nextInt(2) == 0) {
            double px = player.getX() + (rand.nextDouble() - 0.5D) * 20.0D;
            double py = player.getY() + (rand.nextDouble() - 0.5D) * 12.0D;
            double pz = player.getZ() + (rand.nextDouble() - 0.5D) * 20.0D;
            if (level.getFluidState(BlockPos.containing(px, py, pz)).isSource()) {
                level.addParticle(
                        rand.nextInt(4) == 0 ? ParticleTypes.PORTAL : ParticleTypes.REVERSE_PORTAL,
                        px, py, pz,
                        (rand.nextDouble() - 0.5D) * 0.01D,
                        0.012D + rand.nextDouble() * 0.015D,
                        (rand.nextDouble() - 0.5D) * 0.01D
                );
            }
        }
        if (rand.nextInt(14) == 0) {
            double px = player.getX() + (rand.nextDouble() - 0.5D) * 16.0D;
            double py = player.getY() + (rand.nextDouble() - 0.5D) * 10.0D;
            double pz = player.getZ() + (rand.nextDouble() - 0.5D) * 16.0D;
            level.addParticle(ParticleTypes.END_ROD, px, py, pz, 0.0D, 0.008D, 0.0D);
        }

        // Occasional eerie muffled deep-trench rumble
        if (--ambientCooldown <= 0) {
            ambientCooldown = 360 + rand.nextInt(420);
            level.playLocalSound(
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_ULTRA_RARE,
                    SoundSource.AMBIENT,
                    0.45F,
                    0.72F + rand.nextFloat() * 0.16F,
                    false
            );
        }
    }

    private DesolateRiftsAtmosphere() {}
}
