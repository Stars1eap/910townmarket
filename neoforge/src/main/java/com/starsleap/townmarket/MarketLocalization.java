package com.starsleap.townmarket;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

final class MarketLocalization {
    private static final Map<String, String> MOD_NAMES = new LinkedHashMap<>();
    private static final Map<String, String> TERMS = new LinkedHashMap<>();

    static {
        mod("minecraft", "Minecraft");
        mod("ae2", "应用能源2");
        mod("ae2wtlib", "AE2无线终端");
        mod("aeinfinitybooster", "AE无限增幅");
        mod("megacells", "MEGA存储");
        mod("ae2omnicells", "AE2全能元件");
        mod("sophisticatedstorage", "精妙存储");
        mod("sophisticatedbackpacks", "精妙背包");
        mod("sophisticatedcore", "精妙核心");
        mod("easy_villagers", "简易村民");
        mod("easy_npc", "简易NPC");
        mod("easy_npc_bundle", "简易NPC附属包");
        mod("easy_npc_config_ui", "简易NPC配置界面");
        mod("aquaculture", "水产养殖2");
        mod("aq2lava", "水产养殖2：熔岩钓鱼");
        mod("stardew_fishing", "星露谷钓鱼");
        mod("exlinefishing", "Exline钓鱼");
        mod("fantasy_weapons", "奇幻武器");
        mod("guideme", "GuideME指南");
        mod("farmersdelight", "农夫乐事");
        mod("cookingforblockheads", "厨房方块");
        mod("farmingforblockheads", "方块头农业");
        mod("pantryforblockheads", "方块头储藏室");
        mod("animal_feeding_trough", "动物喂食槽");
        mod("cherry_villages", "樱花村庄");
        mod("crop_and_kettle", "作物与炊具");
        mod("cropsloverain", "喜雨作物");
        mod("customvillagertrades", "自定义村民交易");
        mod("enchanted_fishing_line", "附魔鱼线");
        mod("explosionbreaksnoblock", "爆炸不破坏方块");
        mod("fertilegrounds", "沃土");
        mod("fishingloothelperapi", "钓鱼战利品API");
        mod("flowerpatch", "花丛");
        mod("followers_teleport_too", "跟随者传送");
        mod("grassseeds", "草籽");
        mod("horseexpert", "马匹专家");
        mod("immersive_snow_reloaded", "沉浸式积雪");
        mod("mr_waystones_invillages", "村庄传送石碑");
        mod("swirling_smoke", "风中炊烟");
        mod("tokorotenslime", "黏液史莱姆");
        mod("ts_multitools", "TS多功能工具");
        mod("villagertradingplus", "村民交易+");
        mod("farm_and_charm", "农场与魅力");
        mod("moredelight", "更多乐事");
        mod("nethersdelight", "下界乐事");
        mod("ends_delight", "末地乐事");
        mod("culturaldelights", "文化乐事");
        mod("farmersrespite", "农夫小憩");
        mod("naturalist", "自然学家");
        mod("ecologics", "生态学");
        mod("sereneseasons", "四季更迭");
        mod("seasonal_integration", "四季兼容");
        mod("seasonhud", "季节显示");
        mod("particlerain", "粒子天气");
        mod("mr_dynamic_torches", "动态光源");
        mod("chimes", "风铃");
        mod("visuality", "视觉细节");
        mod("firstperson", "第一人称模型");
        mod("the_sound_of_walking", "行走音效");
        mod("friendsandfoes", "朋友与敌人");
        mod("beekeeperhut", "养蜂人小屋");
        mod("maplesbees", "枫叶蜜蜂");
        mod("sapling", "树苗库");
        mod("waystones", "传送石碑");
        mod("tpatools", "TPA工具");
        mod("travelersbackpack", "旅行者背包");
        mod("travelertoolbelt", "旅行者工具带");
        mod("naturescompass", "自然罗盘");
        mod("travelerscompass", "旅行者罗盘");
        mod("xaerominimap", "Xaero小地图");
        mod("xaeroworldmap", "Xaero世界地图");
        mod("jei", "JEI物品管理器");
        mod("jade", "Jade信息显示");
        mod("lithium", "锂");
        mod("ferritecore", "铁氧体内存优化");
        mod("sodium", "钠");
        mod("iris", "Iris光影");
        mod("distanthorizons", "遥远地平线");
        mod("fallingleavesplus", "落叶+");
        mod("ambientsounds", "环境音效");
        mod("sound_physics_remastered", "声音物理重制");
        mod("notenoughanimations", "更多玩家动画");
        mod("bettercombat", "更好战斗");
        mod("combat_roll", "战斗翻滚");
        mod("magistuarmory", "史诗骑士");
        mod("morevillagers", "更多村民");
        mod("villagerapi", "村民API");
        mod("villagersplus", "更多村民+");
        mod("guardvillagers", "守卫村民");
        mod("terralith", "Terralith地形");
        mod("incendium", "Incendium下界");
        mod("nullscape", "Nullscape末地");
        mod("explorify", "探索扩展");
        mod("trek", "徒步旅行");
        mod("homesteads", "乡间小屋");
        mod("t_and_t", "城镇与高塔");
        mod("mr_tidal_towns", "潮汐城镇");
        mod("rechiseled", "再雕刻");
        mod("decorative_blocks", "装饰方块");
        mod("simplehats", "简单帽子");
        mod("immersive_armors", "沉浸式护甲");
        mod("veinminer", "连锁挖掘");
        mod("chunky", "区块预生成");
        mod("puzzleslib", "Puzzles前置");
        mod("cloth_config", "Cloth配置前置");
        mod("collective", "Collective前置");
        mod("architectury", "Architectury前置");
        mod("balm", "Balm前置");
        mod("glitchcore", "GlitchCore前置");
        mod("resourcefullib", "Resourceful前置");
        mod("yacl", "YACL配置前置");

        term("deep", "深");
        term("warm", "温暖");
        term("cold", "寒冷");
        term("ocean", "海洋");
        term("biome", "群系");
        term("forest", "森林");
        term("taiga", "针叶林");
        term("swamp", "沼泽");
        term("jungle", "丛林");
        term("desert", "沙漠");
        term("savanna", "热带草原");
        term("plains", "平原");
        term("meadow", "草甸");
        term("grove", "树林");
        term("peak", "山峰");
        term("peaks", "山峰");
        term("mountain", "山地");
        term("mountains", "山地");
        term("river", "河流");
        term("beach", "海滩");
        term("shore", "海岸");
        term("cave", "洞穴");
        term("caves", "洞穴");
        term("island", "岛屿");
        term("islands", "群岛");
        term("highland", "高地");
        term("highlands", "高地");
        term("valley", "山谷");
        term("barrens", "荒地");
        term("wastes", "荒地");
        term("fields", "田野");
        term("field", "田野");
        term("flower", "花");
        term("flowers", "花海");
        term("cherry", "樱花");
        term("maple", "枫树");
        term("autumn", "秋");
        term("spring", "春");
        term("summer", "夏");
        term("winter", "冬");
        term("snowy", "积雪");
        term("frozen", "冰封");
        term("ice", "冰");
        term("nether", "下界");
        term("end", "末地");
        term("ash", "灰烬");
        term("infernal", "地狱");
        term("inverted", "倒置");
        term("quartz", "石英");
        term("toxic", "剧毒");
        term("volcanic", "火山");
        term("weeping", "垂泪");
        term("withered", "凋零");
        term("raw", "粗");
        term("ore", "矿石");
        term("ingot", "锭");
        term("nugget", "粒");
        term("block", "块");
        term("dust", "粉");
        term("crystal", "水晶");
        term("shard", "碎片");
        term("gem", "宝石");
        term("coal", "煤");
        term("charcoal", "木炭");
        term("iron", "铁");
        term("gold", "金");
        term("copper", "铜");
        term("tin", "锡");
        term("silver", "银");
        term("bronze", "青铜");
        term("steel", "钢");
        term("nickel", "镍");
        term("diamond", "钻石");
        term("emerald", "绿宝石");
        term("redstone", "红石");
        term("lapis", "青金石");
        term("amethyst", "紫水晶");
        term("certus", "赛特斯");
        term("fluix", "福鲁伊克斯");
        term("silicon", "硅");
        term("neptunium", "海王");
        term("charged", "充能");
        term("sky", "陨石");
        term("charged_certus", "充能赛特斯");
        term("certus_quartz", "赛特斯石英");
        term("fluix", "福鲁伊克斯");
        term("terminal", "终端");
        term("controller", "控制器");
        term("cable", "线缆");
        term("pattern", "样板");
        term("provider", "供应器");
        term("interface", "接口");
        term("storage", "存储");
        term("crafting", "合成");
        term("processor", "处理器");
        term("log", "原木");
        term("planks", "木板");
        term("stone", "石");
        term("cobble", "圆石");
        term("deepslate", "深板岩");
        term("dirt", "泥土");
        term("sand", "沙子");
        term("gravel", "砂砾");
        term("clay", "黏土");
        term("glass", "玻璃");
        term("brick", "砖");
        term("wool", "羊毛");
        term("fish", "鱼");
        term("cod", "鳕鱼");
        term("salmon", "鲑鱼");
        term("tuna", "金枪鱼");
        term("trout", "鳟鱼");
        term("bass", "鲈鱼");
        term("carp", "鲤鱼");
        term("eel", "鳗鱼");
        term("shark", "鲨鱼");
        term("anchovy", "鳀鱼");
        term("arapaima", "巨骨舌鱼");
        term("sardine", "沙丁鱼");
        term("jellyfish", "水母");
        term("catfish", "鲶鱼");
        term("perch", "河鲈");
        term("pike", "狗鱼");
        term("mackerel", "鲭鱼");
        term("cooked", "熟");
        term("raw", "生");
        term("seed", "种子");
        term("seeds", "种子");
        term("crop", "作物");
        term("crops", "作物");
        term("meat", "肉");
        term("beef", "牛肉");
        term("pork", "猪肉");
        term("chicken", "鸡肉");
        term("mutton", "羊肉");
        term("bread", "面包");
        term("soup", "汤");
        term("stew", "炖菜");
        term("pie", "派");
        term("cake", "蛋糕");
        term("cookie", "曲奇");
        term("pancake", "煎饼");
        term("burger", "汉堡");
        term("sandwich", "三明治");
        term("salad", "沙拉");
        term("rice", "米饭");
        term("flour", "面粉");
        term("dough", "面团");
        term("grain", "谷物");
        term("fruit", "水果");
        term("berry", "浆果");
        term("vegetable", "蔬菜");
        term("mushroom", "蘑菇");
        term("cheese", "奶酪");
        term("milk", "牛奶");
        term("honey", "蜂蜜");
        term("comb", "蜂巢");
        term("wax", "蜂蜡");
        term("bee", "蜜蜂");
        term("hive", "蜂箱");
        term("apiary", "养蜂场");
    }

    private MarketLocalization() {
    }

    static String modName(String id) {
        String value = id == null ? "" : id.toLowerCase(Locale.ROOT);
        return MOD_NAMES.getOrDefault(value, "");
    }

    static String itemName(ItemStack stack) {
        String current = stack.getHoverName().getString();
        if (containsChinese(current)) {
            return current;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return current;
        }
        String translated = translatePath(id.getPath());
        return translated.isBlank() ? current : translated;
    }

    static String biomeName(String namespace, String path) {
        String translated = translatePath(path);
        if (translated.isBlank()) {
            return path;
        }
        String source = modName(namespace);
        return source.isBlank() ? translated : translated + "（" + source + "）";
    }

    private static String translatePath(String path) {
        String value = path.toLowerCase(Locale.ROOT);
        String exact = switch (value) {
            case "deep_warm_ocean" -> "温暖深海";
            case "ash_barrens" -> "灰烬荒地";
            case "infernal_dunes" -> "炼狱沙丘";
            case "toxic_heap" -> "剧毒废堆";
            case "weeping_valley" -> "垂泪山谷";
            case "certus_quartz_crystal" -> "赛特斯石英水晶";
            case "charged_certus_quartz_crystal" -> "充能赛特斯石英水晶";
            case "certus_quartz_dust" -> "赛特斯石英粉";
            case "fluix_crystal" -> "福鲁伊克斯水晶";
            case "fluix_dust" -> "福鲁伊克斯粉";
            case "sky_stone_block" -> "陨石块";
            case "milk_bucket" -> "牛奶桶";
            case "water_bucket" -> "水桶";
            case "lava_bucket" -> "熔岩桶";
            case "powder_snow_bucket" -> "细雪桶";
            default -> "";
        };
        if (!exact.isBlank()) {
            return exact;
        }
        StringBuilder result = new StringBuilder();
        for (String token : value.split("[_/]")) {
            if (token.isBlank()) {
                continue;
            }
            String translated = TERMS.get(token);
            result.append(translated == null ? token : translated);
        }
        return result.toString();
    }

    private static boolean containsChinese(String value) {
        return value.codePoints().anyMatch(code ->
                code >= 0x4E00 && code <= 0x9FFF
        );
    }

    private static void mod(String id, String name) {
        MOD_NAMES.put(id, name);
    }

    private static void term(String id, String name) {
        TERMS.put(id, name);
    }
}
