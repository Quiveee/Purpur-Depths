package com.qitb.qitbcommand.worldgen;

import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Injects qitbcommand:desolate_rifts into the Overworld MultiNoiseBiomeSource
 * by replacing every vanilla ocean biome parameter point (all temperatures,
 * deep/normal ocean continentalness, full erosion/weirdness). This makes
 * desolate_rifts one huge contiguous expanse over the world's oceans while
 * leaving land, beach, river, and mushroom_fields points untouched.
 *
 * IMPORTANT: This class subscribes to ServerStartedEvent, NOT ServerAboutToStartEvent.
 * ServerAboutToStartEvent fires BEFORE MinecraftServer.loadLevel(), so at that time
 * server.getAllLevels() is empty and the Overworld ServerLevel does not exist yet.
 * ServerStartedEvent fires AFTER all levels are loaded, so the Overworld biome source
 * exists and /locate biome will work.
 *
 * Idempotent: if our biome is already in possibleBiomes, the injection is skipped.
 */
@EventBusSubscriber(modid = "qitbcommand")
public class DesolateRiftsBiomeInjector {
    private static final Logger LOGGER = LoggerFactory.getLogger("qitbcommand");

    /**
     * Vanilla ocean biome paths (equivalent to minecraft:is_ocean, including warm_ocean).
     * Only these parameter points are replaced; beaches, rivers, mushroom_fields, and all
     * land biomes keep their original parameter points.
     */
    private static final Set<String> OCEAN_BIOME_PATHS = Set.of(
            "deep_ocean",
            "deep_cold_ocean",
            "deep_lukewarm_ocean",
            "deep_frozen_ocean",
            "ocean",
            "cold_ocean",
            "lukewarm_ocean",
            "frozen_ocean",
            "warm_ocean"
    );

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
                return;
            }
            Holder<Biome> ourBiome = holderOpt.get();

            int levelsSeen = 0;
            int overworldsSeen = 0;
            int injected = 0;
            for (ServerLevel level : server.getAllLevels()) {
                levelsSeen++;
                if (level.dimension() != Level.OVERWORLD) {
                    continue;
                }
                overworldsSeen++;
                try {
                    ChunkGenerator gen = level.getChunkSource().getGenerator();
                    BiomeSource bs = gen.getBiomeSource();
                    LOGGER.info("DesolateRiftsBiomeInjector: Overworld biome source class = {}",
                            bs.getClass().getName());
                    if (bs instanceof MultiNoiseBiomeSource mnbs) {
                        if (injectIntoMultiNoise(mnbs, ourBiome)) {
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
            LOGGER.info("DesolateRiftsBiomeInjector: levelsSeen={} overworldsSeen={} injected={}",
                    levelsSeen, overworldsSeen, injected);
        } catch (Throwable t) {
            LOGGER.warn("Failed desolate_rifts biome injection: {}", t.toString(), t);
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean injectIntoMultiNoise(MultiNoiseBiomeSource source, Holder<Biome> ourBiome) {
        try {
            if (source.possibleBiomes().contains(ourBiome)) {
                LOGGER.info("desolate_rifts already present in possibleBiomes; skipping injection (idempotent)");
                return false;
            }

            Field eitherField = null;
            for (Field f : MultiNoiseBiomeSource.class.getDeclaredFields()) {
                if (Either.class.isAssignableFrom(f.getType())) {
                    eitherField = f;
                    break;
                }
            }
            if (eitherField == null) {
                LOGGER.warn("Could not locate Either-typed field on MultiNoiseBiomeSource; skipping");
                return false;
            }
            eitherField.setAccessible(true);
            Either<?, ?> either = (Either<?, ?>) eitherField.get(source);
            if (either == null) {
                LOGGER.warn("MultiNoiseBiomeSource parameters field is null; skipping");
                return false;
            }

            Climate.ParameterList<Holder<Biome>> parameterList = null;
            Object leftVal = either.left().orElse(null);
            if (leftVal instanceof Climate.ParameterList<?> pl) {
                parameterList = (Climate.ParameterList<Holder<Biome>>) pl;
            }
            if (parameterList == null) {
                Object rightVal = either.right().orElse(null);
                if (rightVal instanceof Holder<?> holder
                        && holder.value() instanceof MultiNoiseBiomeSourceParameterList list) {
                    parameterList = list.parameters();
                }
            }
            if (parameterList == null) {
                LOGGER.warn("Could not resolve Climate.ParameterList from MultiNoiseBiomeSource; skipping");
                return false;
            }

            List<Pair<Climate.ParameterPoint, Holder<Biome>>> original = parameterList.values();
            List<Pair<Climate.ParameterPoint, Holder<Biome>>> newList =
                    new ArrayList<>(original.size());
            Set<String> replacedBiomes = new LinkedHashSet<>();
            int replacedPoints = 0;
            for (Pair<Climate.ParameterPoint, Holder<Biome>> entry : original) {
                Optional<ResourceLocation> loc = entry.getSecond()
                        .unwrapKey().map(k -> k.location());
                boolean replace = loc.isPresent()
                        && "minecraft".equals(loc.get().getNamespace())
                        && OCEAN_BIOME_PATHS.contains(loc.get().getPath());
                if (replace) {
                    newList.add(Pair.of(entry.getFirst(), ourBiome));
                    replacedBiomes.add(loc.get().getPath());
                    replacedPoints++;
                } else {
                    newList.add(entry);
                }
            }
            if (replacedPoints == 0) {
                LOGGER.warn("No vanilla ocean parameter points found; skipping desolate_rifts injection");
                return false;
            }

            Climate.ParameterList<Holder<Biome>> newParamList =
                    new Climate.ParameterList<>(newList);
            eitherField.set(source, Either.left(newParamList));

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
            LOGGER.info("Injected desolate_rifts across {} ocean parameter points covering {} ({} biomes); "
                    + "possibleBiomes contains biome = {}",
                    replacedPoints, replacedBiomes, replacedBiomes.size(), verified);
            return verified;
        } catch (Throwable t) {
            LOGGER.warn("Reflection-based biome injection failed: {}", t.toString(), t);
            return false;
        }
    }
}
