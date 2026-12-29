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
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

@EventBusSubscriber(modid = "qitbcommand")
public class DesolateRiftsBiomeInjector {
    private static final Logger LOGGER = LoggerFactory.getLogger("qitbcommand");
    private static final Set<String> OCEAN_PATHS = Set.of(
            "deep_ocean",
            "deep_cold_ocean",
            "deep_lukewarm_ocean",
            "deep_frozen_ocean");

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("DesolateRiftsBiomeInjector: ServerStartingEvent handler fired");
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
                ChunkGenerator gen = level.getChunkSource().getGenerator();
                if (gen.getBiomeSource() instanceof MultiNoiseBiomeSource mnbs) {
                    injectIntoMultiNoise(gen, mnbs, ourBiome);
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed desolate_rifts biome injection: {}", t.toString());
        }
    }

    @SuppressWarnings("unchecked")
    private static void injectIntoMultiNoise(ChunkGenerator gen, MultiNoiseBiomeSource source, Holder<Biome> ourBiome) {
        try {
            Field eitherField = null;
            for (Field f : MultiNoiseBiomeSource.class.getDeclaredFields()) {
                if (Either.class.isAssignableFrom(f.getType())) {
                    eitherField = f;
                    break;
                }
            }
            if (eitherField == null) {
                LOGGER.warn("Could not locate Either field on MultiNoiseBiomeSource");
                return;
            }
            eitherField.setAccessible(true);
            Either<?, ?> either = (Either<?, ?>) eitherField.get(source);
            if (either == null) {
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
                return;
            }

            List<Pair<Climate.ParameterPoint, Holder<Biome>>> original = parameterList.values();
            List<Pair<Climate.ParameterPoint, Holder<Biome>>> newList = new ArrayList<>(original.size());
            int oceanCount = 0;
            int replaced = 0;
            for (Pair<Climate.ParameterPoint, Holder<Biome>> entry : original) {
                boolean isOcean = entry.getSecond().unwrapKey()
                        .map(k -> OCEAN_PATHS.contains(k.location().getPath()))
                        .orElse(false);
                if (isOcean && (oceanCount++ % 3 == 0)) {
                    newList.add(Pair.of(entry.getFirst(), ourBiome));
                    replaced++;
                } else {
                    newList.add(entry);
                }
            }
            if (replaced == 0) {
                return;
            }
            eitherField.set(source, Either.left(new Climate.ParameterList<>(newList)));

            Field supplierField = null;
            for (Field f : BiomeSource.class.getDeclaredFields()) {
                if (Supplier.class.isAssignableFrom(f.getType())) {
                    supplierField = f;
                    break;
                }
            }
            if (supplierField != null) {
                supplierField.setAccessible(true);
                Set<Holder<Biome>> updated = new LinkedHashSet<>(source.possibleBiomes());
                updated.add(ourBiome);
                supplierField.set(source, (Supplier<Set<Holder<Biome>>>) () -> updated);
            }

            // Rebuild ChunkGenerator's cached featuresPerStep list so applyBiomeDecoration never gets index -1.
            List<FeatureSorter.StepFeatureData> rebuiltSteps = FeatureSorter.buildFeaturesPerStep(
                    List.copyOf(source.possibleBiomes()),
                    b -> gen.getBiomeGenerationSettings(b).features(),
                    true);
            for (Field f : ChunkGenerator.class.getDeclaredFields()) {
                if (!Supplier.class.isAssignableFrom(f.getType())) {
                    continue;
                }
                f.setAccessible(true);
                Object val = f.get(gen);
                if (val instanceof Supplier<?> sup) {
                    Object got = sup.get();
                    if (got instanceof List<?> list
                            && (list.isEmpty() || list.get(0) instanceof FeatureSorter.StepFeatureData)) {
                        f.set(gen, (Supplier<List<FeatureSorter.StepFeatureData>>) () -> rebuiltSteps);
                        LOGGER.info("Rebuilt ChunkGenerator featuresPerStep ({} steps) for desolate_rifts",
                                rebuiltSteps.size());
                        break;
                    }
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("Reflection-based biome injection failed: {}", t.toString());
        }
    }
}
