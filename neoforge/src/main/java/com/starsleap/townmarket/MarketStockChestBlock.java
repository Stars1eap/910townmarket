package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class MarketStockChestBlock extends ChestBlock {
    public MarketStockChestBlock(Properties properties) {
        super(
                () -> ModBlockEntities.MARKET_STOCK_CHEST.get(),
                SoundEvents.CHEST_OPEN,
                SoundEvents.CHEST_CLOSE,
                properties
        );
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MarketStockChestBlockEntity(pos, state);
    }
}
