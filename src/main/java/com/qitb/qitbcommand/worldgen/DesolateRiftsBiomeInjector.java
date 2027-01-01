package com.qitb.qitbcommand.worldgen;

import com.qitb.qitbcommand.QitBCommandMod;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Registers qitbcommand:desolate_rifts as a possible Overworld biome and gates its actual
 * generation behind a sparse, very-low-frequency region mask in {@link #maskBiome(int, int, Holder)}.
 *
 * Vanilla MultiNoise parameter points are left completely untouched: normal oceans, beaches,
 * rivers, land biomes and mushroom_fields keep their original definitions. Only when vanilla
 * would already have returned one of the nine vanilla ocean biomes AND the deterministic mask
 * passes does the biome lookup get swapped to desolate_rifts.
 *
 * Mask calibration: value noise sampled on a 6144-block lattice with threshold ~0.55 covers
 * roughly 0.16-0.2% of all world columns; combined with the ~40-45% ocean share of the
 * Overworld this yields ~0.07% total desolate_rifts coverage while every masked patch is a
 * large contiguous expanse (hundreds to thousands of blocks across).
 */
@EventBusSubscriber(modid = QitBCommandMod.MODID)
public class DesolateRiftsBiomeInjector {
    private static final Logger LOGGER = LoggerFactory.getLogger("qitbcommand");

    private static final float MASK_SCALE = 1.0f / 2048.0f;
    private static final float MASK_THRESHOLD = 0.76f;
    private static final int MASK_SALT = 0x51A7D3;
    private static final int SPAWN_EXCLUSION_RADIUS = 800;
    private static final long SPAWN_EXCLUSION_RADIUS_SQ = (long) SPAWN_EXCLUSION_RADIUS * SPAWN_EXCLUSION_RADIUS;

    /**
     * Only deep vanilla ocean biomes can ever be swapped for desolate_rifts, keeping
     * spawn coastlines and shallow seas completely untouched.
     */
    private static final Set<String> OCEAN_BIOME_PATHS = Set.of(
            "deep_ocean",
            "deep_cold_ocean",
            "deep_lukewarm_ocean",
            "deep_frozen_ocean"
    );

    private static volatile Holder<Biome> desolateRiftsHolder;
    private static volatile Set<Holder<Biome>> vanillaOceanHolders = Set.of();
    private static volatile int maskSeed;
    private static volatile boolean active;

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        LOGGER.info("DesolateRiftsBiomeInjector: ServerStartedEvent handler fired");
        try {
            MinecraftServer server = event.getServer();

            ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath("qitbcommand", "desolate_rifts"));
            Optional<Holder.Reference<Biome>> holderOpt = server.registryAccess()
                    .registryOrThrow(Registries.BIOME).getHolder(key);
            LOGGER.info("DesolateRiftsBiomeInjector: biome registry lookup present={}", holderOpt.isPresent());
            if (holderOpt.isEmpty()) {
                LOGGER.warn("qitbcommand:desolate_rifts biome not present in registry; skipping injection");
                clearState();
                return;
            }
            Holder<Biome> ourBiome = holderOpt.get();

            Set<Holder<Biome>> oceanHolders = new LinkedHashSet<>();
            for (String path : OCEAN_BIOME_PATHS) {
                ResourceKey<Biome> oceanKey = ResourceKey.create(Registries.BIOME,
                        ResourceLocation.withDefaultNamespace(path));
                server.registryAccess().registryOrThrow(Registries.BIOME).getHolder(oceanKey)
                        .ifPresent(h -> oceanHolders.add(h));
            }
            if (oceanHolders.isEmpty()) {
                LOGGER.warn("No vanilla ocean biome holders found; skipping desolate_rifts injection");
                clearState();
                return;
            }

            long worldSeed = server.overworld() != null ? server.overworld().getSeed() : 0L;
            int seed = (int) (worldSeed ^ (worldSeed >>> 32)) ^ MASK_SALT;

            int overworldsSeen = 0;
            int injected = 0;
            for (ServerLevel level : server.getAllLevels()) {
                if (level.dimension() != Level.OVERWORLD) {
                    continue;
                }
                overworldsSeen++;
                try {
                    ChunkGenerator gen = level.getChunkSource().getGenerator();
                    BiomeSource bs = gen.getBiomeSource();
                    if (bs instanceof MultiNoiseBiomeSource mnbs) {
                        if (addPossibleBiome(mnbs, ourBiome)) {
                            gen.refreshFeaturesPerStep();
                            injected++;
                        }
                    } else {
                        LOGGER.warn("Overworld biome source is not MultiNoiseBiomeSource (was {}); skipping",
                                bs.getClass().getName());
                    }
                } catch (Throwable t) {
                    LOGGER.warn("Failed biome injection for Overworld: {}", t.toString(), t);
                }
            }

            if (injected > 0) {
                vanillaOceanHolders = Set.copyOf(oceanHolders);
                maskSeed = seed;
                desolateRiftsHolder = ourBiome;
                active = true;
                LOGGER.info("DesolateRiftsBiomeInjector: enabled sparse mask (scale=1/{}, threshold={}, seed={}, "
                                + "oceanHolders={}, overworlds={}, injected={})",
                        (int) (1.0f / MASK_SCALE), MASK_THRESHOLD, seed, oceanHolders.size(),
                        overworldsSeen, injected);
            } else {
                LOGGER.warn("DesolateRiftsBiomeInjector: no Overworld biome source updated (overworlds={})",
                        overworldsSeen);
                clearState();
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed desolate_rifts biome injection: {}", t.toString(), t);
            clearState();
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        clearState();
    }

    private static void clearState() {
        active = false;
        desolateRiftsHolder = null;
        vanillaOceanHolders = Set.of();
    }

    /**
     * Called from the MultiNoiseBiomeSource mixin at RETURN. Ultra-cheap fast path:
     * inactive/null check, holder identity set membership, then a single value-noise sample.
     */
    private static final float WARP_COARSE_SCALE = 1.0f / 384.0f;
    private static final float WARP_FINE_SCALE = 1.0f / 96.0f;
    private static final float WARP_COARSE_AMP = 420.0f;
    private static final float WARP_FINE_AMP = 85.0f;

    public static Holder<Biome> maskBiome(int quartX, int quartZ, Holder<Biome> original) {
        if (!active || original == null) {
            return original;
        }
        Holder<Biome> target = desolateRiftsHolder;
        if (target == null || original == target) {
            return original;
        }
        if (!vanillaOceanHolders.contains(original)) {
            return original;
        }
        int blockX = QuartPos.toBlock(quartX);
        int blockZ = QuartPos.toBlock(quartZ);
        if ((long) blockX * blockX + (long) blockZ * blockZ < SPAWN_EXCLUSION_RADIUS_SQ) {
            return original;
        }
        float warpX = valueNoise(blockX * WARP_COARSE_SCALE, blockZ * WARP_COARSE_SCALE, maskSeed + 101) * WARP_COARSE_AMP
                + valueNoise(blockX * WARP_FINE_SCALE, blockZ * WARP_FINE_SCALE, maskSeed + 211) * WARP_FINE_AMP;
        float warpZ = valueNoise(blockX * WARP_COARSE_SCALE, blockZ * WARP_COARSE_SCALE, maskSeed + 307) * WARP_COARSE_AMP
                + valueNoise(blockX * WARP_FINE_SCALE, blockZ * WARP_FINE_SCALE, maskSeed + 401) * WARP_FINE_AMP;
        if (valueNoise((blockX + warpX) * MASK_SCALE, (blockZ + warpZ) * MASK_SCALE, maskSeed) <= MASK_THRESHOLD) {
            return original;
        }
        return target;
    }

    @SuppressWarnings("unchecked")
    private static boolean addPossibleBiome(MultiNoiseBiomeSource source, Holder<Biome> ourBiome) {
        try {
            if (source.possibleBiomes().contains(ourBiome)) {
                LOGGER.info("desolate_rifts already present in possibleBiomes; skipping duplicate add");
                return true;
            }

            Field supplierField = null;
            for (Field f : BiomeSource.class.getDeclaredFields()) {
                if (Supplier.class.isAssignableFrom(f.getType())) {
                    supplierField = f;
                    break;
                }
            }
            if (supplierField == null) {
                LOGGER.warn("Could not locate possibleBiomes Supplier field on BiomeSource");
                return false;
            }
            supplierField.setAccessible(true);
            Supplier<?> curSupplier = (Supplier<?>) supplierField.get(source);
            Set<Holder<Biome>> updated = new LinkedHashSet<>();
            Object curSet = curSupplier != null ? curSupplier.get() : null;
            if (curSet instanceof Set<?> s) {
                for (Object o : s) {
                    if (o instanceof Holder<?> h) {
                        updated.add((Holder<Biome>) h);
                    }
                }
            }
            updated.add(ourBiome);
            supplierField.set(source, (Supplier<Set<Holder<Biome>>>) () -> updated);

            boolean verified = source.possibleBiomes().contains(ourBiome);
            LOGGER.info("Added desolate_rifts to possibleBiomes (vanilla parameter points untouched); verified={}",
                    verified);
            return verified;
        } catch (Throwable t) {
            LOGGER.warn("Reflection-based possibleBiomes update failed: {}", t.toString(), t);
            return false;
        }
    }

    private static float hash(int x, int z, int seed) {
        int h = x * 374761393 + z * 668265263 + seed * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = h ^ (h >>> 16);
        return (h & 0x7fffffff) / (float) 0x7fffffff;
    }

    private static float valueNoise(float x, float z, int seed) {
        int xi = (int) Math.floor(x);
        int zi = (int) Math.floor(z);
        float xf = x - xi;
        float zf = z - zi;
        float u = xf * xf * (3.0f - 2.0f * xf);
        float v = zf * zf * (3.0f - 2.0f * zf);
        float n00 = hash(xi, zi, seed);
        float n10 = hash(xi + 1, zi, seed);
        float n01 = hash(xi, zi + 1, seed);
        float n11 = hash(xi + 1, zi + 1, seed);
        float a = n00 + u * (n10 - n00);
        float b = n01 + u * (n11 - n01);
        return (a + v * (b - a)) * 2.0f - 1.0f;
    }
}
