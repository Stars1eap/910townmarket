package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.Locale;

final class PriceHintEvents {
    private PriceHintEvents() {
    }

    static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || event.getEntity() == null
                || !TownMarketMod.hasMarketTerminal(event.getEntity())) {
            return;
        }
        String id = TownMarketMod.itemId(stack.getItem());
        MarketCatalog.Entry entry = TownMarketMod.catalogEntry(id);
        if (entry == null) {
            return;
        }
        if (TownMarketMod.procurementEnabled()) {
            var rules = TownMarketMod.procurementRules();
            boolean buy = rules.tradeLimit(id, entry, true) > 0;
            if (buy || rules.tradeLimit(id, entry, false) > 0) {
                event.getToolTip().add(Component.literal(
                        (buy ? "910 基准采购价 " : "910 基准回收价 ") + money(ProcurementPricing.baseCents(entry, rules.pricing()) / 100.0)
                ).withStyle(buy ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
            }
            return;
        }
        EconomyConfig config = TownMarketMod.economyConfig();
        double buy = entry.basePrice * config.buyMultiplier;
        double sell = entry.basePrice * config.sellMultiplier;
        boolean canSell = !id.contains("creative_")
                && (config.sellCategoryAllowed(TownMarketMod.categoryOf(id))
                || config.hasSellValueCap(id));
        event.getToolTip().add(Component.empty());
        event.getToolTip().add(Component.literal(
                "910菜市场基础参考买入 " + money(buy)
        ).withStyle(ChatFormatting.GREEN));
        event.getToolTip().add(Component.literal(
                canSell ? "910菜市场基础参考卖出 " + money(sell) : "910菜市场不收购"
        ).withStyle(canSell ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY));
    }

    private static String money(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
