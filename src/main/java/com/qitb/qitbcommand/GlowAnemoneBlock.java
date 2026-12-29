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
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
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

public class GlowAnemoneBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 16.0, 13.0);

    public GlowAnemoneBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(0.2f)
                .sound(SoundType.CORAL_BLOCK)
                .noCollission()
                .noOcclusion()
                .lightLevel(s -> 11));
        this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, Boolean.FALSE));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        long time = level.getGameTime();
        int depth = Mth.clamp(level.getSeaLevel() - pos.getY(), 0, 160);
        double depthScale = 1.0D + depth / 120.0D;
        double pulse = 0.5D + 0.5D * Math.sin(time * 0.12D);

        if (time % 3L == 0L) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radius = 0.15D + random.nextDouble() * 0.35D;

            level.addParticle(ParticleTypes.GLOW,
                    pos.getX() + 0.5D + Math.cos(angle) * radius,
                    pos.getY() + 0.5D + random.nextDouble() * 0.9D,
                    pos.getZ() + 0.5D + Math.sin(angle) * radius,
                    Math.cos(angle) * 0.008D,
                    0.015D * depthScale,
                    Math.sin(angle) * 0.008D);
        }

        if (random.nextFloat() < 0.18F + (float)(pulse * 0.12D)) {
            level.addParticle(ParticleTypes.END_ROD,
                    pos.getX() + 0.5D + random.nextGaussian() * 0.25D,
                    pos.getY() + 0.7D + random.nextDouble() * 0.7D,
                    pos.getZ() + 0.5D + random.nextGaussian() * 0.25D,
                    0.0D, 0.012D, 0.0D);
        }
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!level.isClientSide && entity instanceof LivingEntity le) {
            ServerLevel serverLevel = (ServerLevel) level;
            serverLevel.sendParticles(ParticleTypes.GLOW,
                    pos.getX() + 0.5D, pos.getY() + 0.8D, pos.getZ() + 0.5D,
                    8, 0.3D, 0.4D, 0.3D, 0.06D);
            level.playSound(null, pos, SoundEvents.CORAL_BLOCK_FALL, SoundSource.BLOCKS, 0.6F, 1.2F);
            if (le instanceof Player p) {
                p.sendSystemMessage(Component.literal("[Glow Anemone] The coral sways under your feet.")
                        .withStyle(ChatFormatting.AQUA));
            }
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ServerLevel serverLevel = (ServerLevel) level;
            serverLevel.sendParticles(ParticleTypes.GLOW,
                    pos.getX() + 0.5D, pos.getY() + 0.9D, pos.getZ() + 0.5D,
                    24, 0.5D, 0.7D, 0.5D, 0.1D);
            level.playSound(null, pos, SoundEvents.CORAL_BLOCK_PLACE, SoundSource.BLOCKS, 1.0F, 1.4F);
            sp.sendSystemMessage(Component.literal("[Glow Anemone] The anemone pulses, shedding light.")
                    .withStyle(ChatFormatting.AQUA));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        boolean inWater = ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER;
        BlockState candidate = this.defaultBlockState().setValue(WATERLOGGED, inWater);
        return candidate.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? candidate : null;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return Block.canSupportCenter(level, below, Direction.UP)
                || level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        } else if (neighborState.getFluidState().is(Fluids.WATER)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            state = state.setValue(WATERLOGGED, Boolean.TRUE);
        }
        if (dir == Direction.DOWN && !state.canSurvive(level, pos)) {
            return state.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }
}
