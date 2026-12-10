package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

final class ProcurementMenu extends TownMarketMenu {
    private enum Page { OVERVIEW, DELIVERIES, CONFIRM_DELIVERY, ASSEMBLY }

    private final ServerPlayer player;
    private final boolean counter;
    private Page page = Page.OVERVIEW;
    private ProcurementRules.Contract selected;

    private ProcurementMenu(int id, Inventory inventory, ServerPlayer player, boolean counter) {
        super(id, inventory, new SimpleContainer(DISPLAY_SLOTS));
        this.player = player;
        this.counter = counter;
        rebuild();
    }

    static void open(ServerPlayer player, boolean counter) {
        if (!TownVisits.requireRegistration(player)) return;
        if (!TownMarketMod.procurementEnabled() || counter && !VendorService.canTalk(player)) {
            return;
        }
        ProcurementService.observeMilestones(player);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new ProcurementMenu(id, inventory, player, counter),
                Component.literal("townmarket910:procurement")
        ));
    }

    private void rebuild() {
        display.clearContent();
        switch (page) {
            case OVERVIEW -> {
                List<String> lines = new ArrayList<>(ProcurementService.status(player));
                long goods = TownMarketMod.procurementCatalogSize();
                lines.add(goods > 0 ? "本世界的采购目录收录 " + goods + " 种物资。"
                        : "本世界的采购商品目录为空。补给委托、货款和资格可正常使用。");
                var pricing = TownMarketMod.procurementRules().pricing();
                lines.add("采购日结算：单日最多上涨 " + pricing.maxRisePercent() + "%、下跌 " + pricing.maxFallPercent() + "%。");
                lines.add("单价区间为基准价的 " + pricing.floorPercent() + "%～" + pricing.ceilingPercent() + "%。");
                lines.add("采购单价 " + unitLimitsText(pricing.purchaseUnitLimits())
                        + " · 回收单价 " + unitLimitsText(pricing.buybackUnitLimits()) + " 小镇币");
                if (!counter) {
                    lines.add("到镇内找到阿玖，即可交付补给和组装终端。");
                }
                entry(4, Items.WRITABLE_BOOK, "910 菜市场 · 采购公函", lines.toArray(String[]::new));
                entry(10, Items.WHEAT, counter ? "查看补给委托" : "查看补给需求", "农产、渔获、牧场、工坊。");
                entry(11, ModItems.TERMINAL_CORE.get(), "终端组装", "查看资格与所需零件。");
                entry(12, Items.EMERALD, "采购团队", "创建团队或查看团队成员。");
                entry(13, Items.LANTERN, "城镇手记", "查阅北门旧灯和镇内去处。");
                if (ProcurementService.canAssemble(player) && ProcurementService.hasTerminal(player)) {
                    entry(14, ModItems.MARKET_TERMINAL.get(), "打开采购终端", "查看团队当前可以采购的物资。");
                }
            }
            case DELIVERIES -> {
                entry(4, Items.BARREL, "阿玖的补给委托", "轮换补给积累更快；重复提交和临近资格时贡献递减。",
                        "每种委托每队每个采购日可交付一次。采购日按世界运行时间计算。");
                MarketState team = ProcurementService.team(player);
                int slot = 10;
                for (var contract : TownMarketMod.procurementRules().contracts()) {
                    boolean done = team != null && !team.procurement.canDeliver(contract, ProcurementService.day(player));
                    Item item = ProcurementService.contractItem(contract);
                    if (item == Items.AIR) {
                        entry(slot++, Items.BARRIER, contract.title() + " · 暂停", "本世界尚未加载 " + contract.itemId());
                    } else {
                        entry(slot++, item, contract.title() + (done ? " · 本采购日已交付" : ""),
                                item.getDefaultInstance().getHoverName().getString() + " ×" + contract.amount()
                                        + " · 货款 " + contract.payout(), done ? ProcurementService.untilNextDay(player)
                                        : "本单团队贡献 +" + nextContribution(team, contract));
                    }
                }
                entry(14, Items.ARROW, "返回采购公函");
            }
            case CONFIRM_DELIVERY -> {
                Item item = ProcurementService.contractItem(selected);
                entry(4, item, selected.title(), "从背包提交 " + item.getDefaultInstance().getHoverName().getString()
                        + " ×" + selected.amount() + "。", "团队贡献 +" + nextContribution(ProcurementService.team(player), selected)
                        + "，团队余额 +" + selected.payout() + "。");
                entry(10, Items.ARROW, "返回补给委托");
                entry(14, Items.EMERALD, "确认交付");
            }
            case ASSEMBLY -> {
                entry(4, ModItems.MARKET_TERMINAL.get(), "终端组装",
                        "团队达到 " + TownMarketMod.procurementRules().qualifications().terminalContribution()
                                + " 点贡献，并由一位成员完成下界要塞里程碑。",
                        "终端主板 ×1、翡翠能源模块 ×2、精铁框架 ×2。零件可以在普通工作台制作。",
                        "装好后，同队成员持有终端即可远程采购。");
                entry(10, Items.ARROW, "返回采购公函");
                if (counter && ProcurementService.canAssemble(player)) {
                    entry(14, ModItems.TERMINAL_CORE.get(), "确认组装", "消耗背包中的所需零件。");
                }
            }
        }
        display.setChanged();
        broadcastChanges();
    }

    private int nextContribution(MarketState team, ProcurementRules.Contract contract) {
        return team == null ? 0 : TownMarketMod.procurementRules().nextContribution(team.procurement, contract, ProcurementService.day(player));
    }

    private static String unitLimitsText(ProcurementPricing.UnitLimits limits) {
        return TownMarketMod.formatMoney(limits.minCents() / 100.0) + "～"
                + TownMarketMod.formatMoney(limits.maxCents() / 100.0);
    }

    private void entry(int slot, Item item, String title, String... lore) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(title).withStyle(ChatFormatting.GOLD));
        List<Component> lines = new ArrayList<>();
        for (String text : lore) {
            lines.add(Component.literal(text).withStyle(ChatFormatting.GRAY));
        }
        stack.set(DataComponents.LORE, new ItemLore(lines));
        display.setItem(slot, stack);
    }

    @Override
    public boolean stillValid(Player actor) {
        return actor == player && !actor.isRemoved() && TownMarketMod.procurementEnabled()
                && (!counter || VendorService.canTalk(player));
    }

    @Override
    public boolean clickMenuButton(Player actor, int slot) {
        if (!stillValid(actor) || slot < 10 || slot > 14 || display.getItem(slot).isEmpty()) {
            return false;
        }
        switch (page) {
            case OVERVIEW -> {
                switch (slot) {
                    case 10 -> page = Page.DELIVERIES;
                    case 11 -> page = Page.ASSEMBLY;
                    case 12 -> {
                        if (ProcurementService.team(player) == null) {
                            TeamSetupMenu.open(player);
                        } else {
                            TeamManageMenu.open(player);
                        }
                        return true;
                    }
                    case 13 -> {
                        TownJournalMenu.open(player);
                        return true;
                    }
                    case 14 -> {
                        TownMarketMod.openTerminal(player);
                        return true;
                    }
                    default -> { return false; }
                }
            }
            case DELIVERIES -> {
                if (slot == 14) {
                    page = Page.OVERVIEW;
                } else if (counter && ProcurementService.team(player) != null) {
                    selected = TownMarketMod.procurementRules().contracts().get(slot - 10);
                    if (ProcurementService.contractItem(selected) != Items.AIR) {
                        page = Page.CONFIRM_DELIVERY;
                    }
                }
            }
            case CONFIRM_DELIVERY -> {
                if (slot == 14) {
                    ProcurementService.deliver(player, selected);
                }
                page = Page.DELIVERIES;
            }
            case ASSEMBLY -> {
                if (slot == 10 || ProcurementService.assemble(player)) {
                    page = Page.OVERVIEW;
                }
            }
        }
        rebuild();
        return true;
    }
}
