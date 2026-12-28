package com.qitb.qitbcommand;

import com.qitb.qitbcommand.entity.RiftPiranhaEntity;
import com.qitb.qitbcommand.entity.RiftSharkEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class RiftcallerItem extends Item {

    private static final double MAX_SEARCH_DISTANCE = 24.0D;

    public RiftcallerItem() {
        super(new Item.Properties()
                .stacksTo(4)
                .rarity(Rarity.EPIC)
                .fireResistant());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
            Vec3 spawnPos = findSafeSpawn(serverLevel, sp);
            if (spawnPos == null) {
                sp.sendSystemMessage(Component.literal("[Riftcaller] No safe open water found — look into clear water and try again.")
                        .withStyle(ChatFormatting.RED));
                return InteractionResultHolder.fail(stack);
            }

            RiftSharkEntity shark = ModEntities.RIFT_SHARK.get().create(serverLevel);
            if (shark != null) {
                shark.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, sp.getYRot() + 180.0F, 0.0F);
                shark.setTarget(sp);
                serverLevel.addFreshEntity(shark);

                for (int i = 0; i < 3; i++) {
                    double angle = (Math.PI * 2.0D / 3.0D) * i;
                    Vec3 piranhaPos = new Vec3(
                            spawnPos.x + Math.cos(angle) * 2.0D,
                            spawnPos.y,
                            spawnPos.z + Math.sin(angle) * 2.0D
                    );
                    BlockPos piranhaBlock = BlockPos.containing(piranhaPos);
                    if (!isClearWaterSpawn(serverLevel, piranhaBlock, 0.9D, 1.4D)) continue;
                    RiftPiranhaEntity piranha = ModEntities.RIFT_PIRANHA.get().create(serverLevel);
                    if (piranha != null) {
                        piranha.moveTo(piranhaPos.x, piranhaPos.y, piranhaPos.z, 0.0F, 0.0F);
                        piranha.setTarget(sp);
                        serverLevel.addFreshEntity(piranha);
                    }
                }

                serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, spawnPos.x, spawnPos.y, spawnPos.z, 2, 0.5D, 0.5D, 0.5D, 0.0D);
                serverLevel.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, spawnPos.x, spawnPos.y, spawnPos.z, 35, 2.0D, 1.5D, 2.0D, 0.15D);
                serverLevel.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 2.0F, 0.7F);
                serverLevel.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 1.8F, 0.65F);

                sp.displayClientMessage(Component.literal("The Rift tears open... the Rift Shark answers.").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), true);
            }

            sp.getCooldowns().addCooldown(this, 20 * 15);
            if (!sp.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private static Vec3 findSafeSpawn(ServerLevel level, ServerPlayer player) {
        Vec3 look = player.getLookAngle().normalize();
        BlockPos playerPos = player.blockPosition();

        for (double distance = 4.0D; distance <= MAX_SEARCH_DISTANCE; distance += 1.0D) {
            BlockPos candidate = BlockPos.containing(player.position().add(look.scale(distance)));
            if (level.getBlockState(candidate).isSolid()) break;
            if (isClearWaterSpawn(level, candidate, 1.4D, 2.4D)) {
                return Vec3.atBottomCenterOf(candidate).add(0.0D, 0.5D, 0.0D);
            }
        }

        for (double radius = 2.0D; radius <= 6.0D; radius += 1.0D) {
            for (int i = 0; i < 16; i++) {
                double angle = (Math.PI * 2.0D / 16.0D) * i;
                for (int dy = -1; dy <= 2; dy++) {
                    BlockPos candidate = playerPos.offset(
                            (int) Math.round(Math.cos(angle) * radius),
                            dy,
                            (int) Math.round(Math.sin(angle) * radius));
                    if (isClearWaterSpawn(level, candidate, 1.4D, 2.4D)) {
                        return Vec3.atBottomCenterOf(candidate).add(0.0D, 0.5D, 0.0D);
                    }
                }
            }
        }
        return null;
    }

    private static boolean isClearWaterSpawn(ServerLevel level, BlockPos pos, double width, double height) {
        if (!level.getBlockState(pos).is(Blocks.WATER)) return false;
        int range = (int) Math.ceil(width / 2.0D);
        int maxY = pos.getY() + (int) Math.ceil(height);
        for (int x = pos.getX() - range; x <= pos.getX() + range; x++) {
            for (int z = pos.getZ() - range; z <= pos.getZ() + range; z++) {
                for (int y = pos.getY(); y <= maxY; y++) {
                    if (level.getBlockState(new BlockPos(x, y, z)).isSolid()) return false;
                }
            }
        }
        return true;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Use: Summon the Rift Shark & piranha pack").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("Consumed on use — Late-game boss relic").withStyle(ChatFormatting.DARK_GRAY));
    }
}
