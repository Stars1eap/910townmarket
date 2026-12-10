package com.starsleap.townmarket;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;

final class TownErrands {
    private static final Map<String, Errand> ERRANDS = Map.ofEntries(
            Map.entry("blacksmith", new Errand("给炉火添炭", "雨水打湿了木炭。先拿些干煤来，我得把炉火维持到傍晚。",
                    Items.COAL, 4, "煤炭", Items.TORCH, 12, "火把")),
            Map.entry("innkeeper", new Errand("给旅店备些小麦", "北门的赶车人留宿，明早又得多烤几张饼。能分我一点小麦吗？",
                    Items.WHEAT, 6, "小麦", Items.BREAD, 4, "面包")),
            Map.entry("quartermaster", new Errand("补齐仓库包装", "一批木箱淋了雨。拿些木板来，明早之前还赶得及重新封箱。",
                    Items.SPRUCE_PLANKS, 8, "云杉木板", Items.BARREL, 1, "木桶")),
            Map.entry("baker", new Errand("给面包房取水", "炉子预热好了，水桶却空了。替我打桶水，我给你留份刚出炉的。",
                    Items.WATER_BUCKET, 1, "水桶", Items.BREAD, 4, "面包")),
            Map.entry("gardener", new Errand("给街角补种", "货车碾坏了街角的花。带几朵蒲公英来，我会把它们挪到石栏里面。",
                    Items.DANDELION, 3, "蒲公英", Items.FLOWER_POT, 3, "花盆")),
            Map.entry("gatekeeper", new Errand("给北门的灯留备件", "夜里换班时很难找东西。帮我捎几把火把，我在门洞里放一份备用。",
                    Items.TORCH, 6, "火把", Items.LANTERN, 1, "提灯")),
            Map.entry("town_patrol", new Errand("雾夜换岗簿", "雾夜里认不清别队留下的记号。带三张纸来，我们把两门的换岗表抄成一份。", Items.PAPER, 3, "纸", Items.LANTERN, 2, "提灯")),
            Map.entry("priest", new Errand("遗迹里的长明烛", "想替未归的旅人留一盏灯。帮我备好祭台的蜡烛。", Items.CANDLE, 3, "蜡烛", Items.AMETHYST_SHARD, 4, "紫水晶碎片")),
            Map.entry("captain", new Errand("交班前的弓弦", "哨塔前几支弓淋了雨。带点干净的线来，我给下一班备好。", Items.STRING, 5, "线", Items.ARROW, 16, "箭")),
            Map.entry("steward", new Errand("门牌档案", "南街分了新门牌，原簿页已经不够。带几张纸来补录。", Items.PAPER, 4, "纸", Items.BOOK, 1, "书")),
            Map.entry("airship", new Errand("试航前的压舱物", "起风前得重新称量吊舱。能帮我送来几块铁锭吗？", Items.IRON_INGOT, 3, "铁锭", Items.SPYGLASS, 1, "望远镜")),
            Map.entry("guildmaster", new Errand("学徒的第一份档案", "新来的学徒都已找到工位，缺一本登记簿。替我带本空白书。", Items.BOOK, 1, "书", Items.EXPERIENCE_BOTTLE, 3, "附魔之瓶")),
            Map.entry("fisher", new Errand("涨潮前补网", "昨晚的急潮扯坏了网。帮我找几根线，今天还来得及下水。", Items.STRING, 4, "线", Items.COOKED_COD, 6, "熟鳕鱼")),
            Map.entry("bridgekeeper", new Errand("留下桥样", "修桥不能只背尺寸，我要做一段木样给学徒看。帮我备两根橡木。", Items.OAK_LOG, 2, "橡木原木", Items.OAK_FENCE, 8, "橡木栅栏")),
            Map.entry("clerk", new Errand("交易所的货签", "今天的货签快用完了。帮我拿些纸，我得在装车前把每一袋都写清楚。", Items.PAPER, 4, "纸", Items.EMERALD, 1, "绿宝石")),
            Map.entry("lamplighter", new Errand("巡灯人的备用灯芯", "点灯时最怕耗尽备用灯芯。拿两块木炭来，我会在工具箱里留一份。", Items.CHARCOAL, 2, "木炭", Items.LANTERN, 1, "提灯"))
    );

    private TownErrands() {
    }

    static String option(ServerPlayer player, String role) {
        Errand errand = ERRANDS.get(role);
        if (errand == null) return null;
        return switch (progress(player, role)) {
            case "done" -> "重读 · " + errand.title();
            case "delivered" -> "回访 · " + errand.title();
            case "accepted" -> "交付 · " + errand.title();
            default -> "委托 · " + errand.title();
        };
    }

    static String title(String role) {
        return ERRANDS.get(role).title();
    }

    static String journalLine(ServerPlayer player, String role) {
        Errand errand = ERRANDS.get(role);
        String status = switch (progress(player, role)) {
            case "done" -> "已完成";
            case "delivered" -> "已领报酬 · 待回访";
            case "accepted" -> "待交付 " + errand.count() + " " + errand.materialName();
            default -> "待接取";
        };
        return TownNpcServices.title(role) + " · " + errand.title() + " · " + status;
    }

    static List<String> act(ServerPlayer player, String role) {
        Errand errand = ERRANDS.get(role);
        if (errand == null || !TownVisits.requireRegistration(player)) return List.of();
        String progress = progress(player, role);
        if ("done".equals(progress)) return List.of(ending(role), "「" + errand.title() + "」已结案。");
        if ("delivered".equals(progress)) {
            if (!TownErrandProgress.close(TownMarketMod.teamStore().dialogueNodes, player.getUUID(), role,
                    TownMarketMod::saveTownProgress)) return List.of("回访没有保存，请稍后重试。");
            return List.of(ending(role), "镇务手册已更新，不再重复发放报酬。");
        }
        String objective = "交付 " + errand.count() + " × " + errand.materialName()
                + "，报酬 " + errand.rewardCount() + " × " + errand.rewardName() + "。";
        if (!"accepted".equals(progress)) {
            if (!advance(player, role, false)) return List.of("委托没有保存，请稍后重试。");
            return List.of("“" + errand.request() + "”", objective);
        }
        var inventory = player.getInventory();
        int available = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(errand.material()) && stack.getComponentsPatch().isEmpty()) {
                available += stack.getCount();
            }
        }
        if (available < errand.count()) {
            return List.of("还需要 " + (errand.count() - available) + " × " + errand.materialName() + "。", objective);
        }
        if (!advance(player, role, true)) return List.of("委托没有保存，未扣除材料或发放报酬。");
        int remaining = errand.count();
        for (int slot = 0; slot < 36 && remaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(errand.material()) && stack.getComponentsPatch().isEmpty()) {
                int count = Math.min(remaining, stack.getCount());
                inventory.removeItem(slot, count);
                remaining -= count;
            }
        }
        if (errand.material() == Items.WATER_BUCKET) {
            give(player, new ItemStack(Items.BUCKET));
        }
        give(player, new ItemStack(errand.reward(), errand.rewardCount()));
        return List.of("“齐了，谢谢你跑这一趟。收下这点报酬吧。”",
                "已获得 " + errand.rewardCount() + " × " + errand.rewardName() + "。可以回访了解后续。");
    }

    private static String ending(String role) {
        return "“" + switch (role) {
            case "blacksmith" -> "铁炉这一夜没熄。我把第一把打好的农具留给了南门外的种地人。";
            case "innkeeper" -> "赶车人今早才走。他说昨晚的热饼让他想起家里，又替下一位旅人留了两枚铜板。";
            case "quartermaster" -> "库房的货全换了箱。下回见到那批货，你会认出封板上画的云杉。";
            case "baker" -> "头一炉面包是给早班的。再来早些，你就能听见第一批面包裂开的响声。";
            case "gardener" -> "新花种在石栏里。孩子们说要比赛，看哪朵先长到墙头。";
            case "gatekeeper" -> "接班的人终于不用摸黑找灯。下回进城，我会先看你的登记，不先问路。";
            case "town_patrol" -> "南北门已经用同一本换岗簿。无论你碰上哪一队，我们都记得这次帮忙。";
            case "priest" -> "那盏烛今夜仍亮着。若有人终于找到回来的路，我想再点第二盏。";
            case "captain" -> "新弦没全换给老手。我留了一把给刚上岗的小见习，叫他先学怎么保养。";
            case "steward" -> "门牌都抄清楚了。搬来的家庭现在能收到信，不用让人送到酒馆代存。";
            case "airship" -> "试航时吊舱没晃。等下一阵顺风，我想带一封信越过南边那道山。";
            case "guildmaster" -> "学徒把自己做坏的第一件东西也记进了簿里。忘失败可比记功劳容易。";
            case "fisher" -> "正赶上涨潮，网没再破。分了一篓送进旅店，剩下的等明天赶集。";
            case "bridgekeeper" -> "学徒照木样重新量了一遍。误差少了半格，这份样子比我讲十次都管用。";
            case "lamplighter" -> "备用灯芯留在路上最远的那一盏。希望它永远用不上，希望总有人记得补。";
            case "clerk" -> "终于数清了，这一整天没丢过一张货签。下次遇见货车堵路，就知道大家都到了。";
            default -> "这件事办妥了，谢谢。";
        } + "”";
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        player.getInventory().add(stack);
        if (!stack.isEmpty()) {
            player.drop(stack, false, Prediction.SERVER_ONLY);
        }
    }

    private static String progress(ServerPlayer player, String role) {
        return TownErrandProgress.current(TownMarketMod.teamStore().dialogueNodes, player.getUUID(), role);
    }

    private static boolean advance(ServerPlayer player, String role, boolean finish) {
        return TownErrandProgress.advance(TownMarketMod.teamStore().dialogueNodes, player.getUUID(), role,
                finish, TownMarketMod::saveTownProgress);
    }

    private record Errand(String title, String request, Item material, int count, String materialName,
                          Item reward, int rewardCount, String rewardName) {
    }
}
