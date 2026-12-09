package com.starsleap.townmarket;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** One whole order per period; either listed route satisfies the same order. */
final class NightMarket {
    record Theme(String id, String title, String role, List<ServerStoryPlan.Need> first,
                 List<ServerStoryPlan.Need> second, String result) {
        List<ServerStoryPlan.Need> alternate() {
            if (!id.equals("north_delivery")) return second;
            return BuiltInRegistries.ITEM.containsKey(Identifier.parse("mcwbridges:oak_log_bridge_middle"))
                    ? second : List.of(need("minecraft:oak_fence", 4), need("minecraft:lantern", 1));
        }
    }
    record Period(long index, long expiresDay, Theme theme) {
        String id() { return index + "/" + theme.id(); }
    }

    private static final List<Theme> THEMES = List.of(
            new Theme("fish_soup", "渔火夜汤", "cen_ting",
                    List.of(need("townmarket910:inn_riverfish_meal", 2)),
                    List.of(need("#townmarket910:special_friend_cooked_fish", 4), need("minecraft:carrot", 2)),
                    "玛拉把本轮鱼获写上旅店夜汤菜单。"),
            new Theme("tree_baking", "树下烘焙", "luo_tao",
                    List.of(need("townmarket910:night_market_pastry", 2)),
                    List.of(need("townmarket910:orchard_preserves", 2), need("minecraft:egg", 2)),
                    "罗桃把本轮果签压进镇志的烘焙页。"),
            new Theme("north_delivery", "北路投递", "xu_yang",
                    List.of(need("#minecraft:planks", 4), need("minecraft:lantern", 2)),
                    List.of(need("mcwbridges:oak_log_bridge_middle", 1), need("minecraft:lantern", 1)),
                    "许秧在镇志的北路栏签收了这批路料。"),
            new Theme("repair_crate", "回港修箱", "qiu_li",
                    List.of(need("minecraft:chest", 1), need("minecraft:honeycomb", 2)),
                    List.of(need("#minecraft:planks", 4), need("minecraft:iron_ingot", 2)),
                    "邱砾在工棚账尾写下本轮修箱记录。"));

    static Period current(long openedDay, long today, int days) {
        long index = Math.max(0, today - openedDay) / days;
        return new Period(index, openedDay + (index + 1) * days, THEMES.get((int) (index % THEMES.size())));
    }

    static String title(String order) {
        return THEMES.stream().filter(theme -> order.endsWith("/" + theme.id())).findFirst()
                .map(Theme::title).orElse(order);
    }

    static String result(String order) {
        return THEMES.stream().filter(theme -> order.endsWith("/" + theme.id())).findFirst()
                .map(Theme::result).orElse("交货已记入夜市账页。");
    }

    private static ServerStoryPlan.Need need(String item, int count) {
        return new ServerStoryPlan.Need(item, count);
    }
}
