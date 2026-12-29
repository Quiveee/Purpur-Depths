package com.qitb.qitbcommand.worldgen;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Injects qitbcommand:desolate_rifts into the Overworld MultiNoiseBiomeSource
 * by replacing one existing deep_ocean climate parameter point. The vanilla
 * deep_ocean biome remains in all other climate points and no vanilla biomes
 * are removed globally. Runs once, after datapacks are loaded, and tolerates
 * reflection failures without crashing the server.
 */
public class DesolateRiftsBiomeInjector {
    private static final Logger LOGGER = LoggerFactory.getLogger("qitbcommand");

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        try {
            MinecraftServer server = event.getServer();
            ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME,
                    ResourceLocation.fromNamespaceAndPath("qitbcommand", "desolate_rifts"));
            Optional<Holder.Reference<Biome>> holderOpt = server.registryAccess()
                    .registryOrThrow(Registries.BIOME).getHolder(key);
            if (holderOpt.isEmpty()) {
                LOGGER.warn("qitbcommand:desolate_rifts biome not present; skipping biome injection");
                return;
            }
            Holder<Biome> ourBiome = holderOpt.get();

            for (ServerLevel level : server.getAllLevels()) {
                try {
                    ChunkGenerator gen = level.getChunkSource().getGenerator();
                    if (gen.getBiomeSource() instanceof MultiNoiseBiomeSource mnbs) {
                        injectIntoMultiNoise(mnbs, ourBiome);
                    }
                } catch (Throwable t) {
                    LOGGER.warn("Failed biome injection for level {}: {}",
                            level.dimension().location(), t.toString());
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed desolate_rifts biome injection: {}", t.toString());
        }
    }

    @SuppressWarnings("unchecked")
    private static void injectIntoMultiNoise(MultiNoiseBiomeSource source, Holder<Biome> ourBiome) {
        try {
            Field paramsField = MultiNoiseBiomeSource.class.getDeclaredField("parameters");
            paramsField.setAccessible(true);
            List<Pair<Climate.ParameterPoint, Holder<Biome>>> original =
                    (List<Pair<Climate.ParameterPoint, Holder<Biome>>>) paramsField.get(source);

            List<Pair<Climate.ParameterPoint, Holder<Biome>>> newList =
                    new ArrayList<>(original.size());
            boolean injected = false;
            for (Pair<Climate.ParameterPoint, Holder<Biome>> entry : original) {
                if (!injected) {
                    boolean isDeepOcean = entry.getSecond().unwrapKey()
                            .map(k -> k.location().getPath().equals("deep_ocean"))
                            .orElse(false);
                    if (isDeepOcean) {
                        newList.add(Pair.of(entry.getFirst(), ourBiome));
                        injected = true;
                        continue;
                    }
                }
                newList.add(entry);
            }
            if (injected) {
                paramsField.set(source, newList);
                LOGGER.info("Injected qitbcommand:desolate_rifts into MultiNoiseBiomeSource");
            }
        } catch (Throwable t) {
            LOGGER.warn("Reflection-based biome injection failed: {}", t.toString());
        }
    }
}
