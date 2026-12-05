package com.starsleap.townmarket;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(
            TownMarketMod.NAMESPACE
    );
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
    private ModItems() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(ModItems::addCreativeTabItems);
    }

    private static void addCreativeTabItems(BuildCreativeModeTabContentsEvent event) {
        if (!"tools_and_utilities".equals(event.getTabKey().identifier().getPath())) {
            return;
        }
        event.accept(new ItemStack(MARKET_TERMINAL.get()));
        event.accept(new ItemStack(GUIDE_BOOK.get()));
        event.accept(new ItemStack(TERMINAL_CORE.get()));
        event.accept(new ItemStack(EMERALD_BUNDLE.get()));
        event.accept(new ItemStack(IRON_BUNDLE.get()));
        event.accept(new ItemStack(MARKET_CRATE.get()));
    }
}

