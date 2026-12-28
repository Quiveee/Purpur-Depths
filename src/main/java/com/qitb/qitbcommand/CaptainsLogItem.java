package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Random;

public class CaptainsLogItem extends Item {
    private static final Random RNG = new Random();
    private static final String[] ENTRIES = {
            "Log #04 — First Continent: The northern highlands hold iron veins deep enough to build a rail line around the coast.",
            "Log #11 — The Oil Drift: Black slicks appeared three days west of the strait. Someone down there is drilling—or something broke loose.",
            "Log #19 — Second Continent: We charted thick pine valleys ideal for a timber depot. Left a brass buoy at the cove.",
            "Log #27 — The Sunken Relay: Our radio signal bounced off metal beneath the deep trench. No ship we built is supposed to be down there.",
            "Log #33 — Third Continent: Winds hit harder above Y=220. Any airship crossing the gap should carry extra fuel and spare sails.",
            "Log #41 — Lost Supply Flight: Cargo Pod #7 went off course in the fog. If you spot orange concrete on a reef, take what's left.",
            "Log #52 — Fourth & Fifth Continents: Legends say there are still uncharted islands no larger than a village between the mainlands.",
            "Log #60 — Final Entry: Five continents, one endless ocean. Build your cities far enough apart, and the compass will always lead you home."
    };

    public CaptainsLogItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (!sp.getAbilities().instabuild) {
                stack.shrink(1);
            }
            String entry = ENTRIES[RNG.nextInt(ENTRIES.length)];
            sp.level().playSound(null, sp.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.0f);
            sp.sendSystemMessage(Component.literal("[Captain's Log] ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal(entry).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
            sp.giveExperiencePoints(15);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
