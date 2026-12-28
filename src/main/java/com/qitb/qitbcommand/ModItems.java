package com.qitb.qitbcommand;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(QitBCommandMod.MODID);

    public static final DeferredItem<BlockItem> DISPATCH_DESK = ITEMS.registerSimpleBlockItem(
            "dispatch_desk", ModBlocks.DISPATCH_DESK
    );

    public static final DeferredItem<BlockItem> SALVAGE_CRATE = ITEMS.registerSimpleBlockItem(
            "salvage_crate", ModBlocks.SALVAGE_CRATE
    );

    public static final DeferredItem<Item> SUPPLY_FLARE_GUN = ITEMS.register(
            "supply_flare_gun",
            () -> new SupplyFlareItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<Item> RECALL_BEACON = ITEMS.register(
            "recall_beacon",
            () -> new RecallBeaconItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<Item> SURVEY_SEXTANT = ITEMS.register(
            "survey_sextant",
            () -> new SurveySextantItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<Item> DRIFT_BOTTLE = ITEMS.register(
            "drift_bottle",
            () -> new DriftBottleItem(new Item.Properties().stacksTo(16))
    );

    public static final DeferredItem<BlockItem> SUNKEN_RELAY = ITEMS.registerSimpleBlockItem(
            "sunken_relay", ModBlocks.SUNKEN_RELAY
    );

    public static final DeferredItem<Item> SALVAGE_SONAR = ITEMS.register(
            "salvage_sonar",
            () -> new SalvageSonarItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<Item> TIDEBREAKER = ITEMS.register(
            "tidebreaker",
            TidebreakerItem::new
    );

    public static final DeferredItem<Item> CAPTAINS_LOG = ITEMS.register(
            "captains_log",
            () -> new CaptainsLogItem(new Item.Properties().stacksTo(16))
    );
}
