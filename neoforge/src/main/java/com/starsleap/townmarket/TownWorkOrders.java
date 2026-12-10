package com.starsleap.townmarket;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** NPC menu adapter; inventory and world data only change on the server thread. */
final class TownWorkOrders {
    private TownWorkOrders() {}

    static TownWorkPlan offer(ServerPlayer player, String role) {
        if (!player.isAlive() || player.isSpectator() || !player.level().dimension().equals(Level.OVERWORLD)
                || !TownVisits.registered(player)) return null;
        return TownWorkPlan.step(TownMarketMod.teamStore().dialogueNodes, player.getUUID(), role,
                TownChapter.today(player.level()));
    }

    static List<String> journal(ServerPlayer player) {
        var lines = new ArrayList<>(TownWorkPlan.journal(TownMarketMod.teamStore().dialogueNodes,
                player.getUUID(), TownChapter.today(player.level())));
        var posts = TownNpcLoader.visitorPosts(player);
        for (String role : List.of("vendor", "innkeeper", "blacksmith")) {
            if (posts.containsKey(role)) lines.add(TownStory.destination(player, role));
        }
        return List.copyOf(lines);
    }

    static List<String> act(ServerPlayer player, String role, String contact, TownWorkPlan shown) {
        if (shown == null || offer(player, role) != shown) return List.of("委托进度已变化。请返回话题列表再查看。");
        var inventory = player.getInventory();
        Item material = switch (shown) {
            case FIRST_SUPPLY -> Items.COBBLESTONE;
            case INN_SUPPLY -> Items.WHEAT;
            case SMITH_SUPPLY -> Items.IRON_INGOT;
            default -> null;
        };
        int remaining = shown.count();
        var takes = new ArrayList<Take>();
        for (int slot = 0; remaining > 0 && slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (material == null || !stack.is(material) || !stack.getComponentsPatch().isEmpty()) continue;
            int count = Math.min(stack.getCount(), remaining);
            takes.add(new Take(slot, count));
            remaining -= count;
        }
        if (remaining > 0) {
            String name = switch (shown) {
                case FIRST_SUPPLY -> "圆石";
                case INN_SUPPLY -> "小麦";
                case SMITH_SUPPLY -> "铁锭";
                default -> throw new IllegalStateException("Missing material for " + shown);
            };
            return List.of("还差 " + remaining + " 个" + name + "。", "只收普通材料；这次没有扣除任何物品。");
        }
        if (!shown.commit(TownMarketMod.teamStore().dialogueNodes, player.getUUID(),
                TownChapter.today(player.level()), TownMarketMod::saveTownProgress)) {
            return List.of("账本暂时无法保存。没有收走物品，也没有发放奖励。");
        }
        for (var take : takes) inventory.removeItem(take.slot(), take.count());
        return switch (shown) {
            case INTRO -> List.of("“集市的秤台缺几个垫脚。带 4 个普通圆石来，我当场给你结账。”", "地点：中央市政厅 · 阿玖。报酬：1 个绿宝石。");
            case FIRST_SUPPLY -> List.of("“正合适，这下秤台不晃了。来，把这个记到账上。”", "已收 4 个圆石。现在即可领取报酬。");
            case FIRST_REWARD -> {
                var lines = new ArrayList<>(finish(player, contact, Items.EMERALD, 1,
                        "“第一笔账清了。再帮玛拉开灶、替铁匠把城门灯送验吧。”", "绿宝石", 9));
                lines.add("下一站（任选其一）：");
                lines.add(TownStory.destination(player, "innkeeper"));
                lines.add(TownStory.destination(player, "blacksmith"));
                yield List.copyOf(lines);
            }
            case INN_START -> List.of("“今夜赶车人要留宿。带 6 个小麦来，明早我会烤好头一炉面包。”");
            case INN_SUPPLY -> List.of("玛拉把小麦收进面粉柜。下个游戏日回来，看看第一炉面包怎么样。");
            case INN_REVIEW -> finish(player, contact, Items.BREAD, 4, "“他们赶路前一人拿了一块。刚出炉的这几块是给你的。”", "面包");
            case SMITH_START -> List.of("“门灯的挂钩锈断了。带 3 个铁锭来，我做一批替换件。”");
            case SMITH_SUPPLY -> List.of("“挂件已经列入送检簿。到城门或主街找巡逻队，哪一班都能签收。”");
            case PATROL_REVIEW -> finish(player, contact, Items.LANTERN, 2, "“南北两门是同一本巡簿。挂件已验收，夜班换灯有备件了。”", "提灯");
            case CLOSE -> finish(player, contact, Items.EMERALD, 3, "“旅店有饭、城门有灯。这两笔账结清了，下次进城来坐坐。”", "绿宝石");
        };
    }

    private static List<String> finish(ServerPlayer player, String contact, Item item, int count, String reply, String name) {
        return finish(player, contact, item, count, reply, name, 8);
    }

    private static List<String> finish(ServerPlayer player, String contact, Item item, int count, String reply,
                                       String name, int topic) {
        var stack = new ItemStack(item, count);
        player.getInventory().add(stack);
        if (!stack.isEmpty()) player.drop(stack, false, Prediction.SERVER_ONLY);
        boolean gained = TownVisits.discuss(player, contact, topic); // Separate from chat topics 0–2.
        return List.of(reply, "已获得 " + count + " 个" + name + (gained ? " · 好感 +1" : "") + "。");
    }

    private record Take(int slot, int count) {}
}
