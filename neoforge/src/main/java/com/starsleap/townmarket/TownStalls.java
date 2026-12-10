package com.starsleap.townmarket;

import java.util.SplittableRandom;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/** Daily, bounded offers on existing villager trade screens. No terminal funds involved. */
final class TownStalls {
    private static final String PREFIX = "townmarket910_population_stall_";
    private static final String DAY = "TownStallDay";
    private static final String POSITION_SEED = "TownStallSeed";
    private static final Stock[] GOODS = {
            new Stock(Items.BREAD, 4), new Stock(Items.COOKED_COD, 4), new Stock(Items.PUMPKIN_PIE, 3),
            new Stock(Items.APPLE, 5), new Stock(Items.LANTERN, 2), new Stock(Items.FLOWER_POT, 3),
            new Stock(Items.TORCH, 12), new Stock(Items.PAPER, 8), new Stock(Items.HONEY_BOTTLE, 2),
            new Stock(Items.BRICK, 8), new Stock(Items.STRING, 5), new Stock(Items.CANDLE, 3)
    };

    private TownStalls() {}

    static void prepare(ServerLevel level, Villager stall) {
        if (stall.getTradingPlayer() != null || stall.isBaby()) return;
        String tag = stall.entityTags().stream().filter(t -> t.startsWith(PREFIX)).findFirst().orElse(null);
        if (tag == null) return;
        var data = stall.getPersistentData();
        long day = TownChapter.today(level);
        if (day <= data.getLongOr(DAY, Long.MIN_VALUE)) return;
        long seed = data.getLongOr(POSITION_SEED, stall.blockPosition().asLong() ^ tag.hashCode());
        var rng = new SplittableRandom(seed ^ Long.rotateLeft(day * 0x9e3779b97f4a7c15L, 21));
        var offers = new MerchantOffers();
        if (tag.startsWith(PREFIX + "alley_")) {
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 48),
                    new ItemStack(ModItems.SEALED_BOOK_CASE.get()), 1, 0, 0));
        } else {
            int first = rng.nextInt(GOODS.length);
            int second = (first + 1 + rng.nextInt(GOODS.length - 1)) % GOODS.length;
            add(offers, GOODS[first], rng.nextInt(1, 3));
            add(offers, GOODS[second], rng.nextInt(1, 3));
        }
        stall.setOffers(offers);
        data.putLong(DAY, day);
        data.putLong(POSITION_SEED, seed);
    }

    private static void add(MerchantOffers offers, Stock stock, int cost) {
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, cost), new ItemStack(stock.item(), stock.count()), 6, 0, 0));
    }

    private record Stock(Item item, int count) {}
}
