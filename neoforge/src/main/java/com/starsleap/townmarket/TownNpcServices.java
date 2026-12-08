package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class TownNpcServices {
    private TownNpcServices() {
    }

    static String title(String role) {
        var profile = ServerStoryResidents.forRole(role);
        if (profile != null) return profile.name() + " · " + profile.duty();
        return switch (role) {
            case "blacksmith" -> "铁匠";
            case "innkeeper" -> "酒馆老板娘";
            case "quartermaster" -> "仓库总管";
            case "priest" -> "司祭";
            case "captain" -> "卫兵队长";
            case "steward" -> "市政管家";
            case "baker" -> "面包师";
            case "gardener" -> "园丁";
            case "airship" -> "飞艇管理员";
            case "gatekeeper" -> "城门值守";
            case "clerk" -> "市政书记";
            case "guildmaster" -> "公会会长";
            case "fisher" -> "渔夫";
            case "bridgekeeper" -> "木作师";
            case "lamplighter" -> "灯匠";
            case "tavern_drinker" -> "酒馆旅客";
            default -> "特殊居民";
        };
    }

    static String optionLabel(String role) {
        if (ServerStoryResidents.forRole(role) != null) return "查看服务器专属手册";
        return switch (role) {
            case "blacksmith" -> "整理随身装备";
            case "innkeeper" -> "在旅店休息";
            case "quartermaster" -> "查看补给委托";
            case "priest" -> "接受静心祝福";
            case "captain" -> "询问城防情况";
            case "steward" -> "查看城镇概览";
            case "baker" -> "领取今日面包";
            case "gardener" -> "交换花种";
            case "airship" -> "询问飞艇";
            case "gatekeeper" -> "问问怎样走到集市";
            case "clerk" -> "查阅城镇手册";
            case "guildmaster" -> "打开委托板";
            case "fisher" -> "加工鲜鱼";
            case "bridgekeeper", "lamplighter" -> "看看工地布告";
            default -> "聊聊这座城";
        };
    }

    static String description(String role) {
        return switch (role) {
            case "gardener" -> "用 4 粒普通小麦种子换 1 粒火把花种子。";
            case "fisher" -> "用 2 条普通生鳕鱼换 2 条熟鳕鱼。";
            case "blacksmith" -> "每日一次，修复主手已磨损装备，最多恢复 120 点耐久。";
            case "innkeeper" -> "每日一次，恢复生命和饱食度。";
            case "priest" -> "每日一次，净化中毒、虚弱或缓慢。";
            case "baker" -> "每日可领取 3 块面包。";
            default -> "查看此岗位的服务和镇务信息。";
        };
    }

    static int journalPage(String role) {
        if (ServerStoryResidents.forRole(role) != null) return 18;
        return switch (role) {
            case "quartermaster", "guildmaster" -> 11;
            case "clerk" -> 13;
            case "bridgekeeper", "lamplighter" -> 15;
            default -> -1;
        };
    }

    static String use(ServerPlayer player, String role) {
        boolean daily = switch (role) {
            case "blacksmith", "innkeeper", "priest", "baker" -> true;
            default -> false;
        };
        String key = player.getUUID() + "|" + role;
        long day = player.level().getGameTime() / 24000L;
        Long used = TownMarketMod.teamStore().npcServiceDays.get(key);
        if (daily && used != null && used == day) return "今天已经使用过这项服务，明天再来。";
        String result;
        switch (role) {
            case "blacksmith" -> {
                ItemStack held = player.getMainHandItem();
                if (!held.isDamageableItem() || held.getDamageValue() <= 0) return "主手没有磨损装备，没有扣除今日次数。";
                int restored = Math.min(120, held.getDamageValue());
                held.setDamageValue(held.getDamageValue() - restored);
                result = "赫尔曼替你恢复了 " + restored + " 点耐久。";
            }
            case "innkeeper" -> {
                if (player.getHealth() >= player.getMaxHealth() && player.getFoodData().getFoodLevel() >= 20)
                    return "你已经吃饱，也没有受伤。没有扣除今日次数。";
                player.setHealth(player.getMaxHealth());
                player.getFoodData().setFoodLevel(20);
                result = "玛拉备了热饭和座位。你的生命和饱食度恢复了。";
            }
            case "priest" -> {
                var removed = new java.util.ArrayList<String>();
                if (player.removeEffect(MobEffects.POISON)) removed.add("中毒");
                if (player.removeEffect(MobEffects.WEAKNESS)) removed.add("虚弱");
                if (player.removeEffect(MobEffects.SLOWNESS)) removed.add("缓慢");
                if (removed.isEmpty()) return "你没有需要净化的效果，没有扣除今日次数。";
                result = "司祭替你净化了：" + String.join("、", removed) + "。";
            }
            case "baker" -> {
                give(player, new ItemStack(Items.BREAD, 3));
                result = "面包师交给你 3 块面包。";
            }
            case "gardener" -> {
                return exchange(player, Items.WHEAT_SEEDS, 4, Items.TORCHFLOWER_SEEDS, 1,
                        "还需要 4 粒普通小麦种子。", "园丁把 1 粒火把花种子交给你了。");
            }
            case "fisher" -> {
                return exchange(player, Items.COD, 2, Items.COOKED_COD, 2,
                        "鱼架还空着，带 2 条普通生鳕鱼来吧。", "沈潮替你把 2 条鳕鱼烤熟了。");
            }
            case "steward" -> {
                MarketState market = TownMarketMod.marketState(player);
                return "队伍：" + market.name + " · 余额 " + String.format(java.util.Locale.ROOT, "%.2f", market.balance)
                        + "。中央负责道路、城防和照明，城郊田带由属地管事照料。";
            }
            case "gatekeeper" -> {
                return "沿主街进城，跟着市集和交易厅的路牌走。接待在 " + TownStory.destination(player, "vendor") + "。";
            }
            case "captain" -> {
                return "南北门有固定岗，墙顶由弓手巡查，主街和联络路由地面巡逻队照看。";
            }
            case "airship" -> { return "目前没有开放的地面登船点，也没有载客航线。"; }
            default -> { return "居民和你聊了几句镇上的事。"; }
        }
        if (daily) {
            TownMarketMod.teamStore().npcServiceDays.put(key, day);
            TownMarketMod.saveTeamData();
        }
        return result;
    }

    private static String exchange(ServerPlayer player, Item payment, int cost, Item reward, int count,
                                   String missing, String success) {
        var inventory = player.getInventory();
        int available = 0;
        for (int slot = 0; slot < 36; slot++) {
            var stack = inventory.getItem(slot);
            if (stack.is(payment) && !stack.has(DataComponents.CUSTOM_NAME)) available += stack.getCount();
        }
        if (available < cost) return missing;
        int remaining = cost;
        for (int slot = 0; slot < 36 && remaining > 0; slot++) {
            var stack = inventory.getItem(slot);
            if (!stack.is(payment) || stack.has(DataComponents.CUSTOM_NAME)) continue;
            int amount = Math.min(remaining, stack.getCount());
            inventory.removeItem(slot, amount);
            remaining -= amount;
        }
        give(player, new ItemStack(reward, count));
        return success;
    }

    static void message(ServerPlayer player, String role, String message) {
        player.sendSystemMessage(Component.literal(
                "[" + title(role) + "] " + message
        ).withStyle(ChatFormatting.AQUA));
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        player.getInventory().add(stack);
        if (!stack.isEmpty()) {
            player.drop(stack, false, Prediction.SERVER_ONLY);
        }
    }
}
