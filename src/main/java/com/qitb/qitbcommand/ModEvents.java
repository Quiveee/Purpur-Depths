package com.qitb.qitbcommand;

import com.qitb.qitbcommand.network.KrathFogPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Iterator;

public class ModEvents {
    private static int tickCounter = 0;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        tickCounter++;
        boolean doBuffCheck = (tickCounter % 100 == 0);
        boolean doBarRefresh = (tickCounter % 10 == 0);

        ServerLevel overworld = event.getServer().overworld();
        EmpireSavedData data = EmpireSavedData.get(overworld);

        // Animate descending supply pods
        Iterator<EmpireSavedData.PendingDrop> it = data.getPendingDrops().iterator();
        while (it.hasNext()) {
            EmpireSavedData.PendingDrop drop = it.next();
            drop.ticksLeft--;
            double curY = drop.landPos.getY() + drop.ticksLeft * 0.75;
            overworld.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    drop.landPos.getX() + 0.5, curY, drop.landPos.getZ() + 0.5, 4, 0.25, 0.2, 0.25, 0.02);
            overworld.sendParticles(ParticleTypes.FLAME,
                    drop.landPos.getX() + 0.5, curY - 0.5, drop.landPos.getZ() + 0.5, 2, 0.15, 0.1, 0.15, 0.01);
            if (drop.ticksLeft <= 0) {
                CommandLogic.landSupplyPod(overworld, drop);
                it.remove();
                data.setDirty();
            }
        }

        for (ServerPlayer sp : event.getServer().getPlayerList().getPlayers()) {
            EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());

            if (pd.dropCooldownTicks > 0) pd.dropCooldownTicks--;
            if (pd.warpCooldownTicks > 0) pd.warpCooldownTicks--;
            if (pd.rationCooldownTicks > 0) pd.rationCooldownTicks--;
            if (pd.rerollCooldownTicks > 0) pd.rerollCooldownTicks--;
            if (pd.contractCooldownTicks > 0) pd.contractCooldownTicks--;

            boolean moved = false;
            if (pd.contractType == 2 && sp.getY() >= pd.contractGoal) {
                CommandLogic.completeContract(sp, data, pd);
            } else if (pd.contractType == 3 && sp.getY() <= pd.contractGoal) {
                CommandLogic.completeContract(sp, data, pd);
            } else if (!Double.isNaN(pd.lastX)) {
                double dx = sp.getX() - pd.lastX;
                double dz = sp.getZ() - pd.lastZ;
                if (dx != 0.0 || dz != 0.0) {
                    moved = true;
                }
                double d = Math.hypot(dx, dz);
                if (d > 0.01 && d < 25.0) {
                    pd.walkAccum += d;
                    if (pd.walkAccum >= 1.0) {
                        int gained = (int) pd.walkAccum;
                        pd.walkAccum -= gained;
                        pd.totalMeters += gained;
                        if (pd.contractType == 4) {
                            pd.contractProgress = Math.min(pd.contractGoal, pd.contractProgress + gained);
                            if (pd.contractProgress >= pd.contractGoal) {
                                CommandLogic.completeContract(sp, data, pd);
                            }
                        }
                    }
                }
            }
            pd.lastX = sp.getX();
            pd.lastZ = sp.getZ();

            if (doBarRefresh && pd.contractType != 0) {
                BossBarManager.update(sp, pd);
            }

            if (doBarRefresh) {
                boolean nearAltar = false;
                for (RiftAltarBlock.AltarKey altarKey : RiftAltarBlock.getActiveAltars()) {
                    if (altarKey.dimension().equals(sp.serverLevel().dimension())) {
                        BlockPos altarPos = BlockPos.of(altarKey.posLong());
                        if (sp.blockPosition().distSqr(altarPos) <= 26.0 * 26.0) {
                            nearAltar = true;
                            BossBarManager.updateAltar(sp, "Rift Altar Awakening — 100%", BossEvent.BossBarColor.PURPLE, 1.0f);
                            break;
                        }
                    }
                }
                if (!nearAltar) {
                    BossBarManager.removeAltar(sp);
                }

                ResourceKey<Biome> desolateRiftsKey = ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "desolate_rifts"));
                var biome = sp.serverLevel().getBiome(sp.blockPosition());
                if (moved && biome.is(desolateRiftsKey)) {
                    ResourceLocation advId = ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "enter_desolate_rifts");
                    var advancement = sp.server.getAdvancements().get(advId);
                    if (advancement != null) {
                        var progress = sp.getAdvancements().getOrStartProgress(advancement);
                        if (!progress.isDone()) {
                            for (String criterion : progress.getRemainingCriteria()) {
                                sp.getAdvancements().award(advancement, criterion);
                            }
                        }
                    }
                }
            }

            
            if (doBarRefresh && sp.isInWater()) {
                if (sp.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.BRASS_DIVING_HELMET.get())) {
                    sp.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 80, 0, true, false));
                }
                if (sp.getItemBySlot(EquipmentSlot.FEET).is(ModItems.ABYSSAL_FLIPPERS.get())) {
                    sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 0, true, false));
                }
            }

            if (doBuffCheck && !pd.cities.isEmpty()) {
                BlockPos pPos = sp.blockPosition();
                for (EmpireSavedData.CityEntry ce : pd.cities) {
                    if (ce.pos.closerThan(pPos, 64.0)) {
                        sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 160, 0, true, false));
                        sp.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 160, 0, true, false));
                        if (ce.capital) {
                            sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 0, true, false));
                        }
                        break;
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Monster m)) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer sp)) return;
        if (m instanceof Drowned && sp.getRandom().nextFloat() < 0.12f) {
            ServerLevel level = sp.serverLevel();
            double x = m.getX();
            double y = m.getY();
            double z = m.getZ();
            sp.server.execute(() -> {
                ItemEntity drop = new ItemEntity(level, x, y, z, new ItemStack(ModItems.DRIFT_BOTTLE.get()));
                drop.setDefaultPickUpDelay();
                level.addFreshEntity(drop);
            });
        }

        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        pd.totalKills++;

        boolean isApex = (m instanceof Creeper || m instanceof EnderMan || m instanceof Blaze || m instanceof WitherSkeleton);
        if (pd.contractType == 1 || (pd.contractType == 8 && isApex)) {
            pd.contractProgress++;
            data.setDirty();
            BossBarManager.update(sp, pd);
            sp.level().playSound(null, sp.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.25f, 1.6f);
            sp.displayClientMessage(Component.literal("§6[Contract] §f" + CommandLogic.contractTitle(pd.contractType)
                    + ": §e" + pd.contractProgress + "/" + pd.contractGoal), true);
            if (pd.contractProgress >= pd.contractGoal) {
                CommandLogic.completeContract(sp, data, pd);
            }
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer sp)) return;
        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());

        boolean isOre = event.getState().is(Tags.Blocks.ORES);
        if (isOre) pd.totalOresMined++;

        if ((pd.contractType == 5 && isOre) || (pd.contractType == 7 && event.getState().is(BlockTags.LOGS))) {
            pd.contractProgress++;
            data.setDirty();
            BossBarManager.update(sp, pd);
            sp.level().playSound(null, sp.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.25f, 1.6f);
            sp.displayClientMessage(Component.literal("§6[Contract] §f" + CommandLogic.contractTitle(pd.contractType)
                    + ": §e" + pd.contractProgress + "/" + pd.contractGoal), true);
            if (pd.contractProgress >= pd.contractGoal) {
                CommandLogic.completeContract(sp, data, pd);
            }
        }
    }

    @SubscribeEvent
    public static void onItemSmelted(PlayerEvent.ItemSmeltedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
        EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
        if (pd.contractType == 6) {
            pd.contractProgress += Math.max(1, event.getSmelting().getCount());
            data.setDirty();
            BossBarManager.update(sp, pd);
            sp.level().playSound(null, sp.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.25f, 1.6f);
            sp.displayClientMessage(Component.literal("§6[Contract] §f" + CommandLogic.contractTitle(pd.contractType)
                    + ": §e" + pd.contractProgress + "/" + pd.contractGoal), true);
            if (pd.contractProgress >= pd.contractGoal) {
                CommandLogic.completeContract(sp, data, pd);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(
                    sp, new KrathFogPayload(ModAdminCommands.isKrathFogEnabled()));
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            BossBarManager.remove(sp);
        }
    }
}
