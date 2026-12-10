package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;

import java.util.List;

final class TownHouseholds {
    private static final List<String> SURNAMES = List.of(
            "林", "白", "陶", "兰", "米", "乔", "闻", "岚", "霍", "伊", "鲁", "许",
            "艾", "魏", "洛", "石", "柯", "叶", "赛", "孟", "田", "雷", "傅", "苏",
            "梁", "江", "周", "夏", "苗", "谷", "顾", "柳", "纪", "裴", "俞", "虞"
    );
    private static final List<String> MEN = List.of(
            "春生", "泽远", "青川", "望山", "长庚", "闻舟", "景桐", "平安", "照野",
            "新野", "景亭", "松年", "远桥", "千帆", "云栖", "立秋", "明谦", "柏舟"
    );
    private static final List<String> WOMEN = List.of(
            "满枝", "青禾", "南絮", "知微", "晚晴", "弥月", "银灯", "小满", "青瓷",
            "新雪", "叶秋", "豆蔻", "兰心", "采薇", "风眠", "云枝", "芦霜", "清荷"
    );
    private static final List<List<Member>> HOUSEHOLDS = List.of(
            List.of(new Member(0, "木匠"), new Member(5, "织工"), new Member(7, "幼女"),
                    new Member(11, "幼子"), new Member(3, "祖父")),
            List.of(new Member(9, "制桶匠"), new Member(13, "自耕农"), new Member(11, "幼子"),
                    new Member(14, "祖母")),
            List.of(new Member(14, "接生婆"), new Member(4, "皮匠"), new Member(15, "外孙女")),
            List.of(new Member(8, "石匠"), new Member(12, "陶匠"), new Member(15, "幼女"),
                    new Member(10, "工坊学徒"), new Member(6, "祖母")),
            List.of(new Member(1, "赶车人"), new Member(9, "装卸工"), new Member(3, "伯父"),
                    new Member(7, "侄女")),
            List.of(new Member(5, "花商"), new Member(6, "姨母"), new Member(11, "外甥")),
            List.of(new Member(2, "守林人"), new Member(13, "磨坊工"), new Member(7, "幼女"),
                    new Member(4, "裁缝学徒"), new Member(3, "祖父"), new Member(14, "祖母")),
            List.of(new Member(0, "木匠学徒"), new Member(12, "茶点师"), new Member(11, "幼子"),
                    new Member(15, "幼女"))
    );
    private static final int[] STREET_VARIANTS = {0, 5, 3, 12, 11, 9, 14, 4, 2, 7, 13, 10, 15, 8, 6, 1};

    private TownHouseholds() {
    }

    static int size(int household) {
        return members(household).size();
    }

    static int familyVariant(int household, int member) {
        return members(household).get(member).variant();
    }

    static String familyName(BlockPos town, int household, int member) {
        Member identity = members(household).get(member);
        List<String> names = TownResident.isFemaleVariant(identity.variant()) ? WOMEN : MEN;
        int seed = town.getX() * 17 + town.getZ() * 31;
        String surname = SURNAMES.get(Math.floorMod(seed + household, SURNAMES.size()));
        String given = names.get(Math.floorMod(seed + household * 5 + member * 7, names.size()));
        return surname + given + " · " + identity.relation();
    }

    static String homeName(BlockPos town, int house, int slot, int variant) {
        int seed = town.getX() * 17 + town.getZ() * 31;
        List<String> names = TownResident.isFemaleVariant(variant) ? WOMEN : MEN;
        String surname = SURNAMES.get(Math.floorMod(seed + house, SURNAMES.size()));
        String given = names.get(Math.floorMod(seed + house / SURNAMES.size() + slot * 7, names.size()));
        return surname + given;
    }

    static String tag(int household, int member) {
        return "townmarket910_family_" + (household + 1) + "_" + (member + 1);
    }

    static int streetVariant(int index) {
        return STREET_VARIANTS[Math.floorMod(index, STREET_VARIANTS.length)];
    }

    static String streetName(BlockPos town, int index) {
        List<String> names = TownResident.isFemaleVariant(streetVariant(index)) ? WOMEN : MEN;
        int seed = town.getX() * 31 + town.getZ() * 17;
        String surname = SURNAMES.get(Math.floorMod(seed + index, SURNAMES.size()));
        String given = names.get(Math.floorMod(seed + index / SURNAMES.size(), names.size()));
        return surname + given;
    }

    private static List<Member> members(int household) {
        return HOUSEHOLDS.get(household % HOUSEHOLDS.size());
    }

    private record Member(int variant, String relation) {
    }
}
