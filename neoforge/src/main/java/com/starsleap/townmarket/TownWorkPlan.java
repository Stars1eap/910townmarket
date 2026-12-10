package com.starsleap.townmarket;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Personal civic work orders. State lives alongside, but not inside, legacy errands. */
enum TownWorkPlan {
    INTRO("vendor", "ledger", "开市账本", "接第一单", 0),
    FIRST_SUPPLY("vendor", "ledger", "开市账本", "交付 4 个圆石", 4),
    FIRST_REWARD("vendor", "ledger", "开市账本", "领取首单报酬 · 1 个绿宝石", 0),
    INN_START("innkeeper", "inn", "旅店备餐", "和玛拉谈备餐", 0),
    INN_SUPPLY("innkeeper", "inn", "旅店备餐", "交付 6 个小麦", 6),
    INN_REVIEW("innkeeper", "inn", "旅店备餐", "回访 · 清早的热面包", 0),
    SMITH_START("blacksmith", "lamp", "城门修灯", "问铁匠哪里缺灯", 0),
    SMITH_SUPPLY("blacksmith", "lamp", "城门修灯", "交付 3 个铁锭", 3),
    PATROL_REVIEW("town_patrol", "lamp", "城门修灯", "请巡逻队验收", 0),
    CLOSE("vendor", "ledger", "开市账本", "向阿玖报完工", 0);

    final String role;
    final String route;
    final String title;
    final String action;
    private final int count;

    TownWorkPlan(String role, String route, String title, String action, int count) {
        this.role = role;
        this.route = route;
        this.title = title;
        this.action = action;
        this.count = count;
    }

    int count() { return count; }

    static TownWorkPlan step(Map<String, String> state, UUID player, String role, long day) {
        String ledger = stage(state, player, "ledger");
        String inn = stage(state, player, "inn");
        String lamp = stage(state, player, "lamp");
        if (ledger.isEmpty()) return INTRO.role.equals(role) ? INTRO : null;
        if (ledger.equals("first:accepted")) return INTRO.role.equals(role) ? FIRST_SUPPLY : null;
        if (ledger.equals("first:delivered")) return INTRO.role.equals(role) ? FIRST_REWARD : null;
        if (!ledger.equals("open")) return null;
        return switch (role) {
            case "vendor" -> inn.equals("done") && lamp.equals("done") ? CLOSE : null;
            case "innkeeper" -> switch (inn) {
                case "" -> INN_START;
                case "accepted" -> INN_SUPPLY;
                default -> servedOn(inn) < day && inn.startsWith("served:") ? INN_REVIEW : null;
            };
            case "blacksmith" -> switch (lamp) {
                case "" -> SMITH_START;
                case "accepted" -> SMITH_SUPPLY;
                default -> null;
            };
            case "town_patrol" -> lamp.equals("prepared") ? PATROL_REVIEW : null;
            default -> null;
        };
    }

    boolean commit(Map<String, String> state, UUID player, long day, BooleanSupplier save) {
        if (step(state, player, role, day) != this) return false;
        String key = key(player, route);
        String previous = state.put(key, switch (this) {
            case INTRO -> "first:accepted";
            case FIRST_SUPPLY -> "first:delivered";
            case FIRST_REWARD -> "open";
            case INN_START, SMITH_START -> "accepted";
            case INN_SUPPLY -> "served:" + day;
            case SMITH_SUPPLY -> "prepared";
            case INN_REVIEW, PATROL_REVIEW, CLOSE -> "done";
        });
        if (save.getAsBoolean()) return true;
        if (previous == null) state.remove(key);
        else state.put(key, previous);
        return false;
    }

    static List<String> journal(Map<String, String> state, UUID player, long day) {
        String ledger = stage(state, player, "ledger");
        String inn = stage(state, player, "inn");
        String lamp = stage(state, player, "lamp");
        if (ledger.isEmpty()) return List.of("先在城门登记，再去中央市政厅找阿玖领取开市账本。");
        if (ledger.equals("first:accepted")) return List.of("阿玖 · 带 4 个圆石到中央市政厅（只收普通材料）。", "当日可结算，无需终端或 Friend。");
        if (ledger.equals("first:delivered")) return List.of("阿玖 · 回中央市政厅领取 1 个绿宝石。", "领取后接续旅店备餐、城门修灯。");
        if (ledger.equals("done")) return List.of("阿玖 · 开市账本已合上", "玛拉 · 旅店已开灶", "巡逻队 · 城门灯具已验收");
        String meal = switch (inn) {
            case "" -> "去旅店问玛拉准备什么。";
            case "accepted" -> "带 6 个小麦交给旅店玛拉。";
            case "done" -> "已回访，旅店已开灶。";
            default -> servedOn(inn) < day ? "现在可回旅店找玛拉。" : "已送达；下个游戏日回旅店找玛拉。";
        };
        String lights = switch (lamp) {
            case "" -> "去铁匠铺问赫尔曼哪里缺灯。";
            case "accepted" -> "带 3 个铁锭交给赫尔曼。";
            case "prepared" -> "去南北门或主街，找任意一队巡逻队验收。";
            default -> "巡逻队已验收。";
        };
        return List.of("旅店备餐 · " + meal, "城门修灯 · " + lights,
                "开市账本 · " + (inn.equals("done") && lamp.equals("done") ? "回市政厅找阿玖报完工。" : "两笔委托都办完后回市政厅。"));
    }

    private static long servedOn(String value) {
        try { return value.startsWith("served:") ? Long.parseLong(value.substring(7)) : Long.MAX_VALUE; }
        catch (NumberFormatException ignored) { return Long.MAX_VALUE; }
    }

    private static String stage(Map<String, String> state, UUID player, String route) {
        return state.getOrDefault(key(player, route), "");
    }

    private static String key(UUID player, String route) { return player + "|civic-work:" + route; }
}
