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
        for (int slot = 0; slot < 54; slot++) {
            container.setItem(slot, ItemStack.EMPTY);
        }
        double progress = TownMarketMod.vendorProgress(player);
        String greeting = TownMarketMod.vendorRewarded(player)
                ? "“又见面了。货、消息，还是麻烦？”"
                : progress > 0.0
                ? "“上次带来的东西不错。今晚还准备了什么？”"
                : "“夜雾刚好。说吧，你到 910 菜市街来做什么？”";
        String relationship = switch (VendorReputation.tier(progress)) {
            case 3 -> "“内圈客人。今晚的价和货，都会给你留面子。”";
            case 2 -> "“常客了。普通杂货我也愿意多收一些。”";
            case 1 -> "“熟客。别再拿一车废木头来试探我。”";
            default -> "“陌生脸。高价值货算贡献，普通货只能低价回收。”";
        };
        container.setItem(4, named(
                Items.POLISHED_DEEPSLATE,
                "阿玖 · 910 菜市街掮客",
                "帽檐压得很低，阿玖隔着柜台注视着你。",
                greeting,
                relationship,
                "“20、60、90，是三道门槛。关系越深，货越好，回收价也越高。”"
        ));
        option(10, Items.DIAMOND, "我来交高价值货", "增加菜市场贡献。");
        option(11, Items.EMERALD, "我想进货", "查看今日随机货架。");
        option(12, Items.CHEST, "处理普通杂物", "低价回收木材、矿锭和农产品。");
        option(13, Items.COMPASS, "我只是路过", "结束交谈，不进行交易。");
        if (MarketOutpostWorldgen.isCompact(player.level())) {
            String story = TownStory.option(player, TownStory.VENDOR);
            String hint = TownStory.hint(player);
            if (story != null) {
                option(14, Items.LANTERN, story, TownStory.TITLE);
            } else if (hint != null) {
                option(14, Items.BOOK, "问问北门旧灯的事", hint);
            }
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
        if (storyReply) {
            if (slotId == 10) {
                rebuild();
            }
            return;
        }
        if (slotId == 10) {
            VendorService.openMarketMode(player, VendorMenu.Mode.CONTRIBUTE);
            return;
        }
        if (slotId == 11) {
            VendorService.openMarketMode(player, VendorMenu.Mode.SHOP);
            return;
        }
        if (slotId == 12) {
            VendorService.openMarketMode(player, VendorMenu.Mode.SALVAGE);
            return;
        }
        if (slotId == 14 && MarketOutpostWorldgen.isCompact(player.level()) && VendorService.canTalk(player)) {
            List<String> lines = TownStory.advance(player, TownStory.VENDOR);
            String hint = TownStory.hint(player);
            if (lines.isEmpty() && hint == null) {
                return;
            }
            for (int slot = 0; slot < 54; slot++) {
                container.setItem(slot, ItemStack.EMPTY);
            }
            container.setItem(4, named(Items.LANTERN, "阿玖 · " + TownStory.TITLE,
                    lines.isEmpty() ? new String[]{hint} : lines.toArray(String[]::new)));
            option(10, Items.ARROW, "继续和阿玖交谈", "返回柜台。");
            container.setItem(53, named(Items.BARRIER, "结束对话", "离开柜台。"));
            storyReply = true;
            container.setChanged();
            broadcastChanges();
        }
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
