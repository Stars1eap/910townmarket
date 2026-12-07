package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

import com.starsleap.townmarket.TownLifeRules.Stage;

final class TownStory {
    static final String TITLE = "开市前的一盏灯";
    static final String VENDOR = "vendor";

    private TownStory() {}

    static String option(ServerPlayer player, String speaker) {
        Stage stage = stage(player);
        var roles = TownNpcLoader.visitorPosts(player).keySet();
        return stage.advance(speaker, roles) == null ? null : stage.option(roles);
    }

    static String hint(ServerPlayer player) {
        Stage stage = stage(player);
        if (stage == Stage.DONE) return "已完成：北门收到了修好的灯。";
        var posts = TownNpcLoader.visitorPosts(player);
        if (posts.isEmpty()) return "到访 910 菜市场后，可在这里查看镇内剧情。";
        if (!stage.available(posts.keySet())) return "当前城镇缺少后续接应岗位，旧灯故事暂未开放。";
        return "当前目标：" + stage.option(posts.keySet()) + " · " + destination(posts.get(stage.speaker(posts.keySet())), stage.speaker(posts.keySet()));
    }

    static String parcel(ServerPlayer player) {
        String item = stage(player).parcel();
        return item == null ? "当前没有待交接物件。" : "待交接：" + item + "（记在手册内，不占背包）";
    }

    static String destination(ServerPlayer player, String role) {
        return destination(TownNpcLoader.visitorPosts(player).get(role), role);
    }

    private static String destination(BlockPos post, String role) {
        String name = switch (role) {
            case VENDOR -> "镇长阿玖";
            case "innkeeper" -> "旅店 · 玛拉";
            case "blacksmith" -> "铁匠铺 · 赫尔曼";
            case "gatekeeper" -> "北门 · 伊森";
            case "captain" -> "城防队长";
            case "baker" -> "面包坊";
            case "gardener" -> "樱池花园";
            case "quartermaster" -> "仓库";
            case "bridgekeeper" -> "西市木桥 · 木作师方栎";
            case "lamplighter" -> "东市晚归道 · 灯匠闻星";
            case "fisher" -> "渔港 · 沈潮";
            default -> TownNpcServices.title(role);
        };
        return post == null ? name + "（暂无岗位指引）"
                : name + "（X " + post.getX() + " / Z " + post.getZ() + "）";
    }

    static List<String> advance(ServerPlayer player, String speaker) {
        var posts = TownNpcLoader.visitorPosts(player);
        Stage current = stage(player);
        Stage next = current.advance(speaker, posts.keySet());
        if (next == null) return List.of();
        TownMarketMod.teamStore().dialogueNodes.put(key(player), next.name());
        TownMarketMod.saveTeamData();
        String line = switch (current) {
            case START -> "昨夜北门的灯摔坏了。玛拉替赶车人收着捡回来的铜环和碎灯罩。";
            case INN -> "玛拉把包好的旧灯零件交给了你。她记得灯罩的裂口朝着风来的方向。";
            case FORGE -> "赫尔曼收下零件，把修好的灯交给你：‘换了灯罩，旧铜环还能用。’";
            case GATE -> switch (speaker) {
                case "gatekeeper" -> "伊森收下灯：‘得等车队过去再换。先告诉阿玖，明早照常走北门。’";
                case "captain" -> "队长收下灯：‘我安排巡逻队挂好。放心，明早还是走北门。’";
                default -> "阿玖收下灯：‘我会叫巡逻队换好灯。辛苦你跑这一趟。’";
            };
            case RETURN -> "阿玖把备用灯交给你：‘今天第一车能准时进城，有你一份。’";
            case DONE -> throw new IllegalStateException();
        };
        if (next == Stage.DONE) {
            ItemStack lamp = new ItemStack(ModItems.NORTH_GATE_LANTERN.get());
            lamp.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("阿玖赠予。北门重新开市的纪念。"))));
            player.getInventory().add(lamp);
            if (!lamp.isEmpty()) player.drop(lamp, false, Prediction.SERVER_ONLY);
            return List.of(line, "已获得：910 北门提灯。");
        }
        return List.of(line, "下一站：" + destination(posts.get(next.speaker(posts.keySet())), next.speaker(posts.keySet())), parcel(player));
    }

    private static Stage stage(ServerPlayer player) {
        return Stage.read(TownMarketMod.teamStore().dialogueNodes.get(key(player)));
    }

    private static String key(ServerPlayer player) {
        return player.getUUID() + "|story:north_gate_lamp";
    }
}
