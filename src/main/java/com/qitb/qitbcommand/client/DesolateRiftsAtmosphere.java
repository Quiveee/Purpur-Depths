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
    private static int ambientCooldown = 220;
    private static int chimeCooldown = 500;

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || mc.isPaused()) return;
        if (!player.isUnderWater()) return;

        BlockPos pos = player.blockPosition();
        if (!level.getBiome(pos).is(DESOLATE_RIFTS)) return;

        RandomSource rand = level.random;

        // 1. Drifting bioluminescent plankton / violet spores
        double px = player.getX() + (rand.nextDouble() - 0.5D) * 22.0D;
        double py = player.getY() + (rand.nextDouble() - 0.5D) * 14.0D;
        double pz = player.getZ() + (rand.nextDouble() - 0.5D) * 22.0D;
        if (level.getFluidState(BlockPos.containing(px, py, pz)).isSource()) {
            level.addParticle(
                    rand.nextInt(4) == 0 ? ParticleTypes.PORTAL : ParticleTypes.REVERSE_PORTAL,
                    px, py, pz,
                    0.015D + (rand.nextDouble() - 0.5D) * 0.01D,
                    0.012D + rand.nextDouble() * 0.018D,
                    (rand.nextDouble() - 0.5D) * 0.012D
            );
        }

        // 2. Luminous abyssal motes drifting horizontally like underwater currents
        if (rand.nextInt(7) == 0) {
            double mx = player.getX() + (rand.nextDouble() - 0.5D) * 18.0D;
            double my = player.getY() + (rand.nextDouble() - 0.5D) * 10.0D;
            double mz = player.getZ() + (rand.nextDouble() - 0.5D) * 18.0D;
            level.addParticle(
                    rand.nextBoolean() ? ParticleTypes.WARPED_SPORE : ParticleTypes.END_ROD,
                    mx, my, mz,
                    0.02D, 0.005D, 0.008D
            );
        }

        // 3. Occasional rising trench bubble column wisps from below
        if (rand.nextInt(10) == 0) {
            double bx = player.getX() + (rand.nextDouble() - 0.5D) * 14.0D;
            double by = player.getY() - 3.0D - rand.nextDouble() * 5.0D;
            double bz = player.getZ() + (rand.nextDouble() - 0.5D) * 14.0D;
            if (level.getFluidState(BlockPos.containing(bx, by, bz)).isSource()) {
                level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, bx, by, bz, 0.0D, 0.09D, 0.0D);
            }
        }

        // 4. Layered deep-trench rumble
        if (--ambientCooldown <= 0) {
            ambientCooldown = 320 + rand.nextInt(380);
            level.playLocalSound(
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_ULTRA_RARE,
                    SoundSource.AMBIENT,
                    0.50F,
                    0.68F + rand.nextFloat() * 0.16F,
                    false
            );
        }

        // 5. Distant crystalline rift echo
        if (--chimeCooldown <= 0) {
            chimeCooldown = 600 + rand.nextInt(600);
            level.playLocalSound(
                    player.getX() + (rand.nextDouble() - 0.5D) * 12.0D,
                    player.getY() - 2.0D,
                    player.getZ() + (rand.nextDouble() - 0.5D) * 12.0D,
                    SoundEvents.AMETHYST_BLOCK_RESONATE,
                    SoundSource.AMBIENT,
                    0.28F,
                    0.45F + rand.nextFloat() * 0.18F,
                    false
            );
        }
    }

    private DesolateRiftsAtmosphere() {}
}
