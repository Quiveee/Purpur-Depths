package com.qitb.qitbcommand;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public class RiftideKeyItem extends Item {
    public static final ResourceKey<Level> KRATH = ResourceKey.create(
            Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "krath"));
    private static final ResourceKey<Biome> DESOLATE_RIFTS = ResourceKey.create(
            Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "desolate_rifts"));

    private static final int MIN_ENTRY_Y = 215;
    private static final int MAX_ENTRY_Y = 230;
    // Ceiling spikes can hang well below the top bedrock layer, so any bedrock above the seabed counts as ceiling.
    private static final int CEILING_BEDROCK_MIN_Y = 100;
    private static final int ENTRY_SEARCH_RADIUS = 16;
    private static final int HOLE_CARVE_MIN_Y = 120;
    private static final int USE_COOLDOWN_TICKS = 40;
    private static final double HOLE_PARTICLE_RANGE = 128.0D;

    private static final String KEY_RETURN_SET = "qitb_krath_return_set";
    private static final String KEY_RETURN_X = "qitb_krath_return_x";
    private static final String KEY_RETURN_Y = "qitb_krath_return_y";
    private static final String KEY_RETURN_Z = "qitb_krath_return_z";
    private static final String KEY_RETURN_DIM = "qitb_krath_return_dim";
    private static final String KEY_BEDROCK_SET = "qitb_krath_bedrock_set";
    private static final String KEY_BEDROCK_X = "qitb_krath_bedrock_x";
    private static final String KEY_BEDROCK_Y = "qitb_krath_bedrock_y";
    private static final String KEY_BEDROCK_Z = "qitb_krath_bedrock_z";
    private static final String KEY_HOLE_SET = "qitb_krath_hole_set";
    private static final String KEY_HOLE_MOUTH_X = "qitb_krath_hole_mouth_x";
    private static final String KEY_HOLE_MOUTH_Y = "qitb_krath_hole_mouth_y";
    private static final String KEY_HOLE_MOUTH_Z = "qitb_krath_hole_mouth_z";

    private record Hole(BlockPos top, BlockPos mouth) {}

    public RiftideKeyItem() {
        super(new Item.Properties()
                .stacksTo(1)
                .rarity(Rarity.RARE)
                .fireResistant());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (player == null || !level.getBlockState(pos).is(Blocks.BEDROCK)) {
            return InteractionResult.PASS;
        }

        boolean inKrath = level.dimension().equals(KRATH);
        if (inKrath) {
            if (pos.getY() < CEILING_BEDROCK_MIN_Y) {
                return InteractionResult.PASS;
            }
        } else if (!level.getBiome(pos).is(DESOLATE_RIFTS)) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResult.PASS;
        }
        if (sp.getCooldowns().isOnCooldown(this)) {
            return InteractionResult.FAIL;
        }

        boolean success = inKrath ? returnToDesolateRifts(sp) : enterKrath(sp, pos);
        return success ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    private boolean enterKrath(ServerPlayer sp, BlockPos clickedBedrock) {
        ServerLevel originLevel = sp.serverLevel();
        ServerLevel krathLevel = sp.server.getLevel(KRATH);
        if (krathLevel == null) {
            sp.displayClientMessage(
                    Component.translatable("message.qitbcommand.riftide_key.no_dimension"), true);
            return false;
        }

        int centerX = Mth.floor(sp.getX());
        int centerZ = Mth.floor(sp.getZ());
        BlockPos entry = findOpenWaterEntry(krathLevel, centerX, centerZ);
        Hole hole = carveReturnHole(krathLevel, entry.getX(), entry.getZ());

        CompoundTag data = sp.getPersistentData();
        data.putBoolean(KEY_RETURN_SET, true);
        data.putDouble(KEY_RETURN_X, sp.getX());
        data.putDouble(KEY_RETURN_Y, sp.getY());
        data.putDouble(KEY_RETURN_Z, sp.getZ());
        data.putString(KEY_RETURN_DIM, originLevel.dimension().location().toString());
        data.putBoolean(KEY_BEDROCK_SET, true);
        data.putInt(KEY_BEDROCK_X, clickedBedrock.getX());
        data.putInt(KEY_BEDROCK_Y, clickedBedrock.getY());
        data.putInt(KEY_BEDROCK_Z, clickedBedrock.getZ());
        data.putBoolean(KEY_HOLE_SET, true);
        data.putInt(KEY_HOLE_MOUTH_X, hole.mouth().getX());
        data.putInt(KEY_HOLE_MOUTH_Y, hole.mouth().getY());
        data.putInt(KEY_HOLE_MOUTH_Z, hole.mouth().getZ());

        double tx = entry.getX() + 0.5D;
        double ty = entry.getY();
        double tz = entry.getZ() + 0.5D;

        originLevel.playSound(null, sp.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS, 0.8F, 1.1F);
        originLevel.sendParticles(ParticleTypes.PORTAL,
                sp.getX(), sp.getY() + 1.0D, sp.getZ(), 24, 0.35D, 0.6D, 0.35D, 0.12D);

        sp.teleportTo(krathLevel, tx, ty, tz, sp.getYRot(), sp.getXRot());
        sp.setDeltaMovement(0.0D, 0.0D, 0.0D);
        sp.resetFallDistance();
        sp.setAirSupply(sp.getMaxAirSupply());
        sp.getCooldowns().addCooldown(this, USE_COOLDOWN_TICKS);

        krathLevel.playSound(null, entry, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE,
                SoundSource.PLAYERS, 0.85F, 0.95F);
        krathLevel.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP,
                tx, ty + 0.5D, tz, 24, 0.4D, 0.8D, 0.4D, 0.05D);
        sendHoleParticles(krathLevel, hole.mouth());
        awardNostalgicDepths(sp);
        sp.displayClientMessage(
                Component.translatable("message.qitbcommand.riftide_key.entered"), true);
        return true;
    }

    private boolean returnToDesolateRifts(ServerPlayer sp) {
        CompoundTag data = sp.getPersistentData();
        ResourceKey<Level> destinationKey = Level.OVERWORLD;
        ResourceLocation storedDim = ResourceLocation.tryParse(data.getString(KEY_RETURN_DIM));
        if (storedDim != null) {
            ResourceKey<Level> parsed = ResourceKey.create(Registries.DIMENSION, storedDim);
            if (!parsed.equals(KRATH)) {
                destinationKey = parsed;
            }
        }
        ServerLevel origin = sp.server.getLevel(destinationKey);
        if (origin == null) {
            origin = sp.server.overworld();
        }

        double rx;
        double ry;
        double rz;
        if (data.getBoolean(KEY_RETURN_SET)) {
            rx = data.getDouble(KEY_RETURN_X);
            ry = data.getDouble(KEY_RETURN_Y);
            rz = data.getDouble(KEY_RETURN_Z);
        } else {
            BlockPos spawn = origin.getSharedSpawnPos();
            rx = spawn.getX() + 0.5D;
            ry = spawn.getY() + 1.0D;
            rz = spawn.getZ() + 0.5D;
        }

        BlockPos.MutableBlockPos candidate = new BlockPos.MutableBlockPos(
                Mth.floor(rx), Mth.floor(ry), Mth.floor(rz));
        if (data.getBoolean(KEY_BEDROCK_SET) && !origin.getBiome(candidate).is(DESOLATE_RIFTS)) {
            BlockPos bedrockStand = new BlockPos(
                    data.getInt(KEY_BEDROCK_X),
                    data.getInt(KEY_BEDROCK_Y) + 1,
                    data.getInt(KEY_BEDROCK_Z));
            if (origin.getBiome(bedrockStand).is(DESOLATE_RIFTS)) {
                candidate.set(bedrockStand);
            }
        }
        BlockPos safe = findSafeStandingPos(origin, candidate);

        double tx = safe.getX() + 0.5D;
        double ty = safe.getY();
        double tz = safe.getZ() + 0.5D;

        ServerLevel krathLevel = sp.serverLevel();
        krathLevel.playSound(null, sp.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS, 0.8F, 1.2F);
        krathLevel.sendParticles(ParticleTypes.PORTAL,
                sp.getX(), sp.getY() + 1.0D, sp.getZ(), 24, 0.35D, 0.6D, 0.35D, 0.12D);

        sp.teleportTo(origin, tx, ty, tz, sp.getYRot(), sp.getXRot());
        sp.setDeltaMovement(0.0D, 0.0D, 0.0D);
        sp.resetFallDistance();
        sp.setAirSupply(sp.getMaxAirSupply());
        sp.getCooldowns().addCooldown(this, USE_COOLDOWN_TICKS);

        origin.sendParticles(ParticleTypes.WITCH,
                tx, ty + 0.5D, tz, 18, 0.3D, 0.5D, 0.3D, 0.02D);
        origin.playSound(null, safe, SoundEvents.CONDUIT_ACTIVATE,
                SoundSource.PLAYERS, 0.8F, 1.1F);
        sp.displayClientMessage(
                Component.translatable("message.qitbcommand.riftide_key.returned"), true);
        return true;
    }

    private static BlockPos findOpenWaterEntry(ServerLevel level, int centerX, int centerZ) {
        BlockPos.MutableBlockPos candidate = new BlockPos.MutableBlockPos();
        for (int radius = 0; radius <= ENTRY_SEARCH_RADIUS; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (radius > 0 && Math.abs(dx) != radius && Math.abs(dz) != radius) {
                        continue;
                    }
                    int x = centerX + dx;
                    int z = centerZ + dz;
                    for (int y = MAX_ENTRY_Y; y >= MIN_ENTRY_Y; y--) {
                        candidate.set(x, y, z);
                        if (isWaterColumn(level, candidate)) {
                            return candidate.immutable();
                        }
                    }
                }
            }
        }

        // Extremely unlikely safety fallback if generation leaves the whole search area solid.
        BlockPos fallback = new BlockPos(centerX, 222, centerZ);
        for (int dy = 0; dy < 4; dy++) {
            BlockPos pos = fallback.above(dy);
            if (!level.getBlockState(pos).is(Blocks.WATER)) {
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), 3);
            }
        }
        return fallback;
    }

    private static boolean isWaterColumn(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.WATER)
                && level.getBlockState(pos.above()).is(Blocks.WATER)
                && level.getBlockState(pos.above(2)).is(Blocks.WATER);
    }

    private static Hole carveReturnHole(ServerLevel level, int x, int z) {
        int topY = level.getMaxBuildHeight() - 1;
        int y = topY - 1;
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        while (y > HOLE_CARVE_MIN_Y) {
            probe.set(x, y, z);
            if (!level.getBlockState(probe).isSolid()) {
                break;
            }
            y--;
        }

        int mouthY = Math.max(HOLE_CARVE_MIN_Y, y);
        int carveBottom = Math.max(HOLE_CARVE_MIN_Y, mouthY - 1);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int carveY = topY - 1; carveY >= carveBottom; carveY--) {
            pos.set(x, carveY, z);
            BlockState state = level.getBlockState(pos);
            if (!state.is(Blocks.WATER)) {
                level.setBlock(pos, Blocks.WATER.defaultBlockState(), 3);
            }
        }

        BlockPos topPos = new BlockPos(x, topY, z);
        if (!level.getBlockState(topPos).is(Blocks.BEDROCK)) {
            level.setBlock(topPos, Blocks.BEDROCK.defaultBlockState(), 3);
        }
        return new Hole(topPos, new BlockPos(x, mouthY, z));
    }

    private static BlockPos findSafeStandingPos(ServerLevel level, BlockPos.MutableBlockPos candidate) {
        if (hasStandingSpace(level, candidate)) {
            return candidate.immutable();
        }
        for (int dy = 1; dy <= 16; dy++) {
            BlockPos pos = candidate.above(dy);
            if (hasStandingSpace(level, pos)) {
                return pos;
            }
        }
        for (int radius = 1; radius <= 4; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) != radius && Math.abs(dz) != radius) {
                        continue;
                    }
                    BlockPos base = candidate.offset(dx, 0, dz);
                    for (int dy = 0; dy <= 4; dy++) {
                        BlockPos pos = base.above(dy);
                        if (hasStandingSpace(level, pos)) {
                            return pos;
                        }
                    }
                }
            }
        }
        return candidate.immutable();
    }

    private static boolean hasStandingSpace(ServerLevel level, BlockPos pos) {
        BlockState feet = level.getBlockState(pos);
        BlockState head = level.getBlockState(pos.above());
        return feet.getCollisionShape(level, pos).isEmpty()
                && head.getCollisionShape(level, pos.above()).isEmpty()
                && !feet.getFluidState().is(FluidTags.LAVA)
                && !head.getFluidState().is(FluidTags.LAVA);
    }

    private static void awardNostalgicDepths(ServerPlayer sp) {
        ResourceLocation advId = ResourceLocation.fromNamespaceAndPath(
                QitBCommandMod.MODID, "nostalgic_depths");
        var advancement = sp.server.getAdvancements().get(advId);
        if (advancement == null) {
            return;
        }
        var progress = sp.getAdvancements().getOrStartProgress(advancement);
        if (!progress.isDone()) {
            for (String criterion : progress.getRemainingCriteria()) {
                sp.getAdvancements().award(advancement, criterion);
            }
        }
    }

    private static void sendHoleParticles(ServerLevel level, BlockPos mouth) {
        int topY = level.getMaxBuildHeight() - 2;
        int mouthY = mouth.getY();
        double cx = mouth.getX() + 0.5D;
        double cz = mouth.getZ() + 0.5D;
        double rangeSq = HOLE_PARTICLE_RANGE * HOLE_PARTICLE_RANGE;
        double referenceY = mouthY + 1.0D;
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(cx, referenceY, cz) > rangeSq) {
                continue;
            }
            // Purple obsidian-tear drip particles: fullbright markers that place no light in the world.
            level.sendParticles(viewer, ParticleTypes.DRIPPING_OBSIDIAN_TEAR, true,
                    cx, mouthY - 0.1D, cz, 2, 0.05D, 0.05D, 0.05D, 0.0D);
            level.sendParticles(viewer, ParticleTypes.FALLING_OBSIDIAN_TEAR, true,
                    cx, mouthY - 0.5D, cz, 2, 0.08D, 0.50D, 0.08D, 0.0D);
            // Sparse motes along the narrow shaft so it can be found while swimming up.
            int span = topY - mouthY;
            if (span > 0) {
                for (int i = 0; i < 2; i++) {
                    double y = mouthY + 1.0D + level.random.nextDouble() * span;
                    level.sendParticles(viewer, ParticleTypes.DRIPPING_OBSIDIAN_TEAR, true,
                            cx, y, cz, 1, 0.02D, 0.03D, 0.02D, 0.0D);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) {
            return;
        }
        ServerLevel level = sp.serverLevel();
        if (!level.dimension().equals(KRATH)) {
            return;
        }
        CompoundTag data = sp.getPersistentData();
        if (!data.getBoolean(KEY_HOLE_SET) || (level.getGameTime() & 3L) != 0L) {
            return;
        }
        BlockPos mouth = new BlockPos(
                data.getInt(KEY_HOLE_MOUTH_X),
                data.getInt(KEY_HOLE_MOUTH_Y),
                data.getInt(KEY_HOLE_MOUTH_Z));
        if (sp.blockPosition().distSqr(mouth) > HOLE_PARTICLE_RANGE * HOLE_PARTICLE_RANGE) {
            return;
        }
        sendHoleParticles(level, mouth);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.qitbcommand.riftide_key.entry")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.qitbcommand.riftide_key.return")
                .withStyle(ChatFormatting.DARK_PURPLE));
    }
}
