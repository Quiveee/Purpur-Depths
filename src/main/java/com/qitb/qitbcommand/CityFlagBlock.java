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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CityFlagBlock extends Block {
    private static final VoxelShape POLE_SHAPE = Block.box(6.0, 0.0, 6.0, 10.0, 16.0, 10.0);

    public CityFlagBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(-1.0f, 3600000.0f) // Unbreakable except via Dismantle City
                .noLootTable()
                .sound(SoundType.METAL)
                .noOcclusion()
                .lightLevel(s -> 7));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 40 != 0) return;
        serverLevel.sendParticles(ParticleTypes.END_ROD,
                pos.getX() + 0.5D, pos.getY() + 8.0D, pos.getZ() + 0.5D,
                4, 0.35D, 0.5D, 0.35D, 0.05D);
        serverLevel.sendParticles(ParticleTypes.GLOW,
                pos.getX() + 0.5D, pos.getY() + 12.0D, pos.getZ() + 0.5D,
                2, 0.3D, 0.4D, 0.3D, 0.04D);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!level.isClientSide && entity instanceof Player p) {
            ServerLevel serverLevel = (ServerLevel) level;
            level.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 0.6F, 1.4F);
            serverLevel.sendParticles(ParticleTypes.END_ROD,
                    pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D,
                    8, 0.25D, 0.35D, 0.25D, 0.05D);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel serverLevel = (ServerLevel) level;
            level.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 0.8F, 1.1F);
            serverLevel.sendParticles(ParticleTypes.END_ROD,
                    pos.getX() + 0.5D, pos.getY() + 8.0D, pos.getZ() + 0.5D,
                    16, 0.45D, 0.9D, 0.45D, 0.08D);
            EmpireSavedData data = EmpireSavedData.get(sp.serverLevel());
            EmpireSavedData.PlayerData pd = data.getOrCreate(sp.getUUID());
            for (EmpireSavedData.CityEntry ce : pd.cities) {
                if (ce.pos.equals(pos) || ce.pos.closerThan(pos, 2.0)) {
                    String badge = ce.capital ? " §e[CAPITAL ★]" : "";
                    sp.sendSystemMessage(Component.literal("[City Charter] " + ce.name + badge
                            + " §7— Border: 64m | Dismantle from Dispatch Desk → CITIES tab.").withStyle(ChatFormatting.GOLD));
                    return InteractionResult.CONSUME;
                }
            }
            sp.sendSystemMessage(Component.literal("[City Charter] Chartered territory flag (unbreakable).").withStyle(ChatFormatting.GOLD));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return POLE_SHAPE;
    }
}
