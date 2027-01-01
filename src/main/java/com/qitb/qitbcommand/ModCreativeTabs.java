package com.qitb.qitbcommand;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, QitBCommandMod.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> QITB_TAB = TABS.register(
            "qitb_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.qitbcommand"))
                    .icon(() -> ModItems.DISPATCH_DESK.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                output.accept(ModItems.ANEMONE_PETALS.get());
                output.accept(ModItems.CRIMSON_PETALS.get());
                output.accept(ModItems.VIOLET_PETALS.get());
                output.accept(ModItems.EMERALD_PETALS.get());
                output.accept(ModItems.CRIMSON_ANEMONE_ITEM.get());
                output.accept(ModItems.RIFT_ANEMONE_ITEM.get());
                output.accept(ModItems.KELP_ANEMONE_ITEM.get());
                        output.accept(ModItems.RIFT_GUIDE_BOOK.get());
                        output.accept(ModItems.DISPATCH_DESK.get());
                        output.accept(ModItems.CITY_FLAG.get());
                        output.accept(ModItems.SALVAGE_CRATE.get());
                        output.accept(ModItems.RIFT_SALVAGE_CRATE.get());
                        output.accept(ModItems.SUPPLY_FLARE_GUN.get());
                        output.accept(ModItems.RECALL_BEACON.get());
                        output.accept(ModItems.PYLON_BEACON.get());
                        output.accept(ModItems.DEEP_RECALL.get());
                        output.accept(ModItems.SURVEY_SEXTANT.get());
                        output.accept(ModItems.DRIFT_BOTTLE.get());
                        output.accept(ModItems.SUNKEN_RELAY.get());
                        output.accept(ModItems.MINERAL_OUTCROP.get());
                        output.accept(ModItems.HYDRO_VENT.get());
                        output.accept(ModItems.ICHRINE_BUCKET.get());
                        output.accept(ModItems.SPENT_ICHRINE_BUCKET.get());
                        output.accept(ModItems.SALVAGE_SONAR.get());
                        output.accept(ModItems.TIDEBREAKER.get());
                        output.accept(ModItems.ABYSSAL_CHARM.get());
                        output.accept(ModItems.BRASS_DIVING_HELMET.get());
                        output.accept(ModItems.ABYSSAL_FLIPPERS.get());
                        output.accept(ModItems.KELP_JERKY.get());
                        output.accept(ModItems.OXYGEN_GEYSER.get());
                        output.accept(ModItems.GLOW_ANEMONE.get());
                        output.accept(ModItems.LUMINA_RAY_SPAWN_EGG.get());
                        output.accept(ModItems.ABYSSAL_MAW_SPAWN_EGG.get());
                        output.accept(ModItems.RIFT_SHARK_SPAWN_EGG.get());
                        output.accept(ModItems.RIFT_PIRANHA_SPAWN_EGG.get());
                        output.accept(ModItems.RIFT_KRAKEN_SPAWN_EGG.get());
                        output.accept(ModItems.RIFTFANG.get());
                        output.accept(ModItems.RIFTCALLER.get());
                        output.accept(ModItems.CAPTAINS_LOG.get());
                        output.accept(ModItems.RIFT_REMAINS_ITEM.get());
                        output.accept(ModItems.VOID_KELP_ITEM.get());
                        output.accept(ModItems.RIFT_TENDRIL_ITEM.get());
                        output.accept(ModItems.RIFT_FLOATER.get());
                        output.accept(ModItems.RIFT_FLOATER_MEMBRANE.get());
                        output.accept(ModItems.RIFT_BUOY.get());
                        output.accept(ModItems.TRENCH_PYLON.get());
                        output.accept(ModItems.RIFT_ALTAR.get());
                        output.accept(ModItems.RIFT_CORE.get());
                        output.accept(ModItems.ABYSSAL_BALLAST.get());
                        output.accept(ModItems.SEALED_VAULT_WALL.get());
                        output.accept(ModItems.VAULT_SEAL_LOCK.get());
                        output.accept(ModItems.RIFT_VAULT_BRICK.get());
                        output.accept(ModItems.KRAKEN_VAULT_KEY.get());
                        output.accept(ModItems.RIFTIDE_KEY.get());
                        output.accept(ModItems.TRENCH_COMPASS.get());
                        output.accept(ModItems.VAULT_COMPASS.get());
                        output.accept(ModItems.RIFT_RELAY_CRATE.get());
                        output.accept(ModItems.VAULT_RELIC_CRATE.get());
                        output.accept(ModItems.HADAL_TONIC.get());
                        output.accept(ModItems.KELP_GRAZER_SPAWN_EGG.get());
                        output.accept(ModItems.KELP_SAC.get());
                        output.accept(ModItems.BRINE_FLASK.get());
                        output.accept(ModItems.BRINE_FLASK_VISION.get());
                        output.accept(ModItems.BRINE_FLASK_VIGOR.get());
                        output.accept(ModItems.BRINE_FLASK_DEEP.get());
                        output.accept(ModItems.TIDEHOOK_GRAPPLE.get());
                        output.accept(ModItems.ABYSSAL_REBREATHER.get());
                        output.accept(ModItems.THERMAL_FLARE.get());
                        output.accept(ModItems.RIFT_GRASS.get());
                        output.accept(ModItems.RIFT_MOSS.get());
                        output.accept(ModItems.RIFT_SLATE.get());
                        output.accept(ModItems.RIFT_STONE.get());
                        output.accept(ModItems.TRENCHITE.get());
                        output.accept(ModItems.TRENCHITE_SPIKE.get());
                        output.accept(ModItems.TRENCHITE_PILLAR_BLOCK.get());
                        output.accept(ModItems.RIFTIDE_STALACTITE.get());
                        output.accept(ModItems.DEAD_ANEMONE.get());
                        output.accept(ModItems.SILT_CRUST.get());
                        output.accept(ModItems.CHASMIDE_ORE.get());
                        output.accept(ModItems.RIFTIDE_DUST.get());
                        output.accept(ModItems.DRIED_FIBER.get());
                        output.accept(ModItems.SALT.get());
                        output.accept(ModItems.SULFUR.get());
                        output.accept(ModItems.TRENCHITE_GRIT.get());
                        output.accept(ModItems.RIFT_LANTERN_BULB.get());
                        output.accept(ModItems.RIAFTANT_ORE.get());
                        output.accept(ModItems.HADAL_RIFT_MASK.get());
                        output.accept(ModItems.HADAL_RIFT_SHELL.get());
                        output.accept(ModItems.HADAL_RIFT_GREAVES.get());
                        output.accept(ModItems.HADAL_RIFT_TREADS.get());
                        output.accept(ModItems.CHASMIDE_INGOT.get());
                        output.accept(ModItems.CHASMIDE_HADAL_MASK.get());
                        output.accept(ModItems.CHASMIDE_HADAL_SHELL.get());
                        output.accept(ModItems.CHASMIDE_HADAL_GREAVES.get());
                        output.accept(ModItems.CHASMIDE_HADAL_TREADS.get());
                        output.accept(ModItems.VOID_TRENCH_SABRE.get());
                        output.accept(ModItems.ABYSSAL_SLASHER.get());
                        output.accept(ModItems.ABYSSAL_SHARK_SCALE.get());
                        output.accept(ModItems.RIFT_SMITHING_TEMPLATE.get());
                    })
                    .build()
    );
}
