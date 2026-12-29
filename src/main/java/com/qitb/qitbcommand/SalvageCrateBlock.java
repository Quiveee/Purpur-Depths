package com.qitb.qitbcommand;


import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Random;

public class SalvageCrateBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final Random RNG = new Random();

    public SalvageCrateBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(1.2f, 2.0f)
                .sound(SoundType.WOOD)
                .noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, Boolean.FALSE));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            sl.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.0f, 0.85f);
            sl.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.8f, 0.75f);
            sl.playSound(null, pos, SoundEvents.PLAYER_SPLASH, SoundSource.BLOCKS, 0.6f, 1.1f);
            sl.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 16, 0.4, 0.3, 0.4, 0.05);
            sl.destroyBlock(pos, false);

            // Modest chance for a Drift Bottle (25%)
            if (RNG.nextInt(100) < 25) {
                give(sp, new ItemStack(ModItems.DRIFT_BOTTLE.get()));
            }

            // 2 modest scrap/utility items
            for (int i = 0; i < 2; i++) {
                give(sp, rollScrapLoot());
            }
            sp.sendSystemMessage(Component.literal("[Salvage] Opened a common drifting crate.").withStyle(ChatFormatting.GRAY));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static ItemStack rollScrapLoot() {
        return switch (RNG.nextInt(10)) {
            case 0 -> new ItemStack(Items.STICK, 4 + RNG.nextInt(6));
            case 1 -> new ItemStack(Items.OAK_PLANKS, 3 + RNG.nextInt(5));
            case 2 -> new ItemStack(Items.IRON_NUGGET, 3 + RNG.nextInt(6));
            case 3 -> new ItemStack(Items.GOLD_NUGGET, 2 + RNG.nextInt(5));
            case 4 -> new ItemStack(Items.DRIED_KELP, 3 + RNG.nextInt(5));
            case 5 -> new ItemStack(Items.STRING, 2 + RNG.nextInt(4));
            case 6 -> new ItemStack(Items.COAL, 2 + RNG.nextInt(4));
            case 7 -> new ItemStack(Items.COPPER_INGOT, 1 + RNG.nextInt(3));
            case 8 -> new ItemStack(Items.CHAIN, 1 + RNG.nextInt(3));
            default -> new ItemStack(Items.PRISMARINE_SHARD, 1 + RNG.nextInt(2));
        };
    }

    private static void give(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) {
            sp.drop(stack, false);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        boolean inWater = ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER;
        return this.defaultBlockState().setValue(WATERLOGGED, inWater);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        } else if (neighborState.getFluidState().is(Fluids.WATER)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            return state.setValue(WATERLOGGED, Boolean.TRUE);
        }
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }
}
