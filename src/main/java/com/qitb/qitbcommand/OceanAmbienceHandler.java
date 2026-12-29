package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(
        modid = QitBCommandMod.MODID,
        bus = EventBusSubscriber.Bus.GAME
)
public final class OceanAmbienceHandler {
    private OceanAmbienceHandler() {}

    private static final int UPDATE_INTERVAL = 10;
    private static final int MAX_PARTICLE_OFFSETS = 6;

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        Level level = player.level();

        if (!level.isClientSide || !player.isUnderWater()) {
            return;
        }

        if (level.getGameTime() % UPDATE_INTERVAL != 0L) {
            return;
        }

        BlockPos playerPos = player.blockPosition();
        var biome = level.getBiome(playerPos);

        boolean deepOcean = biome.is(BiomeTags.IS_DEEP_OCEAN);
        boolean ocean = biome.is(BiomeTags.IS_OCEAN);

        if (!ocean && !deepOcean) {
            return;
        }

        RandomSource random = player.getRandom();

        int depth = Mth.clamp(level.getSeaLevel() - playerPos.getY(), 0, 192);
        double depthFactor = Mth.clamp(depth / 100.0D, 0.0D, 1.0D);

        // Never exceed six independently randomized particle positions.
        int offsets = Math.min(MAX_PARTICLE_OFFSETS, 2 + random.nextInt(5));

        for (int i = 0; i < offsets; i++) {
            double dx = random.nextDouble() * 12.0D - 6.0D;
            double dy = random.nextDouble() * 8.0D - 4.0D;
            double dz = random.nextDouble() * 12.0D - 6.0D;

            double x = player.getX() + dx;
            double y = player.getY() + dy;
            double z = player.getZ() + dz;

            if (deepOcean || depth > 45) {
                // Dense, slow marine snow in deeper water.
                if (random.nextFloat() < 0.75F) {
                    level.addParticle(
                            ParticleTypes.WHITE_ASH,
                            x, y, z,
                            random.nextGaussian() * 0.003D,
                            -0.008D - random.nextDouble() * 0.012D,
                            random.nextGaussian() * 0.003D
                    );
                }
            } else {
                // Fine sunlit plankton flecks in shallower water.
                level.addParticle(
                        ParticleTypes.END_ROD,
                        x, y, z,
                        random.nextGaussian() * 0.004D,
                        -0.002D,
                        random.nextGaussian() * 0.004D
                );
            }
        }

        // Occasional bubbles close to the actual ocean floor.
        int floorY = level.getHeight(
                Heightmap.Types.OCEAN_FLOOR,
                playerPos.getX(),
                playerPos.getZ()
        );

        if (playerPos.getY() - floorY <= 8 && random.nextFloat() < 0.28F) {
            double x = player.getX() + random.nextDouble() * 4.0D - 2.0D;
            double z = player.getZ() + random.nextDouble() * 4.0D - 2.0D;

            level.addParticle(
                    ParticleTypes.BUBBLE_COLUMN_UP,
                    x,
                    floorY + 0.5D,
                    z,
                    0.0D,
                    0.035D + depthFactor * 0.025D,
                    0.0D
            );
        }

        // Quiet distant underwater ambience, infrequent and local.
        if (random.nextFloat() < 0.035F) {
            float pitch = 0.75F + random.nextFloat() * 0.3F;

            level.playLocalSound(
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.AMBIENT_UNDERWATER_LOOP,
                    SoundSource.AMBIENT,
                    0.10F,
                    pitch,
                    false
            );
        }
    }
}
