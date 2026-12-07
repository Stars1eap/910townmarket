package com.starsleap.townmarket;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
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
    public static final DeferredBlock<MarketStockChestBlock> MARKET_STOCK_CHEST =
            BLOCKS.registerBlock(
                    "market_stock_chest",
                    MarketStockChestBlock::new,
                    properties -> properties
                            .mapColor(MapColor.WOOD)
                            .strength(2.5F, 3.0F)
                            .sound(SoundType.WOOD)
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
    public static final DeferredBlock<TownNoticeBoardBlock> TOWN_NOTICE_BOARD = BLOCKS.registerBlock(
            "town_notice_board", TownNoticeBoardBlock::new,
            properties -> properties.mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
    );
    public static final DeferredBlock<TownEmblemBlock> TOWN_EMBLEM = BLOCKS.registerBlock(
            "town_emblem", TownEmblemBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_BLUE).strength(0.6F)
                    .noCollision().noOcclusion().sound(SoundType.WOOD));
    public static final DeferredBlock<LanternBlock> NORTH_GATE_LANTERN = BLOCKS.registerBlock(
            "north_gate_lantern", LanternBlock::new,
            properties -> properties.mapColor(MapColor.COLOR_ORANGE).strength(3.5F)
                    .sound(SoundType.LANTERN).noOcclusion().requiresCorrectToolForDrops().lightLevel(state -> 15)
    );
    private ModBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }
}
