package com.qitb.qitbcommand;

import com.qitb.qitbcommand.client.ClientWorldEffects;
import com.qitb.qitbcommand.client.CombatFxClient;
import com.qitb.qitbcommand.client.ModClientEvents;
import com.qitb.qitbcommand.client.RiftArenaTentacleRenderer;
import com.qitb.qitbcommand.client.DesolateRiftsAtmosphere;
import com.qitb.qitbcommand.entity.AbyssalMawEntity;
import com.qitb.qitbcommand.entity.RiftPiranhaEntity;
import com.qitb.qitbcommand.entity.RiftSharkEntity;
import com.qitb.qitbcommand.entity.KelpGrazerEntity;
import com.qitb.qitbcommand.entity.RiftKrakenEntity;
import com.qitb.qitbcommand.entity.RiftArenaTentacleEntity;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import com.qitb.qitbcommand.entity.LuminaRayEntity;
import com.qitb.qitbcommand.client.HadalRiftClientEvents;
import com.qitb.qitbcommand.network.HadalRiftNetwork;
import com.qitb.qitbcommand.network.ModNetwork;
import com.qitb.qitbcommand.worldgen.ModFeatures;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

@Mod(QitBCommandMod.MODID)
public class QitBCommandMod {
    public static final String MODID = "qitbcommand";

    public QitBCommandMod(IEventBus modBus, ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, ModConfig.SPEC);
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModFluids.FLUID_TYPES.register(modBus);
        ModFluids.FLUIDS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModArmorMaterials.ARMOR_MATERIALS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModFeatures.FEATURES.register(modBus);
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) -> {
            event.enqueueWork(ModFluids::registerInteractions);
        });
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(ModEntities.LUMINA_RAY.get(), LuminaRayEntity.createAttributes().build());
            e.put(ModEntities.ABYSSAL_MAW.get(), AbyssalMawEntity.createAttributes().build());
            e.put(ModEntities.RIFT_SHARK.get(), RiftSharkEntity.createAttributes().build());
            e.put(ModEntities.RIFT_PIRANHA.get(), RiftPiranhaEntity.createAttributes().build());
            e.put(ModEntities.KELP_GRAZER.get(), KelpGrazerEntity.createAttributes().build());
            e.put(ModEntities.RIFT_KRAKEN.get(), RiftKrakenEntity.createAttributes().build());
            e.put(ModEntities.RIFT_ARENA_TENTACLE.get(), RiftArenaTentacleEntity.createAttributes().build());
        });
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> {
            e.register(
                    ModEntities.KELP_GRAZER.get(),
                    SpawnPlacementTypes.IN_WATER,
                    Heightmap.Types.OCEAN_FLOOR,
                    KelpGrazerEntity::checkKelpGrazerSpawnRules,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE
            );
            e.register(
                    ModEntities.RIFT_SHARK.get(),
                    SpawnPlacementTypes.IN_WATER,
                    Heightmap.Types.OCEAN_FLOOR,
                    (type, level, spawnType, pos, random) ->
                            pos.getY() < level.getSeaLevel() - 1
                                    && level.getFluidState(pos).is(FluidTags.WATER)
                                    && level.getFluidState(pos.above()).is(FluidTags.WATER),
                    RegisterSpawnPlacementsEvent.Operation.REPLACE
            );
            e.register(
                    ModEntities.RIFT_PIRANHA.get(),
                    SpawnPlacementTypes.IN_WATER,
                    Heightmap.Types.OCEAN_FLOOR,
                    (type, level, spawnType, pos, random) ->
                            pos.getY() < level.getSeaLevel() - 1
                                    && level.getFluidState(pos).is(FluidTags.WATER),
                    RegisterSpawnPlacementsEvent.Operation.REPLACE
            );
            e.register(
                    ModEntities.ABYSSAL_MAW.get(),
                    SpawnPlacementTypes.IN_WATER,
                    Heightmap.Types.OCEAN_FLOOR,
                    (type, level, spawnType, pos, random) ->
                            pos.getY() < level.getSeaLevel() - 6
                                    && level.getFluidState(pos).is(FluidTags.WATER)
                                    && level.getFluidState(pos.above()).is(FluidTags.WATER),
                    RegisterSpawnPlacementsEvent.Operation.REPLACE
            );
            e.register(
                    ModEntities.LUMINA_RAY.get(),
                    SpawnPlacementTypes.IN_WATER,
                    Heightmap.Types.OCEAN_FLOOR,
                    (type, level, spawnType, pos, random) ->
                            pos.getY() < level.getSeaLevel() - 2
                                    && level.getFluidState(pos).is(FluidTags.WATER),
                    RegisterSpawnPlacementsEvent.Operation.REPLACE
            );
        });
        modBus.addListener(ModNetwork::register);
        modBus.addListener(HadalRiftNetwork::register);
        NeoForge.EVENT_BUS.register(ModEvents.class);
        NeoForge.EVENT_BUS.register(RiftMobIdentityEvents.class);
        NeoForge.EVENT_BUS.register(HadalRiftEvents.class);
        NeoForge.EVENT_BUS.register(ChasmideRefiningEvents.class);
        NeoForge.EVENT_BUS.register(DesolateRiftsEvents.class);
        NeoForge.EVENT_BUS.register(RiftideKeyItem.class);
        NeoForge.EVENT_BUS.register(RiftMiasmaEvents.class);
        NeoForge.EVENT_BUS.register(ModAdminCommands.class);
        NeoForge.EVENT_BUS.register(OceanSalvageSpawner.class);
        NeoForge.EVENT_BUS.register(CityBorderRenderer.class);
        NeoForge.EVENT_BUS.register(WaveEffectManager.class);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            modBus.addListener(ModClientEvents::registerLayers);
            modBus.addListener(HadalRiftClientEvents::registerLayers);
            modBus.addListener(HadalRiftClientEvents::registerKeys);
            modBus.addListener(HadalRiftClientEvents::registerClientExtensions);
            NeoForge.EVENT_BUS.addListener(HadalRiftClientEvents::onClientTick);
            modBus.addListener(ModClientEvents::registerRenderers);
            modBus.addListener(RiftArenaTentacleRenderer::onRegisterRenderers);
            NeoForge.EVENT_BUS.register(ClientWorldEffects.class);
            NeoForge.EVENT_BUS.register(CombatFxClient.class);
            NeoForge.EVENT_BUS.addListener(DesolateRiftsAtmosphere::onClientTick);
            NeoForge.EVENT_BUS.addListener(DesolateRiftsAtmosphere::onFogColor);
            NeoForge.EVENT_BUS.addListener(DesolateRiftsAtmosphere::onRenderFog);
        }
    }
}
