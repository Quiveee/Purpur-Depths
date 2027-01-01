package com.qitb.qitbcommand.worldgen;

import com.qitb.qitbcommand.QitBCommandMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, QitBCommandMod.MODID);

    public static final DeferredHolder<Feature<?>, DesolateRiftTrenchFeature> DESOLATE_RIFT_TRENCH =
            FEATURES.register("desolate_rift_trench",
                    () -> new DesolateRiftTrenchFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, RiftAnemoneFeature> RIFT_ANEMONE =
            FEATURES.register("rift_anemone_patch",
                    () -> new RiftAnemoneFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, VoidKelpFeature> VOID_KELP =
            FEATURES.register("void_kelp_column",
                    () -> new VoidKelpFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, RiftTendrilFeature> RIFT_TENDRIL =
            FEATURES.register("rift_tendril_patch",
                    () -> new RiftTendrilFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, DesolateFloatingIslandFeature> DESOLATE_FLOATING_ISLAND =
            FEATURES.register("desolate_floating_island",
                    () -> new DesolateFloatingIslandFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, DesolateRiftRuinsFeature> DESOLATE_RIFT_RUINS =
            FEATURES.register("desolate_rift_ruins",
                    () -> new DesolateRiftRuinsFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, SunkenRiftShipFeature> SUNKEN_RIFT_SHIP =
            FEATURES.register("sunken_rift_ship",
                    () -> new SunkenRiftShipFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> RIFT_FLOATER =
            FEATURES.register("rift_floater", () -> new RiftFloaterFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> OVERGROWN_RIFT_VAULT =
            FEATURES.register("overgrown_rift_vault", () -> new OvergrownRiftVaultFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> KRAKEN_ARENA =
            FEATURES.register("kraken_arena", () -> new KrakenArenaFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> ABYSSAL_BALLAST_ANCHOR =
            FEATURES.register("abyssal_ballast_anchor", () -> new AbyssalBallastAnchorFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, IchrineRiverFeature> ICHRINE_RIVER =
            FEATURES.register("ichrine_river", () -> new IchrineRiverFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, TrenchitePillarFeature> TRENCHITE_PILLAR =
            FEATURES.register("trenchite_pillar", () -> new TrenchitePillarFeature(NoneFeatureConfiguration.CODEC));
}
