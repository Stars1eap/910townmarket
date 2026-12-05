package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class MarketStockChestBlockEntity extends ChestBlockEntity {
    public MarketStockChestBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MARKET_STOCK_CHEST.get(), pos, state);
    }

    @Override
    public BlockEntityType<?> getType() {
        return ModBlockEntities.MARKET_STOCK_CHEST.get();
    }
}
