package com.starsleap.townmarket;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(
            TownMarketMod.MOD_ID
    );
    public static final DeferredBlock<Block> MARKET_CRATE = BLOCKS.registerSimpleBlock(
            "market_crate",
            properties -> properties
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F, 3.0F)
                    .sound(SoundType.WOOD)
    );
    public static final DeferredBlock<MarketPedestalBlock> MARKET_PEDESTAL = BLOCKS.registerBlock(
            "market_pedestal",
            MarketPedestalBlock::new,
            properties -> properties
                    .mapColor(MapColor.DEEPSLATE)
                    .strength(3.5F, 6.0F)
                    .sound(SoundType.DEEPSLATE_BRICKS)
    );
    public static final DeferredBlock<MarketStockChestBlock> MARKET_STOCK_CHEST =
            BLOCKS.registerBlock(
                    "market_stock_chest",
                    MarketStockChestBlock::new,
                    properties -> properties
                            .mapColor(MapColor.WOOD)
                            .strength(2.5F, 3.0F)
                            .sound(SoundType.WOOD)
            );
    public static final DeferredBlock<Block> MARKET_TILE = BLOCKS.registerSimpleBlock(
            "market_tile",
            properties -> properties
                    .mapColor(MapColor.DEEPSLATE)
                    .strength(3.0F, 6.0F)
                    .sound(SoundType.DEEPSLATE_TILES)
    );
    public static final DeferredBlock<Block> MARKET_BEAM = BLOCKS.registerSimpleBlock(
            "market_beam",
            properties -> properties
                    .mapColor(MapColor.COLOR_BLUE)
                    .strength(3.5F, 7.0F)
                    .sound(SoundType.COPPER)
    );
    public static final DeferredBlock<Block> MARKET_LAMP = BLOCKS.registerSimpleBlock(
            "market_lamp",
            properties -> properties
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(1.5F, 3.0F)
                    .lightLevel(state -> 15)
                    .sound(SoundType.GLASS)
    );
    public static final DeferredBlock<MarketBannerBlock> MARKET_BANNER = BLOCKS.registerBlock(
            "market_banner",
            MarketBannerBlock::new,
            properties -> properties
                    .mapColor(MapColor.COLOR_BLUE)
                    .instabreak()
                    .noCollision()
                    .noOcclusion()
                    .sound(SoundType.WOOD)
    );

    private ModBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }
}
