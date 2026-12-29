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
 * as a single contiguous, very rare climate pocket (~0.14%, mushroom-island rarity).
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
     * Per-axis shrink factor for the chosen ocean parameter point.
     * 0.42 -> volume ~0.074x -> roughly 0.14% of the world (like mushroom fields).
     * For testing, temporarily raise this to 0.85 (biome becomes very common)
     * and revert afterwards.
     */
    private static final double SHRINK_FACTOR = 0.42;

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        LOGGER.info("DesolateRiftsBiomeInjector: ServerStartedEvent handler fired (SHRINK_FACTOR={})",
                SHRINK_FACTOR);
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
            int chosenIdx = -1;
            for (int idx = 0; idx < original.size(); idx++) {
                Optional<ResourceLocation> loc = original.get(idx).getSecond()
                        .unwrapKey().map(k -> k.location());
                if (loc.isPresent() && loc.get().getPath().equals("deep_ocean")) {
                    chosenIdx = idx;
                    break;
                }
            }
            if (chosenIdx == -1) {
                for (int idx = 0; idx < original.size(); idx++) {
                    Optional<ResourceLocation> loc = original.get(idx).getSecond()
                            .unwrapKey().map(k -> k.location());
                    if (loc.isPresent() && loc.get().getPath().equals("deep_lukewarm_ocean")) {
                        chosenIdx = idx;
                        break;
                    }
                }
            }
            if (chosenIdx == -1) {
                LOGGER.warn("No deep_ocean / deep_lukewarm_ocean parameter point found; skipping");
                return false;
            }

            Climate.ParameterPoint origPoint = original.get(chosenIdx).getFirst();
            Climate.Parameter narrowCont = narrow(origPoint.continentalness(), SHRINK_FACTOR);
            Climate.Parameter narrowErosion = narrow(origPoint.erosion(), SHRINK_FACTOR);
            Climate.Parameter narrowWeird = narrow(origPoint.weirdness(), SHRINK_FACTOR);

            Climate.ParameterPoint rarePoint = new Climate.ParameterPoint(
                    origPoint.temperature(),
                    origPoint.humidity(),
                    narrowCont,
                    narrowErosion,
                    origPoint.depth(),
                    narrowWeird,
                    origPoint.offset()
            );

            List<Pair<Climate.ParameterPoint, Holder<Biome>>> newList =
                    new ArrayList<>(original.size());
            newList.add(Pair.of(rarePoint, ourBiome));
            for (int idx = 0; idx < original.size(); idx++) {
                if (idx == chosenIdx) continue;
                newList.add(original.get(idx));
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
            LOGGER.info("Injected rare desolate_rifts at index 0 (removed ocean entry {}, shrink={} per axis); "
                    + "possibleBiomes contains biome = {}", chosenIdx, SHRINK_FACTOR, verified);
            return verified;
        } catch (Throwable t) {
            LOGGER.warn("Reflection-based biome injection failed: {}", t.toString(), t);
            return false;
        }
    }

    private static Climate.Parameter narrow(Climate.Parameter p, double factor) {
        long span = p.max() - p.min();
        if (span <= 1) return p;
        long center = p.min() + span / 2;
        long newHalf = Math.max(1L, Math.round(span * factor / 2.0));
        long newMin = Math.max(p.min(), center - newHalf);
        long newMax = Math.min(p.max(), center + newHalf);
        if (newMin >= newMax) return p;
        return new Climate.Parameter(newMin, newMax);
    }
}
