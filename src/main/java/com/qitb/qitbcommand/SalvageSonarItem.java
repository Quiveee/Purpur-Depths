package com.qitb.qitbcommand;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.joml.Vector3f;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

public class SalvageSonarItem extends Item {
    private static final String[] DIRS = {"E", "SE", "S", "SW", "W", "NW", "N", "NE"};

    public SalvageSonarItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            sl.playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.9f, 1.8f);
            var sonarRing = new DustColorTransitionOptions(new Vector3f(0.22f, 0.96f, 1.0f), new Vector3f(0.06f, 0.38f, 0.78f), 1.25f);
            for (int i = 0; i < 24; i++) {
                double a = (Math.PI * 2.0 * i) / 24.0;
                sl.sendParticles(sonarRing, sp.getX() + Math.cos(a) * 2.5, sp.getY() + 0.9, sp.getZ() + Math.sin(a) * 2.5, 1, 0, 0, 0, 0);
            }

            BlockPos here = sp.blockPosition();
            String crateStr = findNearest(here, OceanSalvageSpawner.getCrates(), "Crate");
            String relayStr = findNearest(here, OceanSalvageSpawner.getRelays(), "Relay");

            String out;
            if (crateStr == null && relayStr == null) {
                out = "§b[Sonar] §7No crates or relays detected nearby. Sail into deep ocean!";
            } else {
                out = "§b[Sonar] ";
                if (crateStr != null) out += "§f" + crateStr;
                if (crateStr != null && relayStr != null) out += "  §8|  ";
                if (relayStr != null) out += "§d" + relayStr;
            }
            sp.displayClientMessage(Component.literal(out), true);
            sp.getCooldowns().addCooldown(this, 40);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static String findNearest(BlockPos here, List<BlockPos> list, String label) {
        if (list.isEmpty()) return null;
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (BlockPos p : list) {
            double d = p.distSqr(here);
            if (d < bestDistSq) {
                bestDistSq = d;
                best = p;
            }
        }
        if (best == null) return null;
        int dist = (int) Math.sqrt(bestDistSq);
        double angle = Math.atan2(best.getZ() - here.getZ(), best.getX() - here.getX());
        int idx = (int) Math.round(angle / (Math.PI / 4.0));
        idx = ((idx % 8) + 8) % 8;
        return label + ": §e" + dist + "m " + DIRS[idx] + (label.equals("Relay") ? " §8(Y=" + best.getY() + ")" : "");
    }
}
