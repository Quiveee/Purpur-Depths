package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BrineFlaskItem extends Item {
    public enum Variant {
        BASE,
        VISION,
        VIGOR,
        DEEP
    }

    private static final int USE_DURATION_TICKS = 24;
    private static final int DOLPHIN_GRACE_TICKS = 360;
    private static final int RESISTANCE_TICKS = 240;
    private static final int VISION_TICKS = 6000;
    private static final int VIGOR_TICKS = 1200;
    private static final int DEEP_BREATH_TICKS = 2400;
    private static final int DEEP_RESISTANCE_TICKS = 1200;
    private static final int COOLDOWN_TICKS = 100;
    private static final double KB_RESIST_BONUS = 0.35;
    private static final ResourceLocation KB_RESIST_ID =
            ResourceLocation.fromNamespaceAndPath(QitBCommandMod.MODID, "brine_flask_kb_resist");

    private final Variant variant;

    public BrineFlaskItem() {
        this(Variant.BASE);
    }

    public BrineFlaskItem(Variant variant) {
        super(new Item.Properties()
                .stacksTo(8)
                .rarity(variant == Variant.DEEP ? Rarity.RARE : Rarity.UNCOMMON));
        this.variant = variant;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_DURATION_TICKS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
        if (!level.isClientSide() && livingEntity instanceof ServerPlayer player) {
            float pitch = 1.15f;
            switch (variant) {
                case BASE -> {
                    player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, DOLPHIN_GRACE_TICKS, 0, true, true, true));
                    player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, RESISTANCE_TICKS, 0, true, true, true));

                    AttributeInstance kbAttr = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
                    if (kbAttr != null) {
                        kbAttr.removeModifier(KB_RESIST_ID);
                        kbAttr.addTransientModifier(new AttributeModifier(
                                KB_RESIST_ID,
                                KB_RESIST_BONUS,
                                AttributeModifier.Operation.ADD_VALUE
                        ));
                        MinecraftServer server = player.server;
                        BrineBuffManager.track(player.getUUID(), server.getTickCount() + DOLPHIN_GRACE_TICKS);
                    }
                    pitch = 1.15f;
                }
                case VISION -> {
                    player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, VISION_TICKS, 0, true, true, true));
                    pitch = 1.35f;
                }
                case VIGOR -> {
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, VIGOR_TICKS, 0, true, true, true));
                    player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, VIGOR_TICKS, 0, true, true, true));
                    pitch = 0.95f;
                }
                case DEEP -> {
                    player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, DEEP_BREATH_TICKS, 0, true, true, true));
                    player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, DEEP_RESISTANCE_TICKS, 0, true, true, true));
                    player.removeEffect(MobEffects.DARKNESS);
                    player.removeEffect(MobEffects.BLINDNESS);
                    player.setAirSupply(player.getMaxAirSupply());
                    if (level.dimension().equals(RiftMiasmaEvents.KRATH)) {
                        RiftMiasmaEvents.grantKrathFlaskImmunity(player);
                    } else {
                        RiftMiasmaEvents.grantFlaskImmunity(player);
                    }
                    pitch = 0.75f;
                }
            }

            level.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE,
                    SoundSource.PLAYERS,
                    0.75f,
                    pitch
            );

            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);

            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
                ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                if (stack.isEmpty()) {
                    return bottle;
                }
                if (!player.getInventory().add(bottle)) {
                    player.drop(bottle, false);
                }
            }
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        switch (variant) {
            case BASE -> {
                tooltip.add(Component.literal("Dolphin's Grace (0:18) • Resistance (0:12)")
                        .withStyle(ChatFormatting.AQUA));
                tooltip.add(Component.literal("Grants knockback resistance while active")
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
            case VISION -> tooltip.add(Component.literal("Night Vision (5:00)")
                    .withStyle(ChatFormatting.GOLD));
            case VIGOR -> tooltip.add(Component.literal("Speed (1:00) • Water Breathing (1:00)")
                    .withStyle(ChatFormatting.RED));
            case DEEP -> {
                tooltip.add(Component.literal("Water Breathing (2:00) • Resistance I (1:00)")
                        .withStyle(ChatFormatting.BLUE));
                tooltip.add(Component.literal("Cleanses Darkness and Blindness • Refills oxygen")
                        .withStyle(ChatFormatting.DARK_PURPLE));
                tooltip.add(Component.translatable("tooltip.qitbcommand.brine_flask_deep.miasma")
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
    }

    private static void removeModifier(Player player) {
        AttributeInstance kbAttr = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kbAttr != null) {
            kbAttr.removeModifier(KB_RESIST_ID);
        }
    }

    @EventBusSubscriber(modid = QitBCommandMod.MODID)
    public static final class BrineBuffManager {
        private static final Map<UUID, Integer> EXPIRY_TICKS = new HashMap<>();

        private BrineBuffManager() {}

        static void track(UUID playerUuid, int expiryTick) {
            EXPIRY_TICKS.put(playerUuid, expiryTick);
        }

        @SubscribeEvent
        public static void onServerTick(ServerTickEvent.Post event) {
            if (EXPIRY_TICKS.isEmpty()) {
                return;
            }
            MinecraftServer server = event.getServer();
            int now = server.getTickCount();
            var it = EXPIRY_TICKS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Integer> entry = it.next();
                if (now >= entry.getValue()) {
                    ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                    if (player != null) {
                        removeModifier(player);
                    }
                    it.remove();
                }
            }
        }

        @SubscribeEvent
        public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
            Player player = event.getEntity();
            if (EXPIRY_TICKS.remove(player.getUUID()) != null) {
                removeModifier(player);
            }
        }

        @SubscribeEvent
        public static void onServerStopping(ServerStoppingEvent event) {
            MinecraftServer server = event.getServer();
            for (UUID uuid : EXPIRY_TICKS.keySet()) {
                ServerPlayer player = server.getPlayerList().getPlayer(uuid);
                if (player != null) {
                    removeModifier(player);
                }
            }
            EXPIRY_TICKS.clear();
        }
    }
}
