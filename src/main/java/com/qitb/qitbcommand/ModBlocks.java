package com.qitb.qitbcommand;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.BlockState;

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(QitBCommandMod.MODID);

    public static final DeferredBlock<Block> DISPATCH_DESK = BLOCKS.register(
            "dispatch_desk",
            () -> new DispatchDeskBlock(BlockBehaviour.Properties.of()
                    .strength(3.0f, 6.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops())
    );

    public static final DeferredBlock<Block> RIFT_SALVAGE_CRATE = BLOCKS.register(
            "rift_salvage_crate",
            RiftSalvageCrateBlock::new
    );

    public static final DeferredBlock<Block> SALVAGE_CRATE = BLOCKS.register(
            "salvage_crate",
            SalvageCrateBlock::new
    );

    public static final DeferredBlock<Block> CITY_FLAG = BLOCKS.register(
            "city_flag",
            CityFlagBlock::new
    );

    public static final DeferredBlock<Block> SUNKEN_RELAY = BLOCKS.register(
            "sunken_relay",
            SunkenRelayBlock::new
    );

    public static final DeferredBlock<Block> MINERAL_OUTCROP = BLOCKS.register(
            "mineral_outcrop",
            MineralOutcropBlock::new
    );

    public static final DeferredBlock<Block> HYDRO_VENT = BLOCKS.register(
            "hydro_vent",
            HydroVentBlock::new
    );

    public static final DeferredBlock<LiquidBlock> ICHRINE = BLOCKS.register(
            "ichrine",
            () -> new LiquidBlock(ModFluids.ICHRINE_SOURCE.get(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(100.0F)
                    .noCollission()
                    .noLootTable()
                    .lightLevel(s -> 12)
            )
    );

    public static final DeferredBlock<LiquidBlock> SPENT_ICHRINE = BLOCKS.register(
            "spent_ichrine",
            () -> new LiquidBlock(ModFluids.SPENT_ICHRINE_SOURCE.get(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_YELLOW)
                    .strength(100.0F)
                    .noCollission()
                    .noLootTable()
                    .lightLevel(s -> 0)
            )
    );

    public static final DeferredBlock<Block> OXYGEN_GEYSER = BLOCKS.register(
            "oxygen_geyser",
            OxygenGeyserBlock::new
    );

    public static final DeferredBlock<Block> GLOW_ANEMONE = BLOCKS.register(
            "glow_anemone",
            GlowAnemoneBlock::new
    );
    public static final DeferredBlock<CrimsonAnemoneBlock> CRIMSON_ANEMONE = BLOCKS.register("crimson_anemone", CrimsonAnemoneBlock::new);
    public static final DeferredBlock<RiftAnemoneBlock> RIFT_ANEMONE = BLOCKS.register("rift_anemone", RiftAnemoneBlock::new);
    public static final DeferredBlock<KelpAnemoneBlock> KELP_ANEMONE = BLOCKS.register("kelp_anemone", KelpAnemoneBlock::new);


    public static final DeferredBlock<RiftRemainsBlock> RIFT_REMAINS = BLOCKS.register("rift_remains", RiftRemainsBlock::new);
    public static final DeferredBlock<VoidKelpBlock> VOID_KELP = BLOCKS.register("void_kelp", VoidKelpBlock::new);
    public static final DeferredBlock<RiftTendrilBlock> RIFT_TENDRIL = BLOCKS.register("rift_tendril", RiftTendrilBlock::new);

    public static final DeferredBlock<Block> RIFT_GRASS = BLOCKS.register(
            "rift_grass",
            () -> new RiftGrassBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(1.2F, 3.0F)
                    .sound(SoundType.MOSS)
                    .lightLevel((BlockState state) -> 4)
            )
    );

    public static final DeferredBlock<Block> RIFT_MOSS = BLOCKS.register(
            "rift_moss",
            () -> new RiftMossBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(1.5F, 4.0F)
                    .sound(SoundType.MOSS)
                    .lightLevel((BlockState state) -> 3)
            )
    );

    public static final DeferredBlock<Block> RIFT_SLATE = BLOCKS.register(
            "rift_slate",
            () -> new RiftSlateBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .strength(2.2F, 6.0F)
                    .sound(SoundType.DEEPSLATE)
            )
    );

    public static final DeferredBlock<Block> RIFT_STONE = BLOCKS.register(
            "rift_stone",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .strength(1.8F, 6.0F)
                    .sound(SoundType.STONE)
                    .requiresCorrectToolForDrops()
            )
    );

    public static final DeferredBlock<Block> TRENCHITE = BLOCKS.register(
            "trenchite",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(1.8F, 6.0F)
                    .sound(SoundType.STONE)
                    .requiresCorrectToolForDrops()
            )
    );

    public static final DeferredBlock<Block> TRENCHITE_SPIKE = BLOCKS.register(
            "trenchite_spike",
            () -> new TrenchiteSpikeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(1.5F, 4.0F)
                    .sound(SoundType.AMETHYST)
                    .noOcclusion()
            )
    );

    public static final DeferredBlock<Block> TRENCHITE_PILLAR_BLOCK = BLOCKS.register(
            "trenchite_pillar_block",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(2.2F, 6.0F)
                    .sound(SoundType.STONE)
                    .requiresCorrectToolForDrops()
            )
    );

    public static final DeferredBlock<Block> RIFTIDE_STALACTITE = BLOCKS.register(
            "riftide_stalactite",
            () -> new RiftideStalactiteBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(0.8F, 2.0F)
                    .sound(SoundType.DRIPSTONE_BLOCK)
                    .noOcclusion()
            )
    );

    public static final DeferredBlock<Block> DEAD_ANEMONE = BLOCKS.register(
            "dead_anemone",
            () -> new DeadAnemoneBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(0.4F, 1.0F)
                    .sound(SoundType.CORAL_BLOCK)
                    .noCollission()
                    .noOcclusion()
            )
    );

    public static final DeferredBlock<Block> SILT_CRUST = BLOCKS.register(
            "silt_crust",
            () -> new SiltCrustBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(0.6F, 1.5F)
                    .sound(SoundType.SAND)
            )
    );

    public static final DeferredBlock<Block> CHASMIDE_ORE = BLOCKS.register(
            "chasmide_ore",
            () -> new ChasmideOreBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(3.0F, 9.0F)
                    .sound(SoundType.STONE)
                    .requiresCorrectToolForDrops()
            )
    );

    public static final DeferredBlock<Block> RIFT_LANTERN_BULB = BLOCKS.register(
            "rift_lantern_bulb",
            () -> new RiftLanternBulbBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(0.8F, 2.0F)
                    .sound(SoundType.SHROOMLIGHT)
                    .lightLevel((BlockState state) -> 9)
            )
    );

    public static final DeferredBlock<Block> RIFT_FLOATER = BLOCKS.register(
            "rift_floater",
            RiftFloaterBlock::new
    );

    public static final DeferredBlock<Block> RIFT_BUOY = BLOCKS.register(
            "rift_buoy",
            RiftBuoyBlock::new
    );

    public static final DeferredBlock<Block> TRENCH_PYLON = BLOCKS.register(
            "trench_pylon",
            () -> new TrenchPylonBlock(BlockBehaviour.Properties.of()
                    .strength(3.5F, 8.0F)
                    .sound(SoundType.AMETHYST)
                    .noOcclusion()
                    .lightLevel(state -> TrenchPylonBlock.isActive(state) ? 15 : 3))
    );

    public static final DeferredBlock<Block> RIFT_ALTAR = BLOCKS.register(
            "rift_altar",
            () -> new RiftAltarBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(5.0F, 1200.0F)
                    .sound(SoundType.AMETHYST)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()
                    .lightLevel(state -> RiftAltarBlock.isActive(state) ? 14 : 7))
    );

    public static final DeferredBlock<Block> ABYSSAL_BALLAST = BLOCKS.register(
            "abyssal_ballast",
            () -> new AbyssalBallastBlock(BlockBehaviour.Properties.of()
                    .strength(2.0F, 6.0F)
                    .sound(SoundType.SLIME_BLOCK)
                    .noOcclusion()
                    .lightLevel(state -> 12))
    );

    public static final DeferredBlock<Block> SEALED_VAULT_WALL = BLOCKS.register(
            "sealed_vault_wall",
            () -> new SealedVaultWallBlock(BlockBehaviour.Properties.of()
                    .strength(3.5F, 3600000.0F)
                    .sound(SoundType.DEEPSLATE_BRICKS))
    );

    public static final DeferredBlock<Block> VAULT_SEAL_LOCK = BLOCKS.register(
            "vault_seal_lock",
            () -> new VaultSealLockBlock(BlockBehaviour.Properties.of()
                    .strength(3.5F, 3600000.0F)
                    .sound(SoundType.AMETHYST)
                    .lightLevel(state -> state.getValue(VaultSealLockBlock.UNLOCKED) ? 8 : 5))
    );

    public static final DeferredBlock<Block> RIFT_VAULT_BRICK = BLOCKS.register(
            "rift_vault_brick",
            () -> new RiftVaultBrickBlock(BlockBehaviour.Properties.of()
                    .strength(3.5F, 3600000.0F)
                    .sound(SoundType.DEEPSLATE_BRICKS))
    );

    public static final DeferredBlock<Block> RIFT_RELAY_CRATE = BLOCKS.register(
            "rift_relay_crate",
            RiftRelayCrateBlock::new
    );

    public static final DeferredBlock<Block> VAULT_RELIC_CRATE = BLOCKS.register(
            "vault_relic_crate",
            VaultRelicCrateBlock::new
    );
}
