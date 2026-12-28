package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class OxygenGeyserBlock extends Block {
    public OxygenGeyserBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(1.8f, 4.0f)
                .sound(SoundType.STONE)
                .lightLevel(s -> 6));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 20 != 0) return;
        serverLevel.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP,
                pos.getX() + 0.5D, pos.getY() + 1.1D, pos.getZ() + 0.5D,
                3, 0.2D, 0.35D, 0.2D, 0.05D);
        serverLevel.sendParticles(ParticleTypes.GLOW,
                pos.getX() + 0.5D, pos.getY() + 1.2D, pos.getZ() + 0.5D,
                1, 0.15D, 0.25D, 0.15D, 0.02D);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!level.isClientSide && entity instanceof LivingEntity le) {
            ServerLevel serverLevel = (ServerLevel) level;
            serverLevel.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP,
                    pos.getX() + 0.5D, pos.getY() + 1.1D, pos.getZ() + 0.5D,
                    10, 0.3D, 0.5D, 0.3D, 0.08D);
            level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.7F, 1.3F);
            if (le instanceof Player p) {
                p.setAirSupply(p.getMaxAirSupply());
                p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 200, 0, true, false));
            }
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel serverLevel = (ServerLevel) level;
            sp.setAirSupply(sp.getMaxAirSupply());
            sp.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 200, 0, true, false));
            serverLevel.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP,
                    pos.getX() + 0.5D, pos.getY() + 1.1D, pos.getZ() + 0.5D,
                    24, 0.4D, 0.9D, 0.4D, 0.12D);
            level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 1.0F, 1.5F);
            sp.sendSystemMessage(Component.literal("[Oxygen Geyser] The geyser vents fresh air.")
                    .withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
