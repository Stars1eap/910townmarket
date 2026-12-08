package com.starsleap.townmarket;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.items.tools.powered.WirelessTerminalItem;
import appeng.me.helpers.PlayerSource;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Loaded only when AE2 is present. It reuses an existing linked AE2 wireless
 * terminal as the network gateway, so no second terminal or storage-bus setup
 * is required.
 */
public final class AeIntegration {
    private AeIntegration() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        CommandNode<CommandSourceStack> root = dispatcher.getRoot()
                .getChild("910")
                .getChild("townmarket");
        if (root == null) {
            return;
        }
        root.addChild(Commands.literal("ae")
                .then(Commands.literal("status").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    if (!TownMarketMod.requireMarketBook(player)) {
                        return 0;
                    }
                    TerminalContext terminal = findTerminal(player);
                    if (terminal == null) {
                        player.sendSystemMessage(Component.literal(
                                "未找到已链接且有电的 AE2 无线终端。"
                        ).withStyle(ChatFormatting.RED));
                    } else {
                        player.sendSystemMessage(Component.literal(
                                "AE 无线市场已连接，终端电量：" + Math.floor(terminal.energy)
                        ).withStyle(ChatFormatting.GREEN));
                    }
                    return 1;
                }))
                .then(Commands.literal("search")
                        .then(Commands.argument("query", StringArgumentType.greedyString())
                                .executes(context -> {
                                    search(
                                            context.getSource().getPlayerOrException(),
                                            StringArgumentType.getString(context, "query")
                                    );
                                    return 1;
                                })))
                .then(Commands.literal("sell")
                        .then(Commands.argument("item", StringArgumentType.word())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 1000000))
                                        .executes(context -> {
                                            sellItem(
                                                    context.getSource().getPlayerOrException(),
                                                    StringArgumentType.getString(context, "item"),
                                                    IntegerArgumentType.getInteger(context, "amount")
                                            );
                                            return 1;
                                        }))))
                .then(Commands.literal("buy")
                        .then(Commands.argument("item", StringArgumentType.string())
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 10000))
                                        .executes(context -> {
                                            buyItem(
                                                    context.getSource().getPlayerOrException(),
                                                    StringArgumentType.getString(context, "item"),
                                                    IntegerArgumentType.getInteger(context, "count")
                                            );
                                            return 1;
                                        }))))
                .build());
    }

    private static void search(ServerPlayer player, String query) {
        if (!TownMarketMod.requireMarketBook(player)) {
            return;
        }
        TerminalContext terminal = requireTerminal(player);
        if (terminal == null) {
            return;
        }
        String needle = query.toLowerCase(Locale.ROOT);
        List<StoredItem> matches = storedItems(player, terminal.storage).stream()
                .filter(item -> item.id.contains(needle) || item.name.contains(needle))
                .sorted(Comparator.comparing(item -> item.id))
                .toList();

        player.sendSystemMessage(Component.literal("AE 库存搜索结果：" + matches.size())
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        int shown = Math.min(matches.size(), 30);
        for (int index = 0; index < shown; index++) {
            StoredItem item = matches.get(index);
            double unit = TownMarketMod.sellValue(
                    player,
                    TownMarketMod.marketState(player),
                    item.id,
                    item.key.getReadOnlyStack().getMaxStackSize(),
                    1
            );
            player.sendSystemMessage(Component.literal(
                    "• " + item.name + " [" + item.id + "] ×" + item.amount
                            + " · 单价 " + TownMarketMod.formatMoney(unit)
                            + " · /910 townmarket ae sell " + item.id + " " + item.amount
            ).withStyle(ChatFormatting.WHITE));
        }
    }

    public static boolean sellItem(ServerPlayer player, String rawItemId, int amount) {
        if (!TownMarketMod.requireMarketBook(player)) {
            return false;
        }
        TerminalContext terminal = requireTerminal(player);
        if (terminal == null) {
            return false;
        }
        Identifier id = Identifier.tryParse(rawItemId);
        if (id == null || !TownMarketMod.canSellItem(player, id.toString())) {
            player.sendSystemMessage(Component.literal("该物品不能通过当前渠道交易。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == Items.AIR) return false;
        ItemStack prototype = item.getDefaultInstance();
        AEItemKey key = AEItemKey.of(prototype);
        if (key == null) return false;
        var source = new PlayerSource(player);

        TownMarketMod.rollDay(player);
        long requested = amount;
        requested = Math.min(
                requested,
                TownMarketMod.remainingDailySellLimit(player, id.toString())
        );
        if (requested <= 0) {
            player.sendSystemMessage(Component.literal("该物品今日团队出售额度已用完。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        long available = terminal.storage.extract(key, requested, Actionable.SIMULATE, source);
        if (available <= 0) {
            player.sendSystemMessage(Component.literal("AE 没有该物品的标准组件版本；改名、附魔及其他版本未被取出。"));
            return false;
        }
        long extracted = terminal.storage.extract(key, Math.min(available, requested), Actionable.MODULATE, source);
        if (extracted <= 0) {
            player.sendSystemMessage(Component.literal("AE 网络未能取出物品，请检查网络连接。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        double value = TownMarketMod.sellValue(
                player,
                TownMarketMod.marketState(player),
                id.toString(),
                prototype.getMaxStackSize(),
                (int) extracted
        );
        double balance = TownMarketMod.sellAeItems(
                player, id.toString(), (int) extracted, value
        );
        if (!TownMarketMod.economyConfig().freeAePower) {
            terminal.terminal.usePower(player, Math.max(10.0, extracted / 32.0), terminal.stack);
        }
        player.sendSystemMessage(Component.literal(
                "已从 AE 出售 " + prototype.getHoverName().getString() + " ×" + extracted
                        + "，获得 " + TownMarketMod.formatMoney(value)
                        + "，共享余额 " + TownMarketMod.formatMoney(balance)
        ).withStyle(ChatFormatting.GREEN));
        return true;
    }

    public static boolean buyItem(ServerPlayer player, String rawItemId, int count) {
        if (!TownMarketMod.requireMarketBook(player)) {
            return false;
        }
        TerminalContext terminal = requireTerminal(player);
        if (terminal == null) {
            return false;
        }
        Identifier id = Identifier.tryParse(rawItemId);
        if (id == null || !TownMarketMod.canBuyItem(player, id.toString())) {
            player.sendSystemMessage(Component.literal("该物品不能通过当前渠道购买。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == Items.AIR) {
            player.sendSystemMessage(Component.literal("找不到物品：" + rawItemId)
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        TownMarketMod.rollDay(player);
        var market = TownMarketMod.marketState(player);
        ItemStack prototype = item.getDefaultInstance();
        int requested = (int) Math.min(
                count,
                TownMarketMod.remainingDailyBuyLimit(player, id.toString())
        );
        if (requested <= 0) {
            player.sendSystemMessage(Component.literal("该商品今日团队购买额度已用完。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        String itemId = id.toString();
        AEItemKey key = AEItemKey.of(prototype);
        if (key == null) {
            player.sendSystemMessage(Component.literal("无法生成 AE 物品键。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        var source = new PlayerSource(player);
        requested = (int) Math.min(requested, terminal.storage.insert(key, requested, Actionable.SIMULATE, source));
        if (requested <= 0) {
            player.sendSystemMessage(Component.literal("AE 网络已满，本次可接收 0，未扣款。").withStyle(ChatFormatting.RED));
            return false;
        }
        boolean preview = TownMarketMod.procurementEnabled();
        double unitCost = TownMarketMod.buyCost(player, itemId, prototype.getMaxStackSize(), 1);
        double fullCost = preview ? unitCost * requested
                : TownMarketMod.buyCost(player, itemId, prototype.getMaxStackSize(), requested);
        long previous = market.balanceCents();
        if (!market.spendBalance(fullCost)) {
            player.sendSystemMessage(Component.literal(
                    "共享余额不足：需要 " + TownMarketMod.formatMoney(fullCost)
                            + "，当前 " + TownMarketMod.formatMoney(market.balance)
            ).withStyle(ChatFormatting.RED));
            return false;
        }

        long inserted = terminal.storage.insert(
                key,
                requested,
                Actionable.MODULATE,
                source
        );
        if (inserted <= 0) {
            market.setBalanceCents(previous);
            player.sendSystemMessage(Component.literal("AE 网络存储空间不足。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        double cost = preview ? unitCost * inserted
                : TownMarketMod.buyCost(player, itemId, prototype.getMaxStackSize(), (int) inserted);
        if (inserted != requested) {
            market.setBalanceCents(previous);
            market.spendBalance(cost);
        }
        market.recordPurchase(itemId, (int) inserted, preview);
        TownMarketMod.saveMarket();
        if (!TownMarketMod.economyConfig().freeAePower) {
            terminal.terminal.usePower(player, Math.max(10.0, inserted / 16.0), terminal.stack);
        }
        TownMarketMod.awardExternal(player, "first_order");
        player.sendSystemMessage(Component.literal(
                "已从市场购买 " + prototype.getHoverName().getString()
                        + " ×" + inserted + " 并直接送入 AE，花费 "
                        + TownMarketMod.formatMoney(cost) + "。"
        ).withStyle(ChatFormatting.GREEN));
        return true;
    }

    public static boolean hasTerminal(ServerPlayer player) {
        return findTerminal(player) != null;
    }

    private static TerminalContext requireTerminal(ServerPlayer player) {
        TerminalContext terminal = findTerminal(player);
        if (terminal == null) {
            player.sendSystemMessage(Component.literal(
                    "请携带已绑定 Wireless Access Point 且有电的 AE2 无线终端。"
            ).withStyle(ChatFormatting.RED));
        }
        return terminal;
    }

    private static TerminalContext findTerminal(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!(stack.getItem() instanceof WirelessTerminalItem terminal)) {
                continue;
            }
            IGrid grid = terminal.getLinkedGrid(stack, player.level(), null);
            double energy = terminal.getAECurrentPower(stack);
            boolean freePower = TownMarketMod.economyConfig().freeAePower;
            if (grid == null || (!freePower && energy <= 0.0)) {
                continue;
            }
            if (!freePower && grid.getEnergyService() != null
                    && !grid.getEnergyService().isNetworkPowered()) {
                continue;
            }
            return new TerminalContext(
                    stack,
                    terminal,
                    grid,
                    grid.getStorageService().getInventory(),
                    energy
            );
        }
        return null;
    }

    private static List<StoredItem> storedItems(ServerPlayer player, MEStorage storage) {
        List<StoredItem> result = new ArrayList<>();
        for (var entry : storage.getAvailableStacks()) {
            if (!(entry.getKey() instanceof AEItemKey key) || entry.getLongValue() <= 0) {
                continue;
            }
            String id = key.getId().toString();
            if (!key.matches(key.getItem().getDefaultInstance()) || !TownMarketMod.canSellItem(player, id)) {
                continue;
            }
            result.add(new StoredItem(
                    key,
                    id,
                    key.getDisplayName().getString().toLowerCase(Locale.ROOT),
                    entry.getLongValue()
            ));
        }
        return result;
    }

    private record TerminalContext(
            ItemStack stack,
            WirelessTerminalItem terminal,
            IGrid grid,
            MEStorage storage,
            double energy
    ) {
    }

    private record StoredItem(
            AEItemKey key,
            String id,
            String name,
            long amount
    ) {
    }
}
