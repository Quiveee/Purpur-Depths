#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TARGET="$ROOT/src/main/java/com/qitb/qitbcommand/worldgen/DesolateRiftsBiomeInjector.java"
BACKUP_DIR="$ROOT/.patch-backups"

mkdir -p "$(dirname "$TARGET")"
mkdir -p "$BACKUP_DIR"

if [ -f "$TARGET" ]; then
    cp -f "$TARGET" "$BACKUP_DIR/DesolateRiftsBiomeInjector.java.bak"
    echo "[fix_biome_locator] backed up existing injector"
fi

cat <<'EOF' > "$TARGET"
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
 * Injects qitbcommand:desolate_rifts into the Overworld MultiNoiseBiomeSource.
 *
 * Registering with @EventBusSubscriber (game bus by default in NeoForge 1.21.1)
 * guarantees ServerAboutToStartEvent fires here. We:
 *   1. replace every 3rd ocean parameter point (deep_ocean, deep_cold_ocean,
 *      deep_lukewarm_ocean, deep_frozen_ocean) with desolate_rifts so /locate
 *      biome can actually find it;
 *   2. rebuild BiomeSource's cached possibleBiomes supplier so /locate biome
 *      sees our biome before scanning chunks (without this /locate always fails
 *      with "could not find a biome ... within reasonable distance");
 *   3. swallow all failures via LOGGER.warn so server startup can never crash.
 */
@EventBusSubscriber(modid = "qitbcommand")
public class DesolateRiftsBiomeInjector {
    private static final Logger LOGGER = LoggerFactory.getLogger("qitbcommand");
    private static final Set<String> OCEAN_PATHS = Set.of(
            "deep_ocean",
            "deep_cold_ocean",
            "deep_lukewarm_ocean",
            "deep_frozen_ocean");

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
                LOGGER.info("desolate_rifts already present in possibleBiomes; skipping injection (idempotent)");
                return;
            }

            // Locate the Either-typed parameters field on MultiNoiseBiomeSource.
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

            // Resolve the active Climate.ParameterList from either side of the Either.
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

            // Replace every 3rd ocean parameter point with our biome.
            List<Pair<Climate.ParameterPoint, Holder<Biome>>> original = parameterList.values();
            List<Pair<Climate.ParameterPoint, Holder<Biome>>> newList =
                    new ArrayList<>(original.size());
            int oceanCount = 0;
            int replaced = 0;
            for (Pair<Climate.ParameterPoint, Holder<Biome>> entry : original) {
                boolean isOcean = entry.getSecond().unwrapKey()
                        .map(k -> OCEAN_PATHS.contains(k.location().getPath()))
                        .orElse(false);
                if (isOcean) {
                    if (oceanCount % 3 == 0) {
                        newList.add(Pair.of(entry.getFirst(), ourBiome));
                        replaced++;
                    } else {
                        newList.add(entry);
                    }
                    oceanCount++;
                } else {
                    newList.add(entry);
                }
            }
            LOGGER.info("Replaced {} of {} ocean parameter points with qitbcommand:desolate_rifts",
                    replaced, oceanCount);
            if (replaced == 0) {
                LOGGER.warn("No ocean parameter points matched; skipping injection");
                return;
            }

            Climate.ParameterList<Holder<Biome>> newParamList =
                    new Climate.ParameterList<>(newList);
            eitherField.set(source, Either.left(newParamList));

            // Fix /locate biome: rebuild BiomeSource's cached possibleBiomes supplier.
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
            LOGGER.info("possibleBiomes supplier updated; desolate_rifts present = {}", verified);
        } catch (Throwable t) {
            LOGGER.warn("Reflection-based biome injection failed: {}", t.toString());
        }
    }
}
EOF

echo "[fix_biome_locator] rewrote $TARGET"