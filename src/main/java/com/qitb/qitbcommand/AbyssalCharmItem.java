package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

import java.util.List;

public class AbyssalCharmItem extends Item {
    private static final DustColorTransitionOptions DIVE_RING =
            new DustColorTransitionOptions(new Vector3f(0.22f, 0.96f, 1.0f), new Vector3f(0.08f, 0.36f, 0.85f), 1.3f);

    public AbyssalCharmItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            sp.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 3600, 0, false, true));
            sp.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 3600, 0, false, true));
            ServerLevel sl = sp.serverLevel();
            sl.playSound(null, sp.blockPosition(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 0.9f, 1.15f);
            for (int i = 0; i < 24; i++) {
                double a = (Math.PI * 2.0 * i) / 24.0;
                sl.sendParticles(DIVE_RING, sp.getX() + Math.cos(a) * 1.4, sp.getY() + 1.0, sp.getZ() + Math.sin(a) * 1.4, 1, 0, 0, 0, 0);
            }
            sl.sendParticles(ParticleTypes.BUBBLE_POP, sp.getX(), sp.getY() + 1.0, sp.getZ(), 14, 0.5, 0.5, 0.5, 0.05);
            sp.displayClientMessage(Component.literal("§b[Abyssal Dive] §f3m Conduit Power + Dolphin's Grace!"), true);
            sp.getCooldowns().addCooldown(this, 6000); // 5m cooldown
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Right-Click: 3m Deep-Sea Dive Mode").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("Conduit Power + Dolphin's Grace (5m cd)").withStyle(ChatFormatting.GRAY));
    }
}
