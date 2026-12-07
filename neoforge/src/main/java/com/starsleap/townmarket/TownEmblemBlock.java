package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class TownEmblemBlock extends BaseEntityBlock {
    static final BooleanProperty SEAL = BooleanProperty.create("seal");
    private static final VoxelShape[] SHAPES = new VoxelShape[6];
    static {
        SHAPES[Direction.NORTH.ordinal()] = Block.box(0, 0, 15, 16, 16, 16);
        SHAPES[Direction.SOUTH.ordinal()] = Block.box(0, 0, 0, 16, 16, 1);
        SHAPES[Direction.WEST.ordinal()] = Block.box(15, 0, 0, 16, 16, 16);
        SHAPES[Direction.EAST.ordinal()] = Block.box(0, 0, 0, 1, 16, 16);
        SHAPES[Direction.UP.ordinal()] = Block.box(0, 0, 0, 16, 1, 16);
        SHAPES[Direction.DOWN.ordinal()] = Block.box(0, 15, 0, 16, 16, 16);
    }

    TownEmblemBlock(Properties properties) {
        super(properties);
        registerDefaultState(face(Direction.NORTH, false));
    }

    BlockState face(Direction direction, boolean seal) {
        return stateDefinition.any().setValue(BlockStateProperties.FACING, direction).setValue(SEAL, seal);
    }


    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.FACING, SEAL);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TownEmblemBlockEntity(pos, state);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean seal = context.getItemInHand().is(ModItems.TOWN_EMBLEM_SEAL.get());
        return face(context.getClickedFace(), seal);
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction front = state.getValue(BlockStateProperties.FACING);
        BlockPos behind = pos.relative(front.getOpposite());
        return level.getBlockState(behind).isFaceSturdy(level, behind, front);
    }

    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction side, BlockPos neighbour, BlockState neighbourState, RandomSource random) {
        return side == state.getValue(BlockStateProperties.FACING).getOpposite() && !state.canSurvive(level, pos)
                ? Blocks.AIR.defaultBlockState() : super.updateShape(state, level, ticks, pos, side, neighbour, neighbourState, random);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(BlockStateProperties.FACING).ordinal()];
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.FACING, rotation.rotate(state.getValue(BlockStateProperties.FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(BlockStateProperties.FACING, mirror.mirror(state.getValue(BlockStateProperties.FACING)));
    }
}
