package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.ModNetwork;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(QitBCommandMod.MODID)
public class QitBCommandMod {
    public static final String MODID = "qitbcommand";

    public QitBCommandMod(IEventBus modBus, ModContainer container) {
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        modBus.addListener(ModNetwork::register);
        NeoForge.EVENT_BUS.register(ModEvents.class);
        NeoForge.EVENT_BUS.register(ModAdminCommands.class);
        NeoForge.EVENT_BUS.register(OceanSalvageSpawner.class);
        NeoForge.EVENT_BUS.register(CityBorderRenderer.class);
        NeoForge.EVENT_BUS.register(WaveEffectManager.class);
    }
}
