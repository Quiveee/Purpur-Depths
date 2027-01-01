package com.qitb.qitbcommand.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.qitb.qitbcommand.QitBCommandMod;
import com.qitb.qitbcommand.RiftMiasmaEvents;
import com.qitb.qitbcommand.ModFluids;
import com.qitb.qitbcommand.entity.RiftKrakenEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

public final class DesolateRiftsAtmosphere {
    private static final ResourceKey<Biome> DESOLATE_RIFTS =
            ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "desolate_rifts"));
    private static final ResourceKey<Level> KRATH =
            ResourceKey.create(Registries.DIMENSION,
                    ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "krath"));
    private static int ambientCooldown = 220;
    private static int chimeCooldown = 500;
    private static float atmosphereIntensity = 0.5F;
    private static float miasmaTint = 0.0F;
    private static volatile boolean krathFogEnabled = true;

    public static void setKrathFogEnabled(boolean enabled) {
        krathFogEnabled = enabled;
    }

    public static boolean isKrathFogEnabled() {
        return krathFogEnabled;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || mc.isPaused()) return;

        // Eased here, before the biome checks, so the tint also fades out after leaving the rifts
        int miasma = RiftMiasmaHud.percent();
        float targetTint = miasma < RiftMiasmaEvents.LOW_THRESHOLD ? 0.0F
                : 0.2F + 0.3F * (miasma - RiftMiasmaEvents.LOW_THRESHOLD)
                / (100.0F - RiftMiasmaEvents.LOW_THRESHOLD);
        miasmaTint = Mth.lerp(0.05F, miasmaTint, targetTint);
        boolean inKrath = level.dimension().equals(KRATH);
        BlockPos pos = player.blockPosition();
        boolean inRifts = level.getBiome(pos).is(DESOLATE_RIFTS);
        if (!inKrath && !inRifts) return;
        if (!inKrath && !player.isUnderWater()) return;

        // G2: Smoothly scale atmosphere intensity based on player health and nearby Rift Kraken distance/phase
        float hpRatio = player.getHealth() / player.getMaxHealth();
        float lowHpTension = hpRatio < 0.4F ? (0.4F - hpRatio) / 0.4F * (0.5F + 0.5F * (float) Math.sin(player.tickCount * 0.28D)) : 0.0F;

        float krakenPressure = 0.0F;
        for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof RiftKrakenEntity kraken && kraken.isAlive()) {
                double dist = kraken.distanceTo(player);
                if (dist <= 48.0D) {
                    float distFactor = (float)(1.0D - (dist / 48.0D));
                    float phaseBonus = kraken.isEnraged() ? 1.6F : 1.0F;
                    krakenPressure = Math.max(krakenPressure, distFactor * phaseBonus);
                }
            }
        }
        float targetIntensity = 0.35F + lowHpTension * 0.5F + krakenPressure * 0.8F + miasmaTint;
        targetIntensity = Mth.clamp(targetIntensity, 0.1F, 2.0F);
        atmosphereIntensity = Mth.lerp(0.08F, atmosphereIntensity, targetIntensity);

        RandomSource rand = level.random;

        // 1. Drifting bioluminescent plankton / violet spores (scaled by atmosphereIntensity)
        if (rand.nextDouble() < 0.75D * atmosphereIntensity) {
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
        }

        // 2. Luminous abyssal motes drifting horizontally like underwater currents
        if (rand.nextDouble() < 0.35D * atmosphereIntensity) {
            double mx = player.getX() + (rand.nextDouble() - 0.5D) * 18.0D;
            double my = player.getY() + (rand.nextDouble() - 0.5D) * 10.0D;
            double mz = player.getZ() + (rand.nextDouble() - 0.5D) * 18.0D;
            level.addParticle(
                    rand.nextBoolean() ? ParticleTypes.WARPED_SPORE : ParticleTypes.END_ROD,
                    mx, my, mz,
                    0.02D * atmosphereIntensity, 0.005D, 0.008D
            );
        }

        // 3. Occasional rising trench bubble column wisps from below
        if (rand.nextDouble() < 0.25D * atmosphereIntensity) {
            double bx = player.getX() + (rand.nextDouble() - 0.5D) * 14.0D;
            double by = player.getY() - 3.0D - rand.nextDouble() * 5.0D;
            double bz = player.getZ() + (rand.nextDouble() - 0.5D) * 14.0D;
            if (level.getFluidState(BlockPos.containing(bx, by, bz)).isSource()) {
                level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, bx, by, bz, 0.0D, 0.09D + krakenPressure * 0.04D, 0.0D);
            }
        }

        // 4. Layered deep-trench rumble (pitch/volume modulated by pressure)
        if (--ambientCooldown <= 0) {
            ambientCooldown = Math.max(100, (int)((320 + rand.nextInt(380)) / (0.5D + 0.5D * atmosphereIntensity)));
            level.playLocalSound(
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.AMBIENT_UNDERWATER_LOOP_ADDITIONS_ULTRA_RARE,
                    SoundSource.AMBIENT,
                    Mth.clamp(0.4F + atmosphereIntensity * 0.3F, 0.2F, 1.0F),
                    Mth.clamp(0.58F + rand.nextFloat() * 0.16F - krakenPressure * 0.15F, 0.4F, 1.2F),
                    false
            );
        }

        // 5. Distant crystalline rift echo
        if (--chimeCooldown <= 0) {
            chimeCooldown = Math.max(200, (int)((600 + rand.nextInt(600)) / (0.6D + 0.4D * atmosphereIntensity)));
            level.playLocalSound(
                    player.getX() + (rand.nextDouble() - 0.5D) * 12.0D,
                    player.getY() - 2.0D,
                    player.getZ() + (rand.nextDouble() - 0.5D) * 12.0D,
                    SoundEvents.AMETHYST_BLOCK_RESONATE,
                    SoundSource.AMBIENT,
                    Mth.clamp(0.25F + atmosphereIntensity * 0.2F, 0.1F, 0.8F),
                    Mth.clamp(0.45F + rand.nextFloat() * 0.18F + krakenPressure * 0.2F, 0.3F, 1.4F),
                    false
            );
        }
    }

    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        Minecraft mc = Minecraft.getInstance();
        boolean inKrath = mc.level != null && mc.level.dimension().equals(KRATH);
        if (inKrath && !krathFogEnabled) {
            return;
        }
        if (mc.gameRenderer != null && mc.gameRenderer.getMainCamera().isInitialized() && mc.level != null) {
            net.minecraft.client.Camera camera = mc.gameRenderer.getMainCamera();
            if (mc.level.getFluidState(camera.getBlockPosition()).is(ModFluids.ICHRINE_SOURCE.get()) || mc.level.getFluidState(camera.getBlockPosition()).is(ModFluids.ICHRINE_FLOWING.get())) {
                if (!inKrath || krathFogEnabled) {
                    event.setRed(0.92F);
                    event.setGreen(0.85F);
                    event.setBlue(0.25F);
                    return;
                }
            }
        }
        if (inKrath && miasmaTint < 0.01F) {
            event.setRed(0.0F);
            event.setGreen(0.0F);
            event.setBlue(0.0F);
            return;
        }
        if (miasmaTint < 0.01F) return;
        if (inKrath) {
            event.setRed(Mth.lerp(miasmaTint, event.getRed(), 0.85F));
            event.setGreen(Mth.lerp(miasmaTint, event.getGreen(), 0.55F));
            event.setBlue(Mth.lerp(miasmaTint, event.getBlue(), 0.15F));
        } else {
            event.setRed(Mth.lerp(miasmaTint, event.getRed(), 0.24F));
            event.setGreen(Mth.lerp(miasmaTint, event.getGreen(), 0.02F));
            event.setBlue(Mth.lerp(miasmaTint, event.getBlue(), 0.30F));
        }
    }

    public static void onRenderFog(ViewportEvent.RenderFog event) {
        Minecraft mc = Minecraft.getInstance();
        boolean inKrath = mc.level != null && mc.level.dimension().equals(KRATH);
        if (inKrath && !krathFogEnabled) {
            return;
        }
        if (mc.gameRenderer != null && mc.gameRenderer.getMainCamera().isInitialized() && mc.level != null) {
            net.minecraft.client.Camera camera = mc.gameRenderer.getMainCamera();
            if (mc.level.getFluidState(camera.getBlockPosition()).is(ModFluids.ICHRINE_SOURCE.get()) || mc.level.getFluidState(camera.getBlockPosition()).is(ModFluids.ICHRINE_FLOWING.get())) {
                if (!inKrath || krathFogEnabled) {
                    event.setNearPlaneDistance(0.0F);
                    event.setFarPlaneDistance(5.0F);
                    event.setFogShape(FogShape.SPHERE);
                    event.setCanceled(true);
                    return;
                }
            }
        }
        if (mc.level == null || !mc.level.dimension().equals(KRATH)) {
            return;
        }
        if (!krathFogEnabled) {
            return;
        }
        // Thick pitch-black abyss fog so shaders cannot wash out Krath's darkness.
        event.setNearPlaneDistance(0.0F);
        event.setFarPlaneDistance(32.0F);
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
    }

    private DesolateRiftsAtmosphere() {}
}
