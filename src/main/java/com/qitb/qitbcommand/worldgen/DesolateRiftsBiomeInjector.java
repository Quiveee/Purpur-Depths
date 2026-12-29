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
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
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
 * as a single contiguous, very rare climate pocket (~0.14% of the world,
 * comparable to mushroom fields).
 *
 * Strategy:
 *  - Pick ONE existing deep_ocean parameter point.
 *  - Remove it from its old position and insert a narrowed ParameterPoint at
 *    index 0 (so it wins ties inside its tiny climate box) mapped to our biome.
 *  - Shrink continentalness / erosion / weirdness spans around the original
 *    center (~0.42x each axis => ~0.074x volume of one ocean point).
 *  - Rebuild BiomeSource's cached possibleBiomes supplier so /locate biome works.
 *  - Only Overworld is touched; all failures are logged and swallowed.
 */
@EventBusSubscriber(modid = "qitbcommand")
public class DesolateRiftsBiomeInjector {
    private static final Logger LOGGER = LoggerFactory.getLogger("qitbcommand");

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        LOGGER.info("DesolateRiftsBiomeInjector: ServerAboutToStartEvent handler fired");
        try {
            MinecraftServer server = event.getServer();
            ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath("qitbcommand", "desolate_rifts"));
            Optional<Holder.Reference<Biome>> holderOpt = server.registryAccess()
                    .registryOrThrow(Registries.BIOME).getHolder(key);
            if (holderOpt.isEmpty()) {
                LOGGER.warn("qitbcommand:desolate_rifts biome not present in registry; skipping injection");
                return;
            }
            Holder<Biome> ourBiome = holderOpt.get();

            for (ServerLevel level : server.getAllLevels()) {
                if (level.dimension() != Level.OVERWORLD) {
                    continue;
                }
                try {
                    ChunkGenerator gen = level.getChunkSource().getGenerator();
                    if (gen.getBiomeSource() instanceof MultiNoiseBiomeSource mnbs) {
                        injectIntoMultiNoise(mnbs, ourBiome);
                    } else {
                        LOGGER.info("Overworld biome source is not MultiNoiseBiomeSource (was {}); skipping",
                                gen.getBiomeSource().getClass().getName());
                    }
                } catch (Throwable t) {
                    LOGGER.warn("Failed biome injection for Overworld: {}", t.toString());
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed desolate_rifts biome injection: {}", t.toString());
        }
    }

    @SuppressWarnings("unchecked")
    private static void injectIntoMultiNoise(MultiNoiseBiomeSource source, Holder<Biome> ourBiome) {
        try {
            if (source.possibleBiomes().contains(ourBiome)) {
                LOGGER.info("desolate_rifts already present in possibleBiomes; skipping injection");
                return;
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
                return;
            }
            eitherField.setAccessible(true);
            Either<?, ?> either = (Either<?, ?>) eitherField.get(source);
            if (either == null) {
                LOGGER.warn("MultiNoiseBiomeSource parameters field is null; skipping");
                return;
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
                return;
            }

            List<Pair<Climate.ParameterPoint, Holder<Biome>>> original = parameterList.values();
            int chosenIdx = -1;
            for (int idx = 0; idx < original.size(); idx++) {
                Pair<Climate.ParameterPoint, Holder<Biome>> entry = original.get(idx);
                Optional<ResourceLocation> loc = entry.getSecond().unwrapKey().map(k -> k.location());
                if (loc.isPresent() && loc.get().getPath().equals("deep_ocean")) {
                    chosenIdx = idx;
                    break;
                }
            }
            if (chosenIdx == -1) {
                for (int idx = 0; idx < original.size(); idx++) {
                    Pair<Climate.ParameterPoint, Holder<Biome>> entry = original.get(idx);
                    Optional<ResourceLocation> loc = entry.getSecond().unwrapKey().map(k -> k.location());
                    if (loc.isPresent() && loc.get().getPath().equals("deep_lukewarm_ocean")) {
                        chosenIdx = idx;
                        break;
                    }
                }
            }
            if (chosenIdx == -1) {
                LOGGER.warn("No deep_ocean / deep_lukewarm_ocean parameter point found; skipping");
                return;
            }

            Climate.ParameterPoint origPoint = original.get(chosenIdx).getFirst();
            double shrink = 0.42;
            Climate.Parameter narrowCont = narrow(origPoint.continentalness(), shrink);
            Climate.Parameter narrowErosion = narrow(origPoint.erosion(), shrink);
            Climate.Parameter narrowWeird = narrow(origPoint.weirdness(), shrink);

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
            // Insert at index 0 to win ties inside the narrow climate box.
            newList.add(Pair.of(rarePoint, ourBiome));
            for (int idx = 0; idx < original.size(); idx++) {
                if (idx == chosenIdx) continue;
                newList.add(original.get(idx));
            }

            Climate.ParameterList<Holder<Biome>> newParamList =
                    new Climate.ParameterList<>(newList);
            eitherField.set(source, Either.left(newParamList));

            // Rebuild BiomeSource.possibleBiomes cache so /locate biome sees our biome.
            Field supplierField = null;
            for (Field f : BiomeSource.class.getDeclaredFields()) {
                if (Supplier.class.isAssignableFrom(f.getType())) {
                    supplierField = f;
                    break;
                }
            }
            if (supplierField == null) {
                LOGGER.warn("Could not locate possibleBiomes Supplier field on BiomeSource");
                return;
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
            LOGGER.info("Injected rare desolate_rifts at index 0 (removed ocean entry {}, shrink={} per axis); possibleBiomes contains biome = {}",
                    chosenIdx, shrink, verified);
        } catch (Throwable t) {
            LOGGER.warn("Reflection-based biome injection failed: {}", t.toString());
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
