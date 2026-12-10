package com.starsleap.townmarket;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

public final class VendorService {
    private static final Map<String, VendorSession> SESSIONS = new HashMap<>();
    private static final Map<String, PreparedDonation> PREPARED = new HashMap<>();
    private static final Map<String, PreparedPurchase> PREPARED_PURCHASES = new HashMap<>();

    private VendorService() {
    }

    static void reset() {
        SESSIONS.clear();
        PREPARED.clear();
        PREPARED_PURCHASES.clear();
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        CommandNode<CommandSourceStack> root = dispatcher.getRoot()
                .getChild("910")
                .getChild("townmarket");
        if (root == null) {
            return;
        }
        root.addChild(Commands.literal("vendor")
                .then(Commands.literal("dialogue").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    if (validSession(player) != null) {
                        VendorDialogueMenu.open(player);
                        return 1;
                    }
                    return 0;
                }))
                .then(Commands.literal("prepare")
                        .then(Commands.argument("slot", IntegerArgumentType.integer(0, 35))
                                .executes(context -> prepare(
                                        context.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(context, "slot")
                                ) ? 1 : 0)))
                .then(Commands.literal("confirm")
                        .then(Commands.argument("slot", IntegerArgumentType.integer(0, 35))
                                .then(Commands.argument(
                                        "count",
                                        IntegerArgumentType.integer(1, 256)
                                ).executes(context -> confirm(
                                        context.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(context, "slot"),
                                        IntegerArgumentType.getInteger(context, "count")
                                ) ? 1 : 0))))
                .then(Commands.literal("buy-prepare")
                        .then(Commands.argument(
                                "index",
                                IntegerArgumentType.integer(0, VendorShop.size() - 1)
                        ).executes(context -> preparePurchase(
                                context.getSource().getPlayerOrException(),
                                IntegerArgumentType.getInteger(context, "index")
                        ) ? 1 : 0)))
                .then(Commands.literal("buy-confirm")
                        .then(Commands.argument(
                                "index",
                                IntegerArgumentType.integer(0, VendorShop.size() - 1)
                        ).then(Commands.argument(
                                "count",
                                IntegerArgumentType.integer(1, 64)
                        ).executes(context -> confirmPurchase(
                                context.getSource().getPlayerOrException(),
                                IntegerArgumentType.getInteger(context, "index"),
                                IntegerArgumentType.getInteger(context, "count")
                        ) ? 1 : 0))))
                .build());
    }

    static void open(ServerPlayer player, Entity merchant) {
        if (needsRegistration(player, merchant) && !TownVisits.requireRegistration(player)) return;
        if (merchant instanceof MarketVendor vendor && vendor.isTownPrincipal() && merchant.isAlive()
                && merchant.level() == player.level()
                && player.distanceToSqr(merchant) <= 36) {
            TownVisits.meet(player, "vendor");
        }
        String playerId = player.getUUID().toString();
        SESSIONS.put(
                playerId,
                new VendorSession(
                        merchant.blockPosition().immutable(),
                        merchant,
                        player.level().dimension().identifier().toString(),
                        null
                )
        );
        PREPARED.remove(playerId);
        PREPARED_PURCHASES.remove(playerId);
        VendorDialogueMenu.open(player);
    }

    static boolean isTownPrincipal(ServerPlayer player) {
        VendorSession session = validSession(player);
        return session != null && session.merchant() instanceof MarketVendor vendor && vendor.isTownPrincipal();
    }

    static void openMarketMode(ServerPlayer player, VendorMenu.Mode mode) {
        VendorSession session = validSession(player);
        if (session == null) {
            return;
        }
        SESSIONS.put(
                player.getUUID().toString(),
                new VendorSession(session.pos(), session.merchant(), session.dimension(), mode)
        );
        VendorMenu.open(player, mode);
    }

    private static boolean prepare(ServerPlayer player, int slot) {
        VendorSession session = validSession(player);
        if (session == null) {
            return false;
        }
        if (session.mode() == VendorMenu.Mode.CONTRIBUTE
                && TownMarketMod.vendorRewarded(player)) {
            player.sendSystemMessage(Component.literal(
                    "你已经从黑市掮客处领取过终端，不再需要继续贡献。"
            ).withStyle(ChatFormatting.YELLOW));
            return false;
        }
        ItemStack stack = player.getInventory().getItem(slot);
        Identifier id = stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
        boolean accepted = id != null && (session.mode() == VendorMenu.Mode.CONTRIBUTE
                ? TownMarketMod.isVendorDonatable(id.toString())
                : MarketPolicy.isSellable(id.toString())
                && !TownMarketMod.isVendorDonatable(id.toString()));
        if (!accepted) {
            player.sendSystemMessage(Component.literal(
                    session.mode() == VendorMenu.Mode.SALVAGE
                            ? "普通回收不接收这个物品。"
                            : "菜市场贡献只收钻石、绿宝石、下界合金等高价值物资。"
            )
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        PREPARED.put(
                player.getUUID().toString(),
                new PreparedDonation(id.toString(), slot, stack.getCount())
        );
        return true;
    }

    private static boolean preparePurchase(ServerPlayer player, int index) {
        if (validSession(player) == null) {
            return false;
        }
        String itemId = VendorShop.id(player, index);
        if (itemId.isBlank() || !TownMarketMod.canBuyItem(player, itemId)) {
            player.sendSystemMessage(Component.literal("这个货架商品当前不能购买。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        TownMarketMod.rollDay(player);
        int maximum = (int) Math.min(
                64,
                TownMarketMod.remainingDailyBuyLimit(player, itemId)
        );
        if (maximum <= 0) {
            player.sendSystemMessage(Component.literal("该商品今日购买额度已用完。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        PREPARED_PURCHASES.put(
                player.getUUID().toString(),
                new PreparedPurchase(index, maximum)
        );
        return true;
    }

    private static boolean confirmPurchase(ServerPlayer player, int index, int count) {
        String playerId = player.getUUID().toString();
        VendorSession session = validSession(player);
        PreparedPurchase prepared = PREPARED_PURCHASES.remove(playerId);
        if (session == null || prepared == null || prepared.index != index
                || count < 1 || count > prepared.maxCount) {
            player.sendSystemMessage(Component.literal(
                    "黑市购买确认已失效，请重新选择商品和数量。"
            ).withStyle(ChatFormatting.RED));
            return false;
        }
        String itemId = VendorShop.id(player, index);
        if (itemId.isBlank() || !TownMarketMod.canBuyItem(player, itemId)) {
            return false;
        }
        TownMarketMod.rollDay(player);
        long remaining = TownMarketMod.remainingDailyBuyLimit(player, itemId);
        if (count > remaining) {
            player.sendSystemMessage(Component.literal("该商品今日购买额度不足。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        ItemStack prototype = VendorShop.stack(player, index);
        double cost = TownMarketMod.buyCost(
                player,
                itemId,
                prototype.getMaxStackSize(),
                count
        );
        MarketState market = TownMarketMod.marketState(player);
        if (!market.spendBalance(cost)) {
            player.sendSystemMessage(Component.literal(
                    "团队余额不足：需要 " + money(cost)
                            + "，当前 " + money(market.balance)
            ).withStyle(ChatFormatting.RED));
            return false;
        }

        market.recordPurchase(itemId, count);
        int remainingToGive = count;
        while (remainingToGive > 0) {
            int amount = Math.min(remainingToGive, prototype.getMaxStackSize());
            ItemStack stack = prototype.copyWithCount(amount);
            player.getInventory().add(stack);
            if (!stack.isEmpty()) {
                player.drop(stack, false, Prediction.SERVER_ONLY);
            }
            remainingToGive -= amount;
        }
        TownMarketMod.saveTeamData();
        player.sendSystemMessage(Component.literal(
                "已从黑市购买 " + prototype.getHoverName().getString()
                        + " ×" + count + "，花费 " + money(cost)
        ).withStyle(ChatFormatting.GREEN));
        player.closeContainer();
        TownMarketMod.runNextTick(player, () -> {
            VendorSession current = validSession(player);
            if (current != null) {
                VendorMenu.open(player, VendorMenu.Mode.SHOP);
            }
        });
        return true;
    }

    private static boolean confirm(ServerPlayer player, int slot, int count) {
        String playerId = player.getUUID().toString();
        VendorSession session = validSession(player);
        PreparedDonation prepared = PREPARED.remove(playerId);
        ItemStack stack = player.getInventory().getItem(slot);
        Identifier id = stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (session == null || prepared == null || prepared.slot != slot || id == null
                || !prepared.itemId.equals(id.toString()) || count < 1
                || count > Math.min(prepared.maxCount, stack.getCount())) {
            player.sendSystemMessage(Component.literal(
                    "黑市估价已失效，请重新选择物品和数量。"
            ).withStyle(ChatFormatting.RED));
            return false;
        }
        boolean accepted = session.mode() == VendorMenu.Mode.CONTRIBUTE
                ? TownMarketMod.isVendorDonatable(id.toString())
                : MarketPolicy.isSellable(id.toString())
                && !TownMarketMod.isVendorDonatable(id.toString());
        if (!accepted) {
            return false;
        }

        double value = PreparedFoodRecipes.sellValue(
                player,
                TownMarketMod.marketState(player),
                id.toString(),
                stack.getMaxStackSize(),
                count
        );
        TeamStore store = TownMarketMod.teamStore();
        stack.shrink(count);
        if (stack.isEmpty()) {
            player.getInventory().setItem(slot, ItemStack.EMPTY);
        }
        MarketState market = TownMarketMod.marketState(player);
        market.recordSale(id.toString(), count);
        VendorMenu.Mode reopenMode;
        if (session.mode() == VendorMenu.Mode.SALVAGE) {
            double currentProgress = TownMarketMod.vendorProgress(player);
            double payout = roundTwo(
                    value * VendorReputation.salvageMultiplier(currentProgress)
            );
            market.addBalance(payout);
            reopenMode = VendorMenu.Mode.SALVAGE;
            player.sendSystemMessage(Component.literal(
                    "普通回收 " + stackName(id.toString()) + " ×" + count
                            + "，获得团队余额 " + money(payout)
                            + "。本次不增加菜市场贡献。"
            ).withStyle(ChatFormatting.YELLOW));
        } else {
            double currentProgress = TownMarketMod.vendorProgress(player);
            boolean alreadyRewarded = TownMarketMod.vendorRewarded(player);
            double gain = VendorReputation.contributionGain(value, count);
            VendorContribution.Result result = VendorContribution.apply(
                    currentProgress,
                    gain,
                    alreadyRewarded
            );
            store.vendorContributions.put(playerId, result.progress());
            reopenMode = VendorMenu.Mode.CONTRIBUTE;
            player.sendSystemMessage(Component.literal(
                    "菜市场收下 " + stackName(id.toString()) + " ×" + count
                            + "，贡献 +" + money(gain) + "。当前进度："
                            + money(result.progress()) + " / 100"
            ).withStyle(ChatFormatting.GOLD));

            if (result.reward()) {
                store.vendorRewardedPlayers.add(playerId);
                TownMarketMod.grantMarketBook(player);
                player.sendSystemMessage(Component.literal(
                        "阿玖认可了你的长期往来，赠送并授权了 910菜市场终端。"
                ).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            }
        }
        TownMarketMod.saveTeamData();

        player.closeContainer();
        TownMarketMod.runNextTick(player, () -> {
            VendorSession current = validSession(player);
            if (current != null) {
                VendorMenu.open(player, reopenMode);
            }
        });
        return true;
    }

    private static boolean needsRegistration(ServerPlayer player, Entity merchant) {
        return merchant instanceof MarketVendor vendor && vendor.isTownPrincipal()
                || merchant != null && TownDefense.withinTown(player.level(), merchant.blockPosition());
    }

    private static VendorSession validSession(ServerPlayer player) {
        if (TownMarketMod.procurementEnabled()) {
            player.sendSystemMessage(Component.literal("请在阿玖柜台查看采购公函和补给委托。")
                    .withStyle(ChatFormatting.YELLOW));
            return null;
        }
        VendorSession session = SESSIONS.get(player.getUUID().toString());
        if (session == null) {
            player.sendSystemMessage(Component.literal(
                    "请先右键黑市掮客打开估价界面。"
            ).withStyle(ChatFormatting.RED));
            return null;
        }
        if (needsRegistration(player, session.merchant()) && !TownVisits.requireRegistration(player)) return null;
        String dimension = player.level().dimension().identifier().toString();
        if (!session.dimension.equals(dimension)
                || player.blockPosition().distSqr(session.pos) > 144.0) {
            player.sendSystemMessage(Component.literal(
                    "你已经离开黑市小摊，请靠近掮客后重新打开界面。"
            ).withStyle(ChatFormatting.RED));
            SESSIONS.remove(player.getUUID().toString());
            PREPARED.remove(player.getUUID().toString());
            return null;
        }
        return session;
    }

    static void openCounter(ServerPlayer player, boolean sellMode) {
        VendorSession session = SESSIONS.get(player.getUUID().toString());
        if (session != null) {
            MarketMenu.openCounter(player, new TownCounter(session.merchant(), TownCounter.CENTRAL), sellMode);
        }
    }

    static boolean canTalk(ServerPlayer player) {
        VendorSession session = SESSIONS.get(player.getUUID().toString());
        return session != null && session.dimension().equals(player.level().dimension().identifier().toString())
                && player.blockPosition().distSqr(session.pos()) <= 144;
    }

    private static String stackName(String itemId) {
        Identifier id = Identifier.tryParse(itemId);
        return id == null
                ? itemId
                : BuiltInRegistries.ITEM.getValue(id).getDefaultInstance().getHoverName().getString();
    }

    private static String money(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    private static double roundTwo(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private record VendorSession(BlockPos pos, Entity merchant, String dimension, VendorMenu.Mode mode) {
    }

    private record PreparedDonation(String itemId, int slot, int maxCount) {
    }

    private record PreparedPurchase(int index, int maxCount) {
    }
}
