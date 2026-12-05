package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class MarketBannerBlockEntity extends BannerBlockEntity {
    public MarketBannerBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, DyeColor.BLUE);
    }

    @Override
    public BlockEntityType<?> getType() {
        return ModBlockEntities.MARKET_BANNER.get();
    }
}
