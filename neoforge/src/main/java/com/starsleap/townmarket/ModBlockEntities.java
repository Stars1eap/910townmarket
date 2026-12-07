package com.starsleap.townmarket;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TownMarketMod.MOD_ID);
    public static final DeferredHolder<
            BlockEntityType<?>,
            BlockEntityType<MarketBannerBlockEntity>
            > MARKET_BANNER = BLOCK_ENTITIES.register(
            "market_banner",
            () -> new BlockEntityType<>(
                    MarketBannerBlockEntity::new,
                    ModBlocks.MARKET_BANNER.get()
            )
    );
    public static final DeferredHolder<
            BlockEntityType<?>,
            BlockEntityType<MarketStockChestBlockEntity>
            > MARKET_STOCK_CHEST = BLOCK_ENTITIES.register(
            "market_stock_chest",
            () -> new BlockEntityType<>(
                    MarketStockChestBlockEntity::new,
                    ModBlocks.MARKET_STOCK_CHEST.get()
            )
    );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TownEmblemBlockEntity>> TOWN_EMBLEM =
            BLOCK_ENTITIES.register("town_emblem", () -> new BlockEntityType<>(TownEmblemBlockEntity::new, ModBlocks.TOWN_EMBLEM.get()));

    private ModBlockEntities() {
    }

    public static void register(IEventBus modBus) {
        BLOCK_ENTITIES.register(modBus);
    }
}
