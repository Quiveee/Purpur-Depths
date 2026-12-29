package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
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
                .noOcclusion()
                .lightLevel(s -> 6));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.getFluidState(pos).isSource()) return;

        long time = level.getGameTime();
        int depth = Mth.clamp(level.getSeaLevel() - pos.getY(), 0, 160);
        double depthScale = 1.0D + depth / 100.0D;
        double pulse = 0.5D + 0.5D * Math.sin(time * 0.18D);

        if (time % 4L == 0L) {
            int count = 1 + (int)(pulse * 3.0D);
            level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP,
                    pos.getX() + 0.5D, pos.getY() + 0.8D, pos.getZ() + 0.5D,
                    0.0D, 0.10D * depthScale, 0.0D);
            for (int i = 0; i < count; i++) {
                level.addParticle(ParticleTypes.BUBBLE,
                        pos.getX() + 0.5D + random.nextGaussian() * 0.18D,
                        pos.getY() + 0.9D,
                        pos.getZ() + 0.5D + random.nextGaussian() * 0.18D,
                        0.0D, 0.08D + pulse * 0.04D, 0.0D);
            }
        }

        if (time % 7L == 0L) {
            level.addParticle(ParticleTypes.GLOW,
                    pos.getX() + 0.5D + random.nextDouble() * 0.3D - 0.15D,
                    pos.getY() + 0.7D + random.nextDouble() * 0.4D,
                    pos.getZ() + 0.5D + random.nextDouble() * 0.3D - 0.15D,
                    0.0D, 0.015D * depthScale, 0.0D);
        }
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
