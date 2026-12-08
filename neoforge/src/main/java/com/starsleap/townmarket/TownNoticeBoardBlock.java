package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

final class TownNoticeBoardBlock extends Block {
    private static final IntegerProperty PANEL = IntegerProperty.create("panel", 0, 3);

    TownNoticeBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(PANEL, 0));
    }

    BlockState header(Direction front, int panel) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front).setValue(PANEL, panel);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, PANEL);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING,
                rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = rotate(state, mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        int panel = state.getValue(PANEL);
        return mirror == Mirror.NONE || panel == 0 ? mirrored : mirrored.setValue(PANEL, 4 - panel);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            ServerStory.viewExhibit(serverPlayer, pos);
            if (SpecialFriend.hasNotice(serverPlayer)) TownJournalMenu.open(serverPlayer, 17);
            else TownJournalMenu.open(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }
}
