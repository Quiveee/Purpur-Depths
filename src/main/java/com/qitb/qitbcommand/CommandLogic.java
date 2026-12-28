package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.SyncCommandPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Random;

public class CommandLogic {
    private static final int DROP_COOLDOWN = 12000;   // 10m
    private static final int WARP_COOLDOWN = 6000;    // 5m
    private static final int RATION_COOLDOWN = 6000;  // 5m
    private static final int REROLL_COOLDOWN = 1200;  // 60s
    private static final int CANCEL_COOLDOWN = 3600;  // 3m
    public static final int MAX_CITIES = 5;
    private static final Random RNG = new Random();

    public static String rankName(int contractsDone) {
        if (contractsDone >= 15) return "Grand Architect";
        if (contractsDone >= 9) return "Oceanic Sovereign";
        if (contractsDone >= 4) return "Continental Industrialist";
        return "Outpost Pioneer";
    }

    public static String tierName(int tier) {
        return switch (tier) {
            case 2 -> "ELITE";
            case 1 -> "HAZARD";
            default -> "STD";
        };
    }

    public static String contractTitle(int type) {
        return switch (type) {
            case 1 -> "Hostile Sweep";
            case 2 -> "Sky Survey";
            case 3 -> "Deep Core";
            case 4 -> "Continental March";
            case 5 -> "Ore Extraction";
            case 6 -> "Ironworks Forge";
            case 7 -> "Timber Harvest";
            case 8 -> "Apex Bounty";
            default -> "None";
        };
    }

    public static void sendSync(ServerPlayer sp, boolean openScreen) {
        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        SyncCommandPayload payload = new SyncCommandPayload(
                openScreen,
                pd.kitClaimed,
                pd.contractsDone,
                pd.dropsCalled,
                pd.dropCooldownTicks / 20,
                pd.warpCooldownTicks / 20,
                pd.rationCooldownTicks / 20,
                pd.rerollCooldownTicks / 20,
                pd.contractType,
                pd.contractTier,
                pd.contractProgress,
                pd.contractGoal,
                pd.totalOresMined,
                pd.totalKills,
                pd.totalMeters,
                rankName(pd.contractsDone),
                contractTitle(pd.contractType),
                SyncCommandPayload.fromEntries(pd.cities)
        );
        PacketDistributor.sendToPlayer(sp, payload);
    }

    public static void handleAction(ServerPlayer sp, int action, int index, String text) {
        switch (action) {
            case 0 -> claimKit(sp);
            case 1 -> callSupplyDrop(sp);
            case 2 -> foundCity(sp);
            case 3 -> startContract(sp, false);
            case 4 -> cancelContract(sp);
            case 5 -> {} // live refresh
            case 6 -> startContract(sp, true); // reroll
            case 7 -> claimRationPack(sp);
            case 8 -> teleportToCity(sp, index);
            case 9 -> setCapital(sp, index);
            case 10 -> renameCity(sp, index, text);
            case 11 -> dismantleCity(sp, index);
            case 12 -> toggleBorders(sp);
            default -> {}
        }
        sendSync(sp, false);
    }

    public static void claimKit(ServerPlayer sp) {
        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        if (pd.kitClaimed) {
            sp.sendSystemMessage(Component.literal("[QitB] Surveyor Kit already claimed.").withStyle(ChatFormatting.RED));
            return;
        }
        pd.kitClaimed = true;
        data.setDirty();
        give(sp, new ItemStack(Items.COMPASS));
        give(sp, new ItemStack(Items.SPYGLASS));
        give(sp, new ItemStack(Items.MAP, 2));
        give(sp, new ItemStack(Items.BREAD, 12));
        give(sp, new ItemStack(Items.TORCH, 24));
        give(sp, new ItemStack(Items.OAK_BOAT));
        give(sp, new ItemStack(ModItems.SUPPLY_FLARE_GUN.get()));
        give(sp, new ItemStack(ModItems.SURVEY_SEXTANT.get()));
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.2f);
        sp.sendSystemMessage(Component.literal("[QitB] Surveyor Kit, Flare Gun & Sextant issued!").withStyle(ChatFormatting.GREEN));
    }

    public static void claimRationPack(ServerPlayer sp) {
        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        if (pd.rationCooldownTicks > 0) {
            sp.sendSystemMessage(Component.literal("[QitB] Field rations recharging (" + (pd.rationCooldownTicks / 20) + "s).").withStyle(ChatFormatting.RED));
            return;
        }
        pd.rationCooldownTicks = RATION_COOLDOWN;
        data.setDirty();
        give(sp, new ItemStack(Items.COOKED_BEEF, 8));
        give(sp, new ItemStack(Items.TORCH, 16));
        give(sp, new ItemStack(Items.COAL, 12));
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.9f, 1.0f);
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.9f, 1.1f);
        sp.sendSystemMessage(Component.literal("[QitB Logistics] Emergency Field Ration Pack delivered.").withStyle(ChatFormatting.GREEN));
    }

    public static void callSupplyDrop(ServerPlayer sp) {
        ServerLevel level = sp.serverLevel();
        EmpireSavedData data = EmpireSavedData.get(level);
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        if (pd.dropCooldownTicks > 0) {
            sp.sendSystemMessage(Component.literal("[QitB] Supply plane refueling (" + (pd.dropCooldownTicks / 20) + "s left).").withStyle(ChatFormatting.RED));
            return;
        }
        pd.dropCooldownTicks = DROP_COOLDOWN;
        pd.dropsCalled++;

        int dx = sp.blockPosition().getX() + 10;
        int dz = sp.blockPosition().getZ() + 10;
        int dy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, dx, dz);
        BlockPos landPos = new BlockPos(dx, dy, dz);

        int roll = RNG.nextInt(10);
        int tier = (roll == 9) ? 2 : (roll >= 6 ? 1 : 0);

        data.getPendingDrops().add(new EmpireSavedData.PendingDrop(sp.getUUID(), landPos, 60, tier));
        data.setDirty();

        level.playSound(null, sp.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.2f, 0.7f);
        level.sendParticles(ParticleTypes.FLAME, sp.getX(), sp.getY() + 1.5, sp.getZ(), 20, 0.3, 0.4, 0.3, 0.08);
        String tierLabel = tier == 2 ? "RARE SOVEREIGN CACHE" : (tier == 1 ? "Expedition Crate" : "Industrial Crate");
        sp.sendSystemMessage(Component.literal("[QitB Sky Drop] Incoming " + tierLabel + " — impact at " + dx + ", " + dy + ", " + dz + " in 3s!").withStyle(ChatFormatting.GOLD));
    }

    private static boolean isSafeLanding(ServerLevel level, BlockPos padPos, BlockPos chestPos) {
        if (!level.getBlockState(padPos).isSolid()) return false;
        if (level.getBlockState(chestPos).isSolid()) return false;
        if (level.getBlockState(chestPos.above()).isSolid()) return false;
        for (BlockPos pos : BlockPos.betweenClosed(chestPos.offset(-1, 0, -1), chestPos.offset(1, 0, 1))) {
            if (level.getBlockState(pos).isSolid()) return false;
        }
        return true;
    }

    private static BlockPos findSafeLanding(ServerLevel level, BlockPos desired) {
        for (int radius = 0; radius <= 16; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = desired.getX() + dx;
                    int z = desired.getZ() + dz;
                    int floorY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    BlockPos padPos = new BlockPos(x, floorY, z);
                    BlockPos chestPos = padPos.above();
                    if (isSafeLanding(level, padPos, chestPos)) return padPos;
                }
            }
        }
        return null;
    }

    public static void landSupplyPod(ServerLevel level, EmpireSavedData.PendingDrop drop) {
        BlockPos padPos = findSafeLanding(level, drop.landPos);
        if (padPos == null) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(drop.owner);
            if (owner != null) {
                owner.sendSystemMessage(Component.literal("[QitB Sky Drop] Unsafe landing detected; the supply pod was recalled.")
                        .withStyle(ChatFormatting.RED));
            }
            return;
        }
        BlockPos chestPos = padPos.above();
        level.setBlockAndUpdate(padPos, Blocks.ORANGE_CONCRETE.defaultBlockState());
        level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            if (drop.tier == 0) {
                chest.setItem(0, new ItemStack(Items.IRON_INGOT, 20));
                chest.setItem(1, new ItemStack(Items.COPPER_INGOT, 28));
                chest.setItem(2, new ItemStack(Items.COAL, 32));
                chest.setItem(3, new ItemStack(Items.REDSTONE, 20));
                chest.setItem(4, new ItemStack(Items.GUNPOWDER, 12));
            } else if (drop.tier == 1) {
                chest.setItem(0, new ItemStack(Items.COOKED_BEEF, 16));
                chest.setItem(1, new ItemStack(Items.TORCH, 48));
                chest.setItem(2, new ItemStack(Items.EMERALD, 12));
                chest.setItem(3, new ItemStack(Items.ENDER_PEARL, 6));
                chest.setItem(4, new ItemStack(Items.GOLDEN_APPLE, 2));
                chest.setItem(5, new ItemStack(Items.LEATHER, 12));
            } else {
                chest.setItem(0, new ItemStack(Items.IRON_BLOCK, 4));
                chest.setItem(1, new ItemStack(Items.GOLD_BLOCK, 3));
                chest.setItem(2, new ItemStack(Items.DIAMOND, 8));
                chest.setItem(3, new ItemStack(Items.NETHERITE_SCRAP, 2));
                chest.setItem(4, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
                chest.setItem(5, new ItemStack(Items.EXPERIENCE_BOTTLE, 32));
            }
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.5, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.5, 24, 0.8, 0.5, 0.8, 0.03);
        level.playSound(null, chestPos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.0f, 0.9f);
    }

    public static void foundCity(ServerPlayer sp) {
        ServerLevel level = sp.serverLevel();
        EmpireSavedData data = EmpireSavedData.get(level);
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        if (pd.cities.size() >= MAX_CITIES) {
            sp.sendSystemMessage(Component.literal("[QitB] Maximum of 5 City Charters reached.").withStyle(ChatFormatting.RED));
            return;
        }
        BlockPos here = sp.blockPosition();
        for (EmpireSavedData.CityEntry existing : pd.cities) {
            if (existing.pos.closerThan(here, 150.0)) {
                sp.sendSystemMessage(Component.literal("[QitB] Too close to " + existing.name + " (need 150+ blocks).").withStyle(ChatFormatting.RED));
                return;
            }
        }
        boolean makeCapital = pd.cities.isEmpty();
        String name = makeCapital ? "Capital Charter" : ("Charter #" + (pd.cities.size() + 1));
        pd.cities.add(new EmpireSavedData.CityEntry(here, name, makeCapital));
        data.setDirty();
        level.setBlockAndUpdate(here.below(), Blocks.POLISHED_ANDESITE.defaultBlockState());
        level.setBlockAndUpdate(here, ModBlocks.CITY_FLAG.get().defaultBlockState());
        level.sendParticles(ParticleTypes.FIREWORK, here.getX() + 0.5, here.getY() + 1.5, here.getZ() + 0.5, 30, 0.6, 0.6, 0.6, 0.12);
        level.playSound(null, here, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.0f, 1.0f);
        level.playSound(null, here, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 0.7f, 1.1f);
        sp.sendSystemMessage(Component.literal("[QitB Charter] Founded " + name + " (" + pd.cities.size() + "/5)!").withStyle(ChatFormatting.GOLD));
    }

    public static void setCapital(ServerPlayer sp, int index) {
        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        if (index < 0 || index >= pd.cities.size()) return;
        for (int i = 0; i < pd.cities.size(); i++) {
            pd.cities.get(i).capital = (i == index);
        }
        data.setDirty();
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.85f, 1.1f);
        sp.sendSystemMessage(Component.literal("[QitB] " + pd.cities.get(index).name + " is now your Capital (+Regen I aura)!").withStyle(ChatFormatting.GOLD));
    }

    public static void renameCity(ServerPlayer sp, int index, String newName) {
        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        if (index < 0 || index >= pd.cities.size()) return;
        String clean = newName == null ? "" : newName.trim();
        if (clean.isEmpty()) return;
        if (clean.length() > 22) clean = clean.substring(0, 22);
        pd.cities.get(index).name = clean;
        data.setDirty();
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.7f, 1.5f);
        sp.sendSystemMessage(Component.literal("[QitB] City renamed to: " + clean).withStyle(ChatFormatting.AQUA));
    }

    public static void teleportToCity(ServerPlayer sp, int index) {
        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        if (index < 0 || index >= pd.cities.size()) return;
        if (pd.warpCooldownTicks > 0) {
            sp.sendSystemMessage(Component.literal("[QitB Relay] Recharging (" + (pd.warpCooldownTicks / 20) + "s left).").withStyle(ChatFormatting.RED));
            return;
        }
        EmpireSavedData.CityEntry target = pd.cities.get(index);
        pd.warpCooldownTicks = WARP_COOLDOWN;
        data.setDirty();
        ServerLevel overworld = sp.getServer().overworld();
        sp.teleportTo(overworld, target.pos.getX() + 0.5, target.pos.getY() + 0.2, target.pos.getZ() + 0.5, sp.getYRot(), sp.getXRot());
        overworld.playSound(null, target.pos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0f, 1.0f);
        sp.sendSystemMessage(Component.literal("[QitB Relay] Arrived at " + target.name + "!").withStyle(ChatFormatting.AQUA));
    }

    public static void teleportToCapital(ServerPlayer sp) {
        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        for (int i = 0; i < pd.cities.size(); i++) {
            if (pd.cities.get(i).capital) {
                teleportToCity(sp, i);
                return;
            }
        }
        sp.sendSystemMessage(Component.literal("[QitB] Found a city charter first to use the Recall Beacon.").withStyle(ChatFormatting.RED));
    }

    public static void pingSextant(ServerPlayer sp) {
        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        int distOrigin = (int) Math.hypot(sp.getX(), sp.getZ());
        String msg = "§6Y=" + (int) sp.getY() + " §f| §bOrigin: " + distOrigin + "m";
        if (!pd.cities.isEmpty()) {
            EmpireSavedData.CityEntry nearest = pd.cities.get(0);
            double best = nearest.pos.distSqr(sp.blockPosition());
            for (EmpireSavedData.CityEntry ce : pd.cities) {
                double d = ce.pos.distSqr(sp.blockPosition());
                if (d < best) {
                    best = d;
                    nearest = ce;
                }
            }
            msg += " §f| §a" + nearest.name + ": " + (int) Math.sqrt(best) + "m";
        }
        sp.displayClientMessage(Component.literal(msg), true);
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.7f, 1.4f);
    }

    public static void startContract(ServerPlayer sp, boolean isReroll) {
        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        if (!isReroll && pd.contractType != 0) {
            sp.sendSystemMessage(Component.literal("[QitB] Finish or cancel your current contract first.").withStyle(ChatFormatting.RED));
            return;
        }
        if (!isReroll && pd.contractCooldownTicks > 0) {
            sp.sendSystemMessage(Component.literal("[QitB] New contract available in " + (pd.contractCooldownTicks / 20) + "s (after cancelling).").withStyle(ChatFormatting.RED));
            return;
        }
        if (isReroll && pd.contractType == 0) {
            sp.sendSystemMessage(Component.literal("[QitB] Start a contract first before rerolling.").withStyle(ChatFormatting.RED));
            return;
        }
        if (isReroll && pd.rerollCooldownTicks > 0) {
            sp.sendSystemMessage(Component.literal("[QitB] Reroll ready in " + (pd.rerollCooldownTicks / 20) + "s.").withStyle(ChatFormatting.RED));
            return;
        }
        int oldType = pd.contractType;
        if (isReroll) pd.rerollCooldownTicks = REROLL_COOLDOWN;

        int type = 1 + RNG.nextInt(8);
        if (isReroll && type == oldType) {
            type = (type % 8) + 1; // Guarantee a different contract
        }
        int tierRoll = RNG.nextInt(10);
        int tier = (tierRoll >= 8) ? 2 : (tierRoll >= 4 ? 1 : 0);

        pd.contractType = type;
        pd.contractTier = tier;
        pd.contractProgress = 0;
        pd.walkAccum = 0.0;
        pd.contractGoal = switch (type) {
            case 1 -> tier == 2 ? 40 : (tier == 1 ? 30 : 20);
            case 2 -> tier == 2 ? 280 : 240;
            case 3 -> tier == 2 ? -56 : -48;
            case 4 -> tier == 2 ? 2000 : (tier == 1 ? 1400 : 1000);
            case 5 -> tier == 2 ? 64 : (tier == 1 ? 48 : 32);
            case 6 -> tier == 2 ? 48 : (tier == 1 ? 32 : 24);
            case 7 -> tier == 2 ? 96 : (tier == 1 ? 64 : 48);
            case 8 -> tier == 2 ? 6 : (tier == 1 ? 4 : 3);
            default -> 1;
        };
        data.setDirty();
        BossBarManager.update(sp, pd);
        if (isReroll) {
            sp.level().playSound(null, sp.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.15f);
            sp.level().playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8f, 0.95f);
        } else {
            sp.level().playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.9f, 1.3f);
        }
        sp.sendSystemMessage(Component.literal("[" + tierName(tier) + " Contract] " + contractTitle(type) + " (" + pd.contractGoal + ")").withStyle(ChatFormatting.YELLOW));
    }

    public static void cancelContract(ServerPlayer sp) {
        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        if (pd.contractType == 0) return;
        pd.contractType = 0;
        pd.contractProgress = 0;
        pd.contractGoal = 0;
        pd.contractCooldownTicks = CANCEL_COOLDOWN;
        data.setDirty();
        BossBarManager.remove(sp);
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.8f, 0.6f);
        sp.sendSystemMessage(Component.literal("[QitB] Contract cancelled. Next contract available in 3 minutes.").withStyle(ChatFormatting.GRAY));
    }

    public static void completeContract(ServerPlayer sp, EmpireSavedData data, EmpireSavedData.PlayerData pd) {
        int tier = pd.contractTier;
        pd.contractType = 0;
        pd.contractProgress = 0;
        pd.contractGoal = 0;
        pd.contractsDone++;
        data.setDirty();
        BossBarManager.remove(sp);

        int iron = 20 + tier * 12;
        int em = 6 + tier * 4;
        int xp = 12 + tier * 8;
        give(sp, new ItemStack(Items.IRON_INGOT, iron));
        give(sp, new ItemStack(Items.EMERALD, em));
        give(sp, new ItemStack(Items.GOLDEN_APPLE, 1 + tier));
        give(sp, new ItemStack(Items.EXPERIENCE_BOTTLE, xp));
        if (tier == 2) {
            give(sp, new ItemStack(Items.DIAMOND, 2));
        }
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.1f);
        sp.sendSystemMessage(Component.literal("[" + tierName(tier) + " Complete!] " + iron + " Iron, " + em + " Emeralds, " + (1 + tier) + " G-Apples" + (tier == 2 ? " + 2 Diamonds!" : "")).withStyle(ChatFormatting.GREEN));

        if (pd.contractsDone == 4) {
            give(sp, new ItemStack(Items.DIAMOND, 4));
            sp.sendSystemMessage(Component.literal("[Rank Up!] Continental Industrialist (+4 Diamonds)").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        } else if (pd.contractsDone == 9) {
            give(sp, new ItemStack(Items.NETHERITE_INGOT, 1));
            sp.sendSystemMessage(Component.literal("[Rank Up!] Oceanic Sovereign (+1 Netherite Ingot)").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        } else if (pd.contractsDone == 15) {
            give(sp, new ItemStack(Items.BEACON, 1));
            give(sp, new ItemStack(Items.NETHERITE_INGOT, 2));
            sp.sendSystemMessage(Component.literal("[Rank Up!] GRAND ARCHITECT (+1 Beacon & 2 Netherite Ingots)").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
        sendSync(sp, false);
    }


    public static void dismantleCity(ServerPlayer sp, int index) {
        ServerLevel overworld = sp.getServer().overworld();
        EmpireSavedData data = EmpireSavedData.get(overworld);
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        if (index < 0 || index >= pd.cities.size()) return;
        EmpireSavedData.CityEntry removed = pd.cities.remove(index);
        if (overworld.isLoaded(removed.pos) && overworld.getBlockState(removed.pos).is(ModBlocks.CITY_FLAG.get())) {
            overworld.removeBlock(removed.pos, false);
        }
        if (removed.capital && !pd.cities.isEmpty()) {
            pd.cities.get(0).capital = true;
        }
        data.setDirty();
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.9f, 1.0f);
        sp.sendSystemMessage(Component.literal("[QitB Charter] Dismantled " + removed.name + ". Flag removed.").withStyle(ChatFormatting.RED));
    }

    public static void toggleBorders(ServerPlayer sp) {
        boolean visible = CityBorderRenderer.toggle(sp.getUUID());
        sp.sendSystemMessage(Component.literal("[QitB] City border walls: " + (visible ? "§aVISIBLE" : "§7HIDDEN")));
    }

    private static void give(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) {
            sp.drop(stack, false);
        }
    }
}
