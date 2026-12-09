package com.starsleap.townmarket;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

final class ServerStoryResidents {
    record Profile(String role, String name, String base, int variant, int after, String duty,
                   String first, String followUp, String afterOpening, Item prop) {}
    static final List<Profile> PEOPLE = List.of(
            new Profile("cen_ting", "岑汀", "fisher", 1, 4, "河鲜过秤", "船底的水别一块儿称。先挑两片熟鱼。", "现在旅店知道哪批该留给晚市了。", "早点送来的鱼可以赶上头一锅。", Items.COD),
            new Profile("lu_he", "陆禾", "baker", 3, 8, "菜圃与牧场", "菜也得有歇口气的时候。", "果酱熬多了留一罐，周末烤一炉。", "早市的蛋走得快，我给鸡留了更宽的草地。", Items.CARROT),
            new Profile("luo_tao", "罗桃", "gardener", 7, 8, "果木与蜂蜜", "梨早一天摘，甜味就差一点。", "蜂蜜给灶间，蜂蜡给收货箱。", "你肯定认得出哪一张果签是自己供的货。", Items.HONEY_BOTTLE),
            new Profile("xu_yang", "许秧", "gatekeeper", 2, 12, "邻里商路", "隔壁镇问我们这桥修好了没有。", "那把样凳他们照着做了一把。", "北路还是那条路，现在有人肯留灯了。", Items.WRITABLE_BOOK),
            new Profile("qiu_li", "邱砾", "quartermaster", 4, 16, "工棚分拣", "铁是铁，铁架是铁架，别放一格。", "两头都通，搬货也能少跑三趟。", "我把装满和待修的箱子分开放了。", Items.COPPER_INGOT),
            new Profile("zhu_xin", "祝炘", "blacksmith", 6, 24, "主世界试炉", "下界的石头摸着还热。带四块回来让我试炉。", "今晚灶火够稳，回镇能吃上热饭。", "还得让下一班也知道怎么压火。", Items.MAGMA_CREAM),
            new Profile("ji_huizhou", "纪回舟", "vendor", 8, 28, "镇志与航记", "这两张都写九号，十号怎么只剩半个字？", "我把你走过的那条路添到旧账下面了。", "第一块摊牌留在扉页，新路线接着往下写。", Items.MAP));

    static Profile forRole(String role) {
        for (Profile profile : PEOPLE) if (profile.role().equals(role)) return profile;
        return null;
    }

    static List<TownMarketTownBuilder.PopulationTask> plan(BlockPos town, Map<String, BlockPos> posts) {
        return PEOPLE.stream().map(profile -> {
            BlockPos anchor = posts.getOrDefault(profile.base(), posts.get("vendor"));
            if (anchor == null) return null;
            int index = PEOPLE.indexOf(profile);
            return new TownMarketTownBuilder.PopulationTask(TownMarketTownBuilder.PopulationKind.SPECIAL,
                    anchor.offset(index % 2 == 0 ? 2 : -2, 0, 2 + index / 2), profile.name(), profile.variant(), profile.role(),
                    "tm910_story_" + profile.role() + "_" + Long.toUnsignedString(town.asLong(), 36));
        }).filter(java.util.Objects::nonNull).toList();
    }
}
