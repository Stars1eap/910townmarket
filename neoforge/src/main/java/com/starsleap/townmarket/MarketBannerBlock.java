package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class MarketBannerBlock extends BannerBlock {
    public MarketBannerBlock(Properties properties) {
        super(DyeColor.BLUE, properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MarketBannerBlockEntity(pos, state);
    }
}
