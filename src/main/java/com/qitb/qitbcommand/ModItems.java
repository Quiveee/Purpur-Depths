package com.qitb.qitbcommand;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(QitBCommandMod.MODID);

    public static final DeferredItem<BlockItem> DISPATCH_DESK = ITEMS.registerSimpleBlockItem(
            "dispatch_desk", ModBlocks.DISPATCH_DESK
    );

    public static final DeferredItem<BlockItem> CITY_FLAG = ITEMS.registerSimpleBlockItem(
            "city_flag", ModBlocks.CITY_FLAG
    );

    public static final DeferredItem<BlockItem> RIFT_SALVAGE_CRATE = ITEMS.registerSimpleBlockItem(
            "rift_salvage_crate", ModBlocks.RIFT_SALVAGE_CRATE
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

    public static final DeferredItem<Item> PYLON_BEACON = ITEMS.register(
            "pylon_beacon",
            () -> new RecallBeaconItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.RARE),
                    RecallBeaconItem.Variant.PYLON
            )
    );

    public static final DeferredItem<Item> DEEP_RECALL = ITEMS.register(
            "deep_recall",
            () -> new RecallBeaconItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.RARE),
                    RecallBeaconItem.Variant.DEEP
            )
    );

    public static final DeferredItem<Item> SURVEY_SEXTANT = ITEMS.register(
            "survey_sextant",
            () -> new SurveySextantItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<Item> DRIFT_BOTTLE = ITEMS.register(
            "drift_bottle",
            () -> new DriftBottleItem(new Item.Properties().stacksTo(16))
    );

    public static final DeferredItem<BlockItem> MINERAL_OUTCROP = ITEMS.registerSimpleBlockItem(
            "mineral_outcrop", ModBlocks.MINERAL_OUTCROP
    );

    public static final DeferredItem<BlockItem> HYDRO_VENT = ITEMS.registerSimpleBlockItem(
            "hydro_vent", ModBlocks.HYDRO_VENT
    );

    public static final DeferredItem<BucketItem> ICHRINE_BUCKET = ITEMS.register(
            "ichrine_bucket",
            () -> new BucketItem(ModFluids.ICHRINE_SOURCE.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );

    public static final DeferredItem<BucketItem> SPENT_ICHRINE_BUCKET = ITEMS.register(
            "spent_ichrine_bucket",
            () -> new BucketItem(ModFluids.SPENT_ICHRINE_SOURCE.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );

    public static final DeferredItem<BlockItem> SUNKEN_RELAY = ITEMS.registerSimpleBlockItem(
            "sunken_relay", ModBlocks.SUNKEN_RELAY
    );

    public static final DeferredItem<Item> SALVAGE_SONAR = ITEMS.register(
            "salvage_sonar",
            () -> new SalvageSonarItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<BlockItem> OXYGEN_GEYSER = ITEMS.registerSimpleBlockItem(
            "oxygen_geyser", ModBlocks.OXYGEN_GEYSER
    );

    public static final DeferredItem<BlockItem> GLOW_ANEMONE = ITEMS.registerSimpleBlockItem(
            "glow_anemone", ModBlocks.GLOW_ANEMONE
    );

    public static final DeferredItem<Item> BRASS_DIVING_HELMET = ITEMS.register(
            "brass_diving_helmet",
            () -> new ArmorItem(ArmorMaterials.IRON, ArmorItem.Type.HELMET,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(18)))
    );

    public static final DeferredItem<Item> ABYSSAL_FLIPPERS = ITEMS.register(
            "abyssal_flippers",
            () -> new ArmorItem(ArmorMaterials.LEATHER, ArmorItem.Type.BOOTS,
                    new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(14)))
    );

    public static final DeferredItem<Item> KELP_JERKY = ITEMS.register(
            "kelp_jerky",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(7)
                    .saturationModifier(0.8f)
                    .effect(() -> new MobEffectInstance(MobEffects.WATER_BREATHING, 400, 0), 1.0f)
                    .build()))
    );

    public static final DeferredItem<Item> RIFTFANG = ITEMS.register(
            "riftfang",
            RiftfangItem::new
    );

    public static final DeferredItem<Item> RIFT_SHARK_SPAWN_EGG = ITEMS.register(
            "rift_shark_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.RIFT_SHARK, 0x3A4A58, 0x66F0FF, new Item.Properties())
    );

    public static final DeferredItem<Item> ABYSSAL_MAW_SPAWN_EGG = ITEMS.register(
            "abyssal_maw_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.ABYSSAL_MAW, 0x181A22, 0xFF9E2C, new Item.Properties())
    );

    public static final DeferredItem<Item> LUMINA_RAY_SPAWN_EGG = ITEMS.register(
            "lumina_ray_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.LUMINA_RAY, 0x102848, 0x40E0EE, new Item.Properties())
    );

    public static final DeferredItem<Item> ABYSSAL_CHARM = ITEMS.register(
            "abyssal_charm",
            AbyssalCharmItem::new
    );

    public static final DeferredItem<Item> TIDEBREAKER = ITEMS.register(
            "tidebreaker",
            TidebreakerItem::new
    );

    public static final DeferredItem<Item> CAPTAINS_LOG = ITEMS.register(
            "captains_log",
            () -> new CaptainsLogItem(new Item.Properties().stacksTo(16))
    );

    public static final DeferredItem<Item> RIFTCALLER =
            ITEMS.register("riftcaller", RiftcallerItem::new);
    public static final DeferredItem<Item> ANEMONE_PETALS = ITEMS.registerSimpleItem(
            "anemone_petals", new Item.Properties());
    public static final DeferredItem<Item> CRIMSON_PETALS = ITEMS.registerSimpleItem("crimson_petals", new Item.Properties());
    public static final DeferredItem<Item> VIOLET_PETALS = ITEMS.registerSimpleItem("violet_petals", new Item.Properties());
    public static final DeferredItem<Item> EMERALD_PETALS = ITEMS.registerSimpleItem("emerald_petals", new Item.Properties());
    public static final DeferredItem<net.minecraft.world.item.BlockItem> CRIMSON_ANEMONE_ITEM = ITEMS.registerSimpleBlockItem("crimson_anemone", ModBlocks.CRIMSON_ANEMONE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> RIFT_ANEMONE_ITEM = ITEMS.registerSimpleBlockItem("rift_anemone", ModBlocks.RIFT_ANEMONE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> KELP_ANEMONE_ITEM = ITEMS.registerSimpleBlockItem("kelp_anemone", ModBlocks.KELP_ANEMONE);



    public static final DeferredItem<Item> ABYSSAL_REBREATHER = ITEMS.register(
            "abyssal_rebreather",
            AbyssalRebreatherItem::new
    );

    public static final DeferredItem<Item> THERMAL_FLARE = ITEMS.register(
            "thermal_flare",
            ThermalFlareItem::new
    );

    public static final DeferredItem<Item> BRINE_FLASK = ITEMS.register(
            "brine_flask",
            () -> new BrineFlaskItem(BrineFlaskItem.Variant.BASE)
    );

    public static final DeferredItem<Item> BRINE_FLASK_VISION = ITEMS.register(
            "brine_flask_vision",
            () -> new BrineFlaskItem(BrineFlaskItem.Variant.VISION)
    );

    public static final DeferredItem<Item> BRINE_FLASK_VIGOR = ITEMS.register(
            "brine_flask_vigor",
            () -> new BrineFlaskItem(BrineFlaskItem.Variant.VIGOR)
    );

    public static final DeferredItem<Item> BRINE_FLASK_DEEP = ITEMS.register(
            "brine_flask_deep",
            () -> new BrineFlaskItem(BrineFlaskItem.Variant.DEEP)
    );

    public static final DeferredItem<Item> TIDEHOOK_GRAPPLE = ITEMS.register(
            "tidehook_grapple",
            TidehookGrappleItem::new
    );

    public static final DeferredItem<Item> KELP_GRAZER_SPAWN_EGG = ITEMS.register(
            "kelp_grazer_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.KELP_GRAZER, 0x2A6B62, 0x7AF2C8, new Item.Properties())
    );

    public static final DeferredItem<Item> KELP_SAC = ITEMS.register(
            "kelp_sac",
            KelpSacItem::new
    );

    public static final DeferredItem<BlockItem> RIFT_REMAINS_ITEM = ITEMS.registerSimpleBlockItem("rift_remains", ModBlocks.RIFT_REMAINS);
    public static final DeferredItem<BlockItem> VOID_KELP_ITEM = ITEMS.registerSimpleBlockItem("void_kelp", ModBlocks.VOID_KELP);
    public static final DeferredItem<BlockItem> RIFT_TENDRIL_ITEM = ITEMS.registerSimpleBlockItem("rift_tendril", ModBlocks.RIFT_TENDRIL);

    public static final DeferredItem<BlockItem> RIFT_GRASS = ITEMS.register(
            "rift_grass",
            () -> new BlockItem(ModBlocks.RIFT_GRASS.get(), new Item.Properties())
    );

    public static final DeferredItem<BlockItem> RIFT_MOSS = ITEMS.register(
            "rift_moss",
            () -> new BlockItem(ModBlocks.RIFT_MOSS.get(), new Item.Properties())
    );

    public static final DeferredItem<BlockItem> RIFT_SLATE = ITEMS.register(
            "rift_slate",
            () -> new BlockItem(ModBlocks.RIFT_SLATE.get(), new Item.Properties())
    );

    public static final DeferredItem<BlockItem> RIFT_STONE = ITEMS.register(
            "rift_stone",
            () -> new BlockItem(ModBlocks.RIFT_STONE.get(), new Item.Properties())
    );

    public static final DeferredItem<BlockItem> TRENCHITE = ITEMS.registerSimpleBlockItem(
            "trenchite", ModBlocks.TRENCHITE
    );
    public static final DeferredItem<BlockItem> TRENCHITE_SPIKE = ITEMS.registerSimpleBlockItem(
            "trenchite_spike", ModBlocks.TRENCHITE_SPIKE
    );
    public static final DeferredItem<BlockItem> TRENCHITE_PILLAR_BLOCK = ITEMS.registerSimpleBlockItem(
            "trenchite_pillar_block", ModBlocks.TRENCHITE_PILLAR_BLOCK
    );
    public static final DeferredItem<BlockItem> RIFTIDE_STALACTITE = ITEMS.registerSimpleBlockItem(
            "riftide_stalactite", ModBlocks.RIFTIDE_STALACTITE
    );
    public static final DeferredItem<BlockItem> DEAD_ANEMONE = ITEMS.registerSimpleBlockItem(
            "dead_anemone", ModBlocks.DEAD_ANEMONE
    );
    public static final DeferredItem<BlockItem> SILT_CRUST = ITEMS.registerSimpleBlockItem(
            "silt_crust", ModBlocks.SILT_CRUST
    );
    public static final DeferredItem<BlockItem> CHASMIDE_ORE = ITEMS.registerSimpleBlockItem(
            "chasmide_ore", ModBlocks.CHASMIDE_ORE
    );

    public static final DeferredItem<Item> RIFTIDE_DUST = ITEMS.registerSimpleItem(
            "riftide_dust", new Item.Properties()
    );
    public static final DeferredItem<Item> DRIED_FIBER = ITEMS.registerSimpleItem(
            "dried_fiber", new Item.Properties()
    );
    public static final DeferredItem<Item> SALT = ITEMS.registerSimpleItem(
            "salt", new Item.Properties()
    );
    public static final DeferredItem<Item> SULFUR = ITEMS.registerSimpleItem(
            "sulfur", new Item.Properties()
    );
    public static final DeferredItem<Item> TRENCHITE_GRIT = ITEMS.registerSimpleItem(
            "trenchite_grit", new Item.Properties()
    );

    public static final DeferredItem<Item> RIAFTANT_ORE = ITEMS.registerSimpleItem(
            "riaftant_ore", new Item.Properties()
    );

    public static final DeferredItem<BlockItem> RIFT_LANTERN_BULB = ITEMS.register(
            "rift_lantern_bulb",
            () -> new BlockItem(ModBlocks.RIFT_LANTERN_BULB.get(), new Item.Properties())
    );

    public static final DeferredItem<Item> HADAL_RIFT_MASK = ITEMS.register(
            "hadal_rift_mask",
            () -> new HadalRiftArmorItem(ModArmorMaterials.HADAL_RIFT, ArmorItem.Type.HELMET,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(33)))
    );

    public static final DeferredItem<Item> HADAL_RIFT_SHELL = ITEMS.register(
            "hadal_rift_shell",
            () -> new HadalRiftArmorItem(ModArmorMaterials.HADAL_RIFT, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(33)))
    );

    public static final DeferredItem<Item> HADAL_RIFT_GREAVES = ITEMS.register(
            "hadal_rift_greaves",
            () -> new HadalRiftArmorItem(ModArmorMaterials.HADAL_RIFT, ArmorItem.Type.LEGGINGS,
                    new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(33)))
    );

    public static final DeferredItem<Item> HADAL_RIFT_TREADS = ITEMS.register(
            "hadal_rift_treads",
            () -> new HadalRiftArmorItem(ModArmorMaterials.HADAL_RIFT, ArmorItem.Type.BOOTS,
                    new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(33)))
    );

    public static final DeferredItem<Item> CHASMIDE_INGOT = ITEMS.registerSimpleItem(
            "chasmide_ingot", new Item.Properties()
    );

    public static final DeferredItem<Item> CHASMIDE_HADAL_MASK = ITEMS.register(
            "chasmide_hadal_mask",
            () -> new ChasmideHadalArmorItem(ModArmorMaterials.CHASMIDE_HADAL, ArmorItem.Type.HELMET,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(37)))
    );

    public static final DeferredItem<Item> CHASMIDE_HADAL_SHELL = ITEMS.register(
            "chasmide_hadal_shell",
            () -> new ChasmideHadalArmorItem(ModArmorMaterials.CHASMIDE_HADAL, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(37)))
    );

    public static final DeferredItem<Item> CHASMIDE_HADAL_GREAVES = ITEMS.register(
            "chasmide_hadal_greaves",
            () -> new ChasmideHadalArmorItem(ModArmorMaterials.CHASMIDE_HADAL, ArmorItem.Type.LEGGINGS,
                    new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(37)))
    );

    public static final DeferredItem<Item> CHASMIDE_HADAL_TREADS = ITEMS.register(
            "chasmide_hadal_treads",
            () -> new ChasmideHadalArmorItem(ModArmorMaterials.CHASMIDE_HADAL, ArmorItem.Type.BOOTS,
                    new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(37)))
    );

    public static final DeferredItem<Item> VOID_TRENCH_SABRE = ITEMS.register(
            "void_trench_sabre",
            () -> new VoidTrenchSabreItem(new Item.Properties().durability(650))
    );

    public static final DeferredItem<BlockItem> RIFT_FLOATER = ITEMS.registerSimpleBlockItem(
            "rift_floater", ModBlocks.RIFT_FLOATER
    );

    public static final DeferredItem<Item> RIFT_FLOATER_MEMBRANE = ITEMS.registerSimpleItem(
            "rift_floater_membrane", new Item.Properties()
    );

    public static final DeferredItem<BlockItem> RIFT_BUOY = ITEMS.registerSimpleBlockItem(
            "rift_buoy", ModBlocks.RIFT_BUOY
    );

    public static final DeferredItem<BlockItem> TRENCH_PYLON = ITEMS.registerSimpleBlockItem(
            "trench_pylon", ModBlocks.TRENCH_PYLON
    );

    public static final DeferredItem<BlockItem> RIFT_ALTAR = ITEMS.registerSimpleBlockItem(
            "rift_altar", ModBlocks.RIFT_ALTAR
    );

    public static final DeferredItem<Item> RIFT_CORE = ITEMS.register(
            "rift_core",
            RiftCoreItem::new
    );

    public static final DeferredItem<BlockItem> ABYSSAL_BALLAST = ITEMS.registerSimpleBlockItem(
            "abyssal_ballast", ModBlocks.ABYSSAL_BALLAST
    );

    public static final DeferredItem<BlockItem> SEALED_VAULT_WALL = ITEMS.registerSimpleBlockItem(
            "sealed_vault_wall", ModBlocks.SEALED_VAULT_WALL
    );

    public static final DeferredItem<BlockItem> VAULT_SEAL_LOCK = ITEMS.registerSimpleBlockItem(
            "vault_seal_lock", ModBlocks.VAULT_SEAL_LOCK
    );

    public static final DeferredItem<BlockItem> RIFT_VAULT_BRICK = ITEMS.registerSimpleBlockItem(
            "rift_vault_brick", ModBlocks.RIFT_VAULT_BRICK
    );

    public static final DeferredItem<Item> KRAKEN_VAULT_KEY = ITEMS.registerSimpleItem(
            "kraken_vault_key", new Item.Properties().stacksTo(16)
    );

    public static final DeferredItem<Item> RIFTIDE_KEY = ITEMS.register(
            "riftide_key",
            RiftideKeyItem::new
    );


    public static final DeferredItem<Item> TRENCH_COMPASS = ITEMS.register(
            "trench_compass",
            TrenchCompassItem::new
    );

    public static final DeferredItem<Item> HADAL_TONIC = ITEMS.register(
            "hadal_tonic",
            HadalTonicItem::new
    );

    public static final DeferredItem<BlockItem> RIFT_RELAY_CRATE = ITEMS.registerSimpleBlockItem(
            "rift_relay_crate", ModBlocks.RIFT_RELAY_CRATE
    );

    public static final DeferredItem<BlockItem> VAULT_RELIC_CRATE = ITEMS.registerSimpleBlockItem(
            "vault_relic_crate", ModBlocks.VAULT_RELIC_CRATE
    );

    public static final DeferredItem<Item> VAULT_COMPASS = ITEMS.register(
            "vault_compass",
            VaultCompassItem::new
    );

    public static final DeferredItem<Item> RIFT_GUIDE_BOOK = ITEMS.register(
            "rift_guide_book",
            RiftGuideBookItem::new
    );

    public static final DeferredItem<Item> RIFT_PIRANHA_SPAWN_EGG = ITEMS.register(
            "rift_piranha_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.RIFT_PIRANHA, 0x2A1B3D, 0xD890E8, new Item.Properties())
    );

    public static final DeferredItem<Item> RIFT_KRAKEN_SPAWN_EGG = ITEMS.register(
            "rift_kraken_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.RIFT_KRAKEN, 0x1A1229, 0xB86DF2, new Item.Properties())
    );

    public static final DeferredItem<Item> ABYSSAL_SHARK_SCALE = ITEMS.registerSimpleItem(
            "abyssal_shark_scale", new Item.Properties()
    );

    public static final DeferredItem<Item> RIFT_SMITHING_TEMPLATE = ITEMS.registerSimpleItem(
            "rift_smithing_template", new Item.Properties()
    );

    public static final DeferredItem<Item> ABYSSAL_SLASHER = ITEMS.register(
            "abyssal_slasher",
            () -> new AbyssalSlasherItem(new Item.Properties().durability(2031))
    );
}
