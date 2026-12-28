package com.qitb.qitbcommand;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return POLE_SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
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
}
