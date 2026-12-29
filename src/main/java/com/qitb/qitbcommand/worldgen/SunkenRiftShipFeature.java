package com.qitb.qitbcommand.worldgen;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Generates Sunken Rift Ships by loading authentic vanilla Minecraft shipwreck templates
 * (with masts, broken halves, sideways/upside-down wrecks, degraded hulls),
 * reskinning them into Desolate Rifts blocks, removing vanilla chests,
 * and scattering 4-10 waterlogged Rift Salvage Crates on and around the wreck.
 *
 * Uses a deterministic chunk-region grid so each large desolate_rifts biome
 * gets 1-2 ships without overcrowding.
 */
public class SunkenRiftShipFeature extends Feature<NoneFeatureConfiguration> {

    private static final int SEA_LEVEL = 62;
    private static final int BLOCK_FLAGS = 2;

    // 1 ship slot per 12x12 chunk region (~192x192 blocks) — gives 1-2 ships per big biome
    private static final int REGION_SIZE_CHUNKS = 12;

    private static final String[] SHIPWRECK_TEMPLATES = {
            "shipwreck/with_mast",
            "shipwreck/with_mast_degraded",
            "shipwreck/rightsideup_full",
            "shipwreck/rightsideup_full_degraded",
            "shipwreck/rightsideup_backhalf",
            "shipwreck/rightsideup_fronthalf",
            "shipwreck/upsidedown_full",
            "shipwreck/upsidedown_full_degraded",
            "shipwreck/upsidedown_backhalf",
            "shipwreck/upsidedown_fronthalf",
            "shipwreck/sideways_full",
            "shipwreck/sideways_full_degraded",
            "shipwreck/sideways_backhalf",
            "shipwreck/sideways_fronthalf"
    };

    public SunkenRiftShipFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();

        int chunkX = origin.getX() >> 4;
        int chunkZ = origin.getZ() >> 4;

        // Deterministic grid: pick exactly one target chunk per REGION_SIZE_CHUNKS x REGION_SIZE_CHUNKS cell
        int regX = Math.floorDiv(chunkX, REGION_SIZE_CHUNKS);
        int regZ = Math.floorDiv(chunkZ, REGION_SIZE_CHUNKS);
        long seed = level.getSeed() ^ (regX * 341873128712L) ^ (regZ * 132897987541L);
        RandomSource regRng = RandomSource.create(seed);
        int targetChunkX = regX * REGION_SIZE_CHUNKS + 2 + regRng.nextInt(REGION_SIZE_CHUNKS - 4);
        int targetChunkZ = regZ * REGION_SIZE_CHUNKS + 2 + regRng.nextInt(REGION_SIZE_CHUNKS - 4);

        if (chunkX != targetChunkX || chunkZ != targetChunkZ) {
            return false;
        }

        int cx = (chunkX << 4) + 8;
        int cz = (chunkZ << 4) + 8;

        // Confirm center & immediate surroundings are safely inside desolate_rifts
        ResourceKey<Biome> targetKey = ResourceKey.create(Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "desolate_rifts"));
        BiomeSource biomeSource = ctx.chunkGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getLevel().getChunkSource().randomState().sampler();
        int qy = QuartPos.fromBlock(SEA_LEVEL);
        int[][] checks = {{0, 0}, {10, 0}, {-10, 0}, {0, 10}, {0, -10}};
        for (int[] off : checks) {
            if (!biomeSource.getNoiseBiome(
                    QuartPos.fromBlock(cx + off[0]),
                    qy,
                    QuartPos.fromBlock(cz + off[1]),
                    sampler).is(targetKey)) {
                return false;
            }
        }

        Block riftStone = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_stone"));
        Block riftMoss = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_moss"));
        Block riftSlate = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_slate"));
        Block riftGrass = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_grass"));
        Block riftLantern = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_lantern_bulb"));
        Block riftCrate = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_salvage_crate"));
        Block riftRelayCrate = BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("qitbcommand", "rift_relay_crate"));

        if (riftStone == null || riftStone == Blocks.AIR) return false;
        if (riftMoss == null || riftMoss == Blocks.AIR) return false;
        if (riftSlate == null || riftSlate == Blocks.AIR) return false;

        ServerLevel serverLevel = level.getLevel();
        StructureTemplateManager manager = serverLevel.getStructureManager();

        String chosen = SHIPWRECK_TEMPLATES[random.nextInt(SHIPWRECK_TEMPLATES.length)];
        Optional<StructureTemplate> tplOpt = manager.get(ResourceLocation.withDefaultNamespace(chosen));
        if (tplOpt.isEmpty()) {
            return false;
        }
        StructureTemplate template = tplOpt.get();

        int floorY = findSolidFloor(level, cx, cz, riftStone, riftMoss, riftSlate, riftGrass);
        if (floorY < -54 || floorY > 28) {
            return false;
        }

        BlockState stoneState = riftStone.defaultBlockState();
        BlockState mossState = riftMoss.defaultBlockState();
        BlockState slateState = riftSlate.defaultBlockState();
        BlockState lanternState = (riftLantern != null && riftLantern != Blocks.AIR)
                ? riftLantern.defaultBlockState() : mossState;
        BlockState crateState = (riftCrate != null && riftCrate != Blocks.AIR)
                ? riftCrate.defaultBlockState() : null;
        if (crateState != null && crateState.hasProperty(BlockStateProperties.WATERLOGGED)) {
            crateState = crateState.setValue(BlockStateProperties.WATERLOGGED, true);
        }
        BlockState relayCrateState = (riftRelayCrate != null && riftRelayCrate != Blocks.AIR)
                ? riftRelayCrate.defaultBlockState() : crateState;
        if (relayCrateState != null && relayCrateState.hasProperty(BlockStateProperties.WATERLOGGED)) {
            relayCrateState = relayCrateState.setValue(BlockStateProperties.WATERLOGGED, true);
        }

        Rotation rotation = Rotation.getRandom(random);
        Vec3i size = template.getSize(rotation);
        int originX = cx - size.getX() / 2;
        int originZ = cz - size.getZ() / 2;

        // Sample center + 4 corners of the footprint.
        // Reject steep cliffs so the hull never gets buried inside a trench wall or floor,
        // and anchor to the average seabed height so it rests cleanly on top of the floor.
        int minFloor = floorY;
        int maxFloor = floorY;
        int sumFloor = 0;
        int[][] corners = {
                {cx, cz},
                {originX + 1, originZ + 1},
                {originX + size.getX() - 2, originZ + 1},
                {originX + 1, originZ + size.getZ() - 2},
                {originX + size.getX() - 2, originZ + size.getZ() - 2}
        };
        for (int[] c : corners) {
            int fy = findSolidFloor(level, c[0], c[1], riftStone, riftMoss, riftSlate, riftGrass);
            if (fy < -56) {
                return false; // Avoid placing over a bottomless void shaft
            }
            if (fy < minFloor) minFloor = fy;
            if (fy > maxFloor) maxFloor = fy;
            sumFloor += fy;
        }
        if (maxFloor - minFloor > 7) {
            return false; // Too steep — prevents burying inside trench walls
        }
        floorY = Math.round(sumFloor / (float) corners.length);
        // Ensure open water above center hull spot before placing
        if (!level.getBlockState(new BlockPos(cx, floorY + 2, cz)).is(Blocks.WATER)) {
            return false;
        }
        BlockPos placeOrigin = new BlockPos(originX, floorY, originZ);

        List<BlockPos> chestSpots = new ArrayList<>();
        BlockState finalRelayState = relayCrateState;

        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(rotation)
                .setMirror(Mirror.NONE)
                .setIgnoreEntities(true)
                .addProcessor(new StructureProcessor() {
                    @Override
                    public StructureTemplate.StructureBlockInfo processBlock(
                            LevelReader lvl,
                            BlockPos pos,
                            BlockPos pivot,
                            StructureTemplate.StructureBlockInfo origInfo,
                            StructureTemplate.StructureBlockInfo relInfo,
                            StructurePlaceSettings s) {
                        BlockState bs = relInfo.state();
                        if (bs.isAir() || bs.is(Blocks.WATER) || bs.is(Blocks.STRUCTURE_VOID)) {
                            return null; // Preserve surrounding rift water
                        }

                        // Replace vanilla shipwreck chests/barrels with OP Rift Relay Crates
                        if (bs.is(Blocks.CHEST) || bs.is(Blocks.TRAPPED_CHEST) || bs.is(Blocks.BARREL)) {
                            chestSpots.add(relInfo.pos());
                            if (finalRelayState != null) {
                                return new StructureTemplate.StructureBlockInfo(relInfo.pos(), finalRelayState, null);
                            }
                            return null;
                        }

                        long h = (relInfo.pos().getX() * 374761393L)
                                ^ (relInfo.pos().getY() * 668265263L)
                                ^ (relInfo.pos().getZ() * 1274126177L);
                        float r = ((Math.abs(h) % 1000) / 1000.0f);

                        BlockState mapped = mapShipBlock(bs, r, stoneState, mossState, slateState, lanternState);
                        if (mapped.hasProperty(BlockStateProperties.WATERLOGGED)) {
                            mapped = mapped.setValue(BlockStateProperties.WATERLOGGED, true);
                        }
                        return new StructureTemplate.StructureBlockInfo(relInfo.pos(), mapped, null);
                    }

                    @Override
                    protected StructureProcessorType<?> getType() {
                        return StructureProcessorType.BLOCK_IGNORE;
                    }
                });

        template.placeInWorld(level, placeOrigin, placeOrigin, settings, random, BLOCK_FLAGS);
        RiftShipSavedData.get(serverLevel).recordShip(new BlockPos(cx, floorY, cz));

        // Scatter additional waterlogged Rift Salvage Crates so the wreck always has 4-10 total
        if (crateState != null) {
            int targetTotal = 4 + random.nextInt(7); // 4..10 inclusive
            int placedCrates = chestSpots.size();
            int attempts = 0;
            while (placedCrates < targetTotal && attempts < 48) {
                attempts++;
                int dx = random.nextInt(Math.max(4, size.getX() + 4)) - 2;
                int dz = random.nextInt(Math.max(4, size.getZ() + 4)) - 2;
                int wx = placeOrigin.getX() + dx;
                int wz = placeOrigin.getZ() + dz;

                // Keep within safe 1-chunk WorldGenRegion border around target chunk
                if (Math.abs((wx >> 4) - chunkX) > 1 || Math.abs((wz >> 4) - chunkZ) > 1) {
                    continue;
                }

                // Scan down near the hull for a solid block with water directly above
                for (int y = Math.min(SEA_LEVEL - 2, floorY + size.getY() + 2); y >= floorY - 3; y--) {
                    BlockPos p = new BlockPos(wx, y, wz);
                    BlockState cur = level.getBlockState(p);
                    BlockState below = level.getBlockState(p.below());
                    if (cur.is(Blocks.WATER) && !below.is(Blocks.WATER) && !below.isAir()
                            && !below.is(riftCrate)) {
                        level.setBlock(p, crateState, BLOCK_FLAGS);
                        placedCrates++;
                        break;
                    }
                }
            }
        }

        return true;
    }

    private static BlockState mapShipBlock(BlockState orig, float r,
            BlockState stone, BlockState moss, BlockState slate, BlockState lantern) {
        if (orig.is(BlockTags.LOGS)) {
            return (r < 0.06f) ? lantern : slate;
        }
        if (orig.is(BlockTags.PLANKS)) {
            if (r < 0.05f) return lantern;
            if (r < 0.42f) return moss;
            if (r < 0.78f) return stone;
            return slate;
        }
        if (orig.is(BlockTags.WOODEN_STAIRS)) {
            return copyProps(orig, Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState());
        }
        if (orig.is(BlockTags.WOODEN_SLABS)) {
            return copyProps(orig, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
        }
        if (orig.is(BlockTags.WOODEN_FENCES)) {
            return copyProps(orig, Blocks.NETHER_BRICK_FENCE.defaultBlockState());
        }
        if (orig.is(BlockTags.WOODEN_TRAPDOORS)) {
            return copyProps(orig, Blocks.WARPED_TRAPDOOR.defaultBlockState());
        }
        if (orig.is(BlockTags.WOODEN_DOORS)) {
            return copyProps(orig, Blocks.WARPED_DOOR.defaultBlockState());
        }
        if (orig.is(Blocks.LANTERN) || orig.is(Blocks.TORCH) || orig.is(Blocks.GLOWSTONE)) {
            return lantern;
        }
        return (r < 0.5f) ? stone : slate;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static BlockState copyProps(BlockState src, BlockState dst) {
        for (Property prop : src.getProperties()) {
            if (dst.hasProperty(prop)) {
                dst = dst.setValue(prop, src.getValue(prop));
            }
        }
        return dst;
    }

    private static int findSolidFloor(WorldGenLevel level, int x, int z,
            Block bStone, Block bMoss, Block bSlate, Block bGrass) {
        for (int y = SEA_LEVEL - 6; y >= -58; y--) {
            BlockState s = level.getBlockState(new BlockPos(x, y, z));
            if (s.is(Blocks.WATER) || s.isAir() || s.is(Blocks.BEDROCK)) continue;
            if (s.is(bStone) || s.is(bMoss) || s.is(bSlate) || (bGrass != null && s.is(bGrass))
                    || s.is(Blocks.DEEPSLATE) || s.is(Blocks.STONE)) {
                return y;
            }
        }
        return -63;
    }
}
