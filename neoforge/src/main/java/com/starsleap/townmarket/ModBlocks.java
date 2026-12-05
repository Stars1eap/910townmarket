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
    public static final DeferredBlock<Block> MARKET_PLASTER = decor(
            "market_plaster", MapColor.SNOW, SoundType.WOOL);
    public static final DeferredBlock<Block> MARKET_BRICK = decor(
            "market_brick", MapColor.COLOR_GRAY, SoundType.STONE);
    public static final DeferredBlock<Block> MARKET_WALL = decor(
            "market_wall", MapColor.DEEPSLATE, SoundType.DEEPSLATE_BRICKS);
    public static final DeferredBlock<Block> MARKET_ROOF_BLUE = decor(
            "market_roof_blue", MapColor.COLOR_BLUE, SoundType.WOOD);
    public static final DeferredBlock<Block> MARKET_ROOF_BLACK = decor(
            "market_roof_black", MapColor.COLOR_BLACK, SoundType.WOOD);
    public static final DeferredBlock<Block> MARKET_ROAD = decor(
            "market_road", MapColor.STONE, SoundType.STONE);
    public static final DeferredBlock<Block> MARKET_AWNING_BLUE = decor(
            "market_awning_blue", MapColor.COLOR_BLUE, SoundType.WOOL);
    public static final DeferredBlock<Block> MARKET_AWNING_GOLD = decor(
            "market_awning_gold", MapColor.COLOR_YELLOW, SoundType.WOOL);
    public static final DeferredBlock<Block> MARKET_WOOD_FRAME = decor(
            "market_wood_frame", MapColor.WOOD, SoundType.WOOD);
    public static final DeferredBlock<Block> MARKET_FLOOR = decor(
            "market_floor", MapColor.DEEPSLATE, SoundType.DEEPSLATE_TILES);
    public static final DeferredBlock<Block> MARKET_GRATE = decor(
            "market_grate", MapColor.COLOR_GRAY, SoundType.METAL);
    public static final DeferredBlock<Block> MARKET_PLANTER = decor(
            "market_planter", MapColor.PLANT, SoundType.WOOD);
    public static final DeferredBlock<Block> MARKET_BOOKSHELF = decor(
            "market_bookshelf", MapColor.WOOD, SoundType.WOOD);
    public static final DeferredBlock<Block> MARKET_STORAGE = decor(
            "market_storage", MapColor.WOOD, SoundType.WOOD);
    public static final DeferredBlock<Block> MARKET_GOLD_TRIM = decor(
            "market_gold_trim", MapColor.GOLD, SoundType.COPPER);
    public static final DeferredBlock<MarketDrawbridgeBlock> MARKET_DRAWBRIDGE =
            BLOCKS.registerBlock(
                    "market_drawbridge",
                    MarketDrawbridgeBlock::new,
                    properties -> properties
                            .mapColor(MapColor.WOOD)
                            .strength(2.5F, 4.0F)
                            .sound(SoundType.WOOD)
                            .noOcclusion()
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

    private static DeferredBlock<Block> decor(
            String id,
            MapColor color,
            SoundType sound
    ) {
        return BLOCKS.registerSimpleBlock(
                id,
                properties -> properties
                        .mapColor(color)
                        .strength(2.0F, 4.0F)
                        .sound(sound)
        );
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }
}
