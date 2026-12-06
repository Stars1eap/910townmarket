package com.starsleap.townmarket;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.state.BlockState;

public final class MarketBanners {
    private static final ResourceKey<BannerPattern> MARKET_910 = ResourceKey.create(
            Registries.BANNER_PATTERN,
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "market_910")
    );
    private static final ResourceKey<BannerPattern> BORDER = ResourceKey.create(
            Registries.BANNER_PATTERN,
            Identifier.withDefaultNamespace("border")
    );

    private MarketBanners() {
    }

    static void decorate(ServerLevel level, net.minecraft.core.BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BannerBlock)) {
            return;
        }
        if (state.getBlock() != ModBlocks.MARKET_BANNER.get()) {
            level.setBlockAndUpdate(
                    pos,
                    ModBlocks.MARKET_BANNER.get().defaultBlockState()
                            .setValue(BannerBlock.ROTATION, state.getValue(BannerBlock.ROTATION))
            );
        }
        if (!(level.getBlockEntity(pos) instanceof BannerBlockEntity banner)) {
            return;
        }
        applyPatterns(banner, level.registryAccess());
        level.sendBlockUpdated(pos, banner.getBlockState(), banner.getBlockState(),
                net.minecraft.world.level.block.Block.UPDATE_ALL);
    }

    static void applyPatterns(BannerBlockEntity banner, RegistryAccess registries) {
        HolderGetter<BannerPattern> patterns =
                registries.lookupOrThrow(Registries.BANNER_PATTERN);
        BannerPatternLayers.Builder layers = new BannerPatternLayers.Builder()
                .addIfRegistered(patterns, BORDER, DyeColor.YELLOW)
                .addIfRegistered(patterns, MARKET_910, DyeColor.YELLOW);
        banner.setComponents(DataComponentMap.builder()
                .set(DataComponents.BANNER_PATTERNS, layers.build())
                .build());
        banner.setChanged();
    }
}
