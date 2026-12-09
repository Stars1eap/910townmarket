package com.starsleap.townmarket;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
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
    public static final DeferredItem<Item> AE_WAREHOUSE_LINK = ITEMS.registerItem(
            "ae_warehouse_link", MarketTerminalItem::new, properties -> properties.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> GUIDE_BOOK = ITEMS.registerItem(
            "guide_book",
            GuideBookItem::new,
            properties -> properties.stacksTo(1).rarity(Rarity.UNCOMMON)
    );
    public static final DeferredItem<Item> TOWN_JOURNAL = ITEMS.registerItem(
            "town_journal", TownJournalItem::new, properties -> properties.stacksTo(1)
    );
    public static final DeferredItem<Item> INN_RIVERFISH_MEAL = ITEMS.registerItem(
            SpecialFriend.MEAL, Item::new, properties -> properties.stacksTo(16)
                    .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(7).saturationModifier(0.6F).build())
    );
    public static final DeferredItem<Item> ORCHARD_PRESERVES = ITEMS.registerItem(
            "orchard_preserves", Item::new, properties -> properties.stacksTo(16)
                    .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(3).saturationModifier(0.5F).build()));
    public static final DeferredItem<Item> NIGHT_MARKET_PASTRY = ITEMS.registerItem(
            "night_market_pastry", Item::new, properties -> properties.stacksTo(16)
                    .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(6).saturationModifier(0.65F).build()));
    public static final DeferredItem<Item> TOWN_TOKEN = ITEMS.registerItem(
            "town_token", Item::new, properties -> properties.stacksTo(1).rarity(Rarity.UNCOMMON)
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
    public static final DeferredItem<Item> GUARD_BLADE = registerGuardBlade("guard_blade", 5.0F);
    public static final DeferredItem<Item> CAPTAIN_BLADE = registerGuardBlade("captain_blade", 9.0F);

    private static DeferredItem<Item> registerGuardBlade(String id, float damage) {
        return ITEMS.registerItem(id, Item::new,
                properties -> properties.sword(ToolMaterial.NETHERITE, damage, -2.0F).rarity(Rarity.EPIC)
                        .delayedComponent(DataComponents.ENCHANTMENTS, context -> {
                            var enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
                            enchantments.set(context.getOrThrow(Enchantments.SHARPNESS), 5);
                            return enchantments.toImmutable();
                        }));
    }
    public static final DeferredItem<Item> GUARD_BOW = ITEMS.registerItem(
            "guard_bow",
            GuardBowItem::new,
            properties -> properties.durability(384).rarity(Rarity.EPIC)
                    .delayedComponent(DataComponents.ENCHANTMENTS, context -> {
                        var enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
                        enchantments.set(context.getOrThrow(Enchantments.POWER), 5);
                        enchantments.set(context.getOrThrow(Enchantments.INFINITY), 1);
                        return enchantments.toImmutable();
                    })
    );
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MARKET_CRATE =
            ITEMS.registerSimpleBlockItem("market_crate", ModBlocks.MARKET_CRATE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MARKET_STOCK_CHEST =
            ITEMS.registerSimpleBlockItem("market_stock_chest", ModBlocks.MARKET_STOCK_CHEST);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MARKET_BANNER =
            ITEMS.registerSimpleBlockItem("market_banner", ModBlocks.MARKET_BANNER);
    public static final DeferredItem<TownEmblemItem> TOWN_EMBLEM = ITEMS.registerItem(
            "town_emblem", properties -> new TownEmblemItem(ModBlocks.TOWN_EMBLEM.get(), properties, false),
            Item.Properties::useBlockDescriptionPrefix);
    public static final DeferredItem<TownEmblemItem> TOWN_EMBLEM_SEAL = ITEMS.registerItem(
            "town_emblem_seal", properties -> new TownEmblemItem(ModBlocks.TOWN_EMBLEM.get(), properties, true));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TOWN_NOTICE_BOARD =
            ITEMS.registerSimpleBlockItem("town_notice_board", ModBlocks.TOWN_NOTICE_BOARD);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> NORTH_GATE_LANTERN =
            ITEMS.registerSimpleBlockItem("north_gate_lantern", ModBlocks.NORTH_GATE_LANTERN);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TOWN_MARKET_TAB =
            CREATIVE_TABS.register(
                    "townmarket910",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.townmarket910"))
                            .icon(() -> new ItemStack(MARKET_TERMINAL.get()))
                            .displayItems((parameters, output) -> {
                                output.accept(MARKET_TERMINAL.get());
                                if (com.starsleap.townmarket.api.FriendExtension.content() != null && TownMarketMod.aeAvailable()) {
                                    output.accept(AE_WAREHOUSE_LINK.get());
                                }
                                output.accept(GUIDE_BOOK.get());
                                output.accept(TOWN_JOURNAL.get());
                                if (com.starsleap.townmarket.api.FriendExtension.content() != null) {
                                    output.accept(INN_RIVERFISH_MEAL.get());
                                    output.accept(ORCHARD_PRESERVES.get());
                                    output.accept(NIGHT_MARKET_PASTRY.get());
                                }
                                output.accept(TOWN_TOKEN.get());
                                output.accept(TERMINAL_CORE.get());
                                output.accept(EMERALD_BUNDLE.get());
                                output.accept(IRON_BUNDLE.get());
                                output.accept(GUARD_BLADE.get());
                                output.accept(CAPTAIN_BLADE.get());
                                output.accept(GUARD_BOW.get());
                                output.accept(MARKET_CRATE.get());
                                output.accept(MARKET_STOCK_CHEST.get());
                                output.accept(MARKET_BANNER.get());
                                output.accept(TOWN_EMBLEM.get());
                                output.accept(TOWN_EMBLEM_SEAL.get());
                                output.accept(TOWN_NOTICE_BOARD.get());
                                output.accept(NORTH_GATE_LANTERN.get());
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

