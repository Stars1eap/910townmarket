package com.starsleap.townmarket;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(
            TownMarketMod.NAMESPACE
    );
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TownMarketMod.NAMESPACE);
    public static final DeferredItem<Item> MARKET_TERMINAL = ITEMS.registerItem(
            "market_terminal",
            MarketTerminalItem::new,
            properties -> properties.stacksTo(1).rarity(Rarity.RARE)
    );
    public static final DeferredItem<Item> GUIDE_BOOK = ITEMS.registerItem(
            "guide_book",
            GuideBookItem::new,
            properties -> properties.stacksTo(1).rarity(Rarity.UNCOMMON)
    );
    public static final DeferredItem<Item> TERMINAL_CORE = ITEMS.registerItem(
            "terminal_core",
            Item::new,
            properties -> properties.stacksTo(16)
    );
    public static final DeferredItem<Item> EMERALD_BUNDLE = ITEMS.registerItem(
            "emerald_bundle",
            Item::new,
            properties -> properties.stacksTo(16)
    );
    public static final DeferredItem<Item> IRON_BUNDLE = ITEMS.registerItem(
            "iron_bundle",
            Item::new,
            properties -> properties.stacksTo(16)
    );
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MARKET_CRATE =
            ITEMS.registerSimpleBlockItem("market_crate", ModBlocks.MARKET_CRATE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MARKET_PEDESTAL =
            ITEMS.registerSimpleBlockItem("market_pedestal", ModBlocks.MARKET_PEDESTAL);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MARKET_STOCK_CHEST =
            ITEMS.registerSimpleBlockItem("market_stock_chest", ModBlocks.MARKET_STOCK_CHEST);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MARKET_TILE =
            ITEMS.registerSimpleBlockItem("market_tile", ModBlocks.MARKET_TILE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MARKET_BEAM =
            ITEMS.registerSimpleBlockItem("market_beam", ModBlocks.MARKET_BEAM);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MARKET_LAMP =
            ITEMS.registerSimpleBlockItem("market_lamp", ModBlocks.MARKET_LAMP);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MARKET_BANNER =
            ITEMS.registerSimpleBlockItem("market_banner", ModBlocks.MARKET_BANNER);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TOWN_MARKET_TAB =
            CREATIVE_TABS.register(
                    "townmarket910",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.townmarket910"))
                            .icon(() -> new ItemStack(MARKET_TERMINAL.get()))
                            .displayItems((parameters, output) -> {
                                output.accept(MARKET_TERMINAL.get());
                                output.accept(GUIDE_BOOK.get());
                                output.accept(TERMINAL_CORE.get());
                                output.accept(EMERALD_BUNDLE.get());
                                output.accept(IRON_BUNDLE.get());
                                output.accept(MARKET_CRATE.get());
                                output.accept(MARKET_PEDESTAL.get());
                                output.accept(MARKET_STOCK_CHEST.get());
                                output.accept(MARKET_TILE.get());
                                output.accept(MARKET_BEAM.get());
                                output.accept(MARKET_LAMP.get());
                                output.accept(MARKET_BANNER.get());
                            })
                            .build()
            );

    private ModItems() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        CREATIVE_TABS.register(modBus);
    }
}

