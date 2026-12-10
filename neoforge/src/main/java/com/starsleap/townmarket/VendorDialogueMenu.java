package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

public final class VendorDialogueMenu extends TownMarketMenu {
    private final ServerPlayer player;
    private final SimpleContainer container;
    private boolean storyReply;
    private TownWorkPlan workOffer;

    boolean talkingToPrincipal() { return VendorService.isTownPrincipal(player); }

    private VendorDialogueMenu(
            int id,
            Inventory inventory,
            SimpleContainer container,
            ServerPlayer player
    ) {
        super(id, inventory, container);
        this.player = player;
        this.container = container;
        rebuild();
    }

    static void open(ServerPlayer player) {
        if (VendorService.isTownPrincipal(player)) TownVisits.meetPerson(player, "vendor", "镇长 · 阿玖", "vendor");
        SimpleContainer container = new SimpleContainer(54);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new VendorDialogueMenu(
                        id,
                        inventory,
                        container,
                        player
                ),
                Component.literal("townmarket910:dialogue_vendor")
        ));
    }

    private void rebuild() {
        storyReply = false;
        workOffer = null;
        for (int slot = 0; slot < 54; slot++) {
            container.setItem(slot, ItemStack.EMPTY);
        }
        boolean principal = VendorService.isTownPrincipal(player);
        String speaker = principal ? "镇长阿玖 · 910 菜市场" : "910 行商";
        double progress = TownMarketMod.vendorProgress(player);
        String greeting = TownMarketMod.vendorRewarded(player)
                ? "“又见面了。货、消息，还是麻烦？”"
                : progress > 0.0
                ? "“上次带来的东西不错。今晚还准备了什么？”"
                : "“夜雾刚好。说吧，你到 910 菜市场来做什么？”";
        String relationship = switch (VendorReputation.tier(progress)) {
            case 3 -> "“内圈客人。今晚的价和货，都会给你留面子。”";
            case 2 -> "“常客了。普通杂货我也愿意多收一些。”";
            case 1 -> "“熟客。别再拿一车废木头来试探我。”";
            default -> "“陌生脸。高价值货算贡献，普通货只能低价回收。”";
        };
        container.setItem(4, named(
                Items.POLISHED_DEEPSLATE,
                speaker,
                principal ? "阿玖放下手里的镇务账册。" : "行商挪开了盖着货箱的布。",
                greeting,
                relationship,
                "“20、60、90，是三道门槛。关系越深，货越好，回收价也越高。”"
        ));
        option(10, Items.DIAMOND, "我来交高价值货", "增加菜市场贡献。");
        option(11, Items.EMERALD, "我想进货", "查看今日随机货架。");
        option(12, Items.CHEST, "处理普通杂物", "低价回收木材、矿锭和农产品。");
        if (TownMarketMod.procurementEnabled()) {
            String introduction = TownVisits.acquaintanceLine(player, "vendor", "“城里的日常用度，靠各家把货送齐。”",
                    "“记得军营和旅店借出去的那盏灯吗？那几份借条我还留着。”");
            container.setItem(4, named(Items.WRITABLE_BOOK, speaker, introduction,
                    "“采购公函上有每份委托的贡献和终端组装条件。”"));
            option(10, Items.WRITABLE_BOOK, "查看城镇采购公函", "交付补给、查看团队资格与组装终端。");
            option(11, Items.EMERALD, "看看阿玖的今日杂货", "游戏午夜换货，所有队伍共用库存。");
            option(12, Items.BARREL, "在阿玖柜台出售", "按镇内回收价结算。");
        }
        option(13, Items.COMPASS, "我只是路过", "结束交谈，不进行交易。");
        if (principal) {
            option(15, Items.BOOK, "你为什么还亲自看账？", "聊聊阿玖接手城务之前的事。");
        }
        if (principal && MarketOutpostWorldgen.isCompact(player.level())) {
            String story = TownStory.option(player, TownStory.VENDOR);
            String hint = TownStory.hint(player);
            if (story != null) {
                option(14, Items.LANTERN, story, TownStory.TITLE);
            } else if (hint != null) {
                option(14, Items.BOOK, "问问北门旧灯的事", hint);
            }
        }
        if (principal) {
            String chapter = TownChapterDialogue.option(player, "vendor");
            if (chapter != null) option(16, Items.WRITABLE_BOOK, chapter, TownChapterDialogue.TITLE);
            option(17, Items.BOOK, "翻开城镇手册", "初识 910 · 街巷有回声 · 镇内去处");
            workOffer = TownWorkOrders.offer(player, "vendor");
            if (workOffer != null) workOption(18, workOffer);
            friendOption();
        }
        container.setItem(53, named(Items.BARRIER, "结束对话", "离开柜台。"));
        container.setChanged();
        broadcastChanges();
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player clickedPlayer) {
        if (!stillValid(clickedPlayer)) {
            return;
        }
        if (slotId == 53 || slotId == 13) {
            player.closeContainer();
            return;
        }
        if (slotId == 25 && VendorService.isTownPrincipal(player) && !container.getItem(25).isEmpty()) {
            TownJournalMenu.openFriend(player);
            return;
        }
        if (storyReply) {
            if (slotId == 10) {
                rebuild();
            } else if ((slotId == 22 && workOffer == TownWorkPlan.FIRST_SUPPLY)
                    || (slotId == 24 && workOffer == TownWorkPlan.FIRST_REWARD)) {
                showWorkReply();
            } else if (slotId == 17 && workOffer == null && VendorService.isTownPrincipal(player)
                    && !container.getItem(17).isEmpty()) {
                TownJournalMenu.open(player);
            }
            return;
        }
        if (slotId == 10) {
            if (TownMarketMod.procurementEnabled()) {
                ProcurementMenu.open(player, true);
                return;
            }
            VendorService.openMarketMode(player, VendorMenu.Mode.CONTRIBUTE);
            return;
        }
        if (slotId == 11) {
            if (TownMarketMod.procurementEnabled()) VendorService.openCounter(player, false);
            else VendorService.openMarketMode(player, VendorMenu.Mode.SHOP);
            return;
        }
        if (slotId == 12) {
            if (TownMarketMod.procurementEnabled()) VendorService.openCounter(player, true);
            else VendorService.openMarketMode(player, VendorMenu.Mode.SALVAGE);
            return;
        }
        if (slotId == 18 && workOffer != null && VendorService.isTownPrincipal(player)) {
            showWorkReply();
        } else if (slotId == 16 && VendorService.isTownPrincipal(player)) {
            List<String> chapter = TownChapterDialogue.talk(player, "vendor", "vendor");
            if (!chapter.isEmpty()) showStory(Items.WRITABLE_BOOK, TownChapterDialogue.TITLE, chapter.toArray(String[]::new));
        } else if (slotId == 17 && VendorService.isTownPrincipal(player)) {
            TownJournalMenu.open(player);
        } else if (slotId == 15 && VendorService.isTownPrincipal(player)) {
            TownVisits.discuss(player, "vendor", 0);
            showStory(Items.BOOK, "阿玖 · 镇务账册",
                    "“头一次开市，我拿错了秤砣。赔足了麦子，卖麦的人才肯再来。”",
                    "“北门熄灯那晚，玛拉先从旅店借油，唐砚替绕路的车夫记脚钱。东西是镇里用的，账也得由镇里认。”");
        } else if (slotId == 14 && MarketOutpostWorldgen.isCompact(player.level()) && VendorService.isTownPrincipal(player)) {
            List<String> lines = TownStory.advance(player, TownStory.VENDOR);
            String hint = TownStory.hint(player);
            if (lines.isEmpty() && hint == null) {
                return;
            }
            showStory(Items.LANTERN, "阿玖 · " + TownStory.TITLE,
                    lines.isEmpty() ? new String[]{hint} : lines.toArray(String[]::new));
        }
    }

    private void workOption(int slot, TownWorkPlan offer) {
        option(slot, Items.WRITABLE_BOOK, offer.title + " · " + offer.action,
                offer == TownWorkPlan.INTRO ? "入城第一单 · 当天可领报酬。" : "镇民委托 · 可在镇务手册追踪。");
    }

    private void showWorkReply() {
        if (!VendorService.isTownPrincipal(player)) return;
        var acted = workOffer;
        showStory(Items.WRITABLE_BOOK, acted.title,
                TownWorkOrders.act(player, "vendor", "vendor", acted).toArray(String[]::new));
        workOffer = TownWorkOrders.offer(player, "vendor");
        // Separate slots keep a repeated delivery click from claiming the reward on the next screen.
        if (workOffer == TownWorkPlan.FIRST_SUPPLY) workOption(22, workOffer);
        if (workOffer == TownWorkPlan.FIRST_REWARD) workOption(24, workOffer);
        if (acted == TownWorkPlan.FIRST_REWARD && workOffer == null) {
            option(17, Items.BOOK, "查看后续委托", "打开镇务手册。");
        }
        if (acted == TownWorkPlan.CLOSE) friendOption();
        container.setChanged();
        broadcastChanges();
    }

    private void friendOption() {
        if (SpecialFriend.active(player)) option(25, Items.WRITABLE_BOOK, "看看 Friend 的夜市账簿",
                "查看开放条件、供货委托与交货收据；已有记录不会重开。");
    }

    private void showStory(net.minecraft.world.item.Item icon, String title, String... lines) {
        for (int slot = 0; slot < 54; slot++) {
            container.setItem(slot, ItemStack.EMPTY);
        }
        container.setItem(4, named(icon, title, lines));
        option(10, Items.ARROW, "继续和阿玖交谈", "返回柜台。");
        container.setItem(53, named(Items.BARRIER, "结束对话", "离开柜台。"));
        workOffer = null;
        storyReply = true;
        container.setChanged();
        broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        clicked(id, 0, ContainerInput.PICKUP, player);
        return true;
    }

    private void option(
            int slot,
            net.minecraft.world.item.Item item,
            String name,
            String description
    ) {
        container.setItem(slot, named(item, name, description));
    }

    private static ItemStack named(
            net.minecraft.world.item.Item item,
            String name,
            String... lore
    ) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name)
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
        }
        stack.set(DataComponents.LORE, new ItemLore(lines));
        return stack;
    }

    @Override
    public boolean stillValid(Player player) {
        return player == this.player && !player.isRemoved() && VendorService.canTalk(this.player);
    }
}
