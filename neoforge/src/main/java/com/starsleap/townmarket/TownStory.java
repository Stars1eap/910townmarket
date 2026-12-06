package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

final class TownStory {
    static final String TITLE = "开市前的一盏灯";
    static final String VENDOR = "vendor";

    private TownStory() {
    }

    private enum Stage {
        START(VENDOR, "听听集市出了什么事",
                "昨夜涨水，北门的旧灯掉进沟里。守门人怕清晨的货车看不清路。",
                "先去交易厅西侧找旅店老板玛拉。她收留了那位赶车人，知道灯是怎么坏的。"),
        INN("innkeeper", "打听北门旧灯",
                "赶车人把碎灯捡了回来。玻璃裂了，铜环倒还好。我把它交给赫尔曼了。",
                "绕过交易厅，到东侧铁匠铺找赫尔曼。你去看看他的活做完了没有。"),
        FORGE("blacksmith", "问问灯罩修好了没有",
                "铜环已经打直了。我在灯罩上加了个扣，马车经过时就吹不灭。",
                "去北门内侧告诉伊森，新的灯罩可以挂了。他就在门洞旁值守。"),
        GATE("gatekeeper", "告诉伊森灯罩修好了",
                "那我去挂回旧钩子。你从门里面看，车辙拐过来时，正好能瞧见它。",
                "回交易厅找阿玖吧。告诉他，明早第一辆车还走北门。"),
        RETURN(VENDOR, "告诉阿玖北门恢复通行",
                "好，明早第一车照常进镇。玛拉的面包和赫尔曼的炭都能按时到了。",
                "这盏备用灯你留着。下回天黑赶路，看到北门的光，就知道快到集市了。"),
        DONE("", "", "", "");

        final String speaker;
        final String option;
        final String line;
        final String next;

        Stage(String speaker, String option, String line, String next) {
            this.speaker = speaker;
            this.option = option;
            this.line = line;
            this.next = next;
        }
    }

    static String option(ServerPlayer player, String speaker) {
        Stage stage = stage(player);
        return stage.speaker.equals(speaker) ? stage.option : null;
    }

    static String hint(ServerPlayer player) {
        return switch (stage(player)) {
            case INN -> "下一步：到交易厅西侧旅店找玛拉。";
            case FORGE -> "下一步：到交易厅东侧铁匠铺找赫尔曼。";
            case GATE -> "下一步：到北门内侧找值守的伊森。";
            case RETURN -> "下一步：回中央交易厅找阿玖。";
            case DONE -> "北门的灯已经重新亮起。";
            case START -> null;
        };
    }

    static List<String> advance(ServerPlayer player, String speaker) {
        Stage stage = stage(player);
        if (!stage.speaker.equals(speaker) || stage == Stage.DONE) {
            return List.of();
        }
        Stage next = Stage.values()[stage.ordinal() + 1];
        TownMarketMod.teamStore().dialogueNodes.put(key(player), next.name());
        TownMarketMod.saveTeamData();
        if (next == Stage.DONE) {
            ItemStack lamp = new ItemStack(Items.LANTERN);
            lamp.set(DataComponents.CUSTOM_NAME, Component.literal("北门备用灯").withStyle(ChatFormatting.GOLD));
            lamp.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("阿玖赠予。北门重新开市的纪念。"))));
            player.getInventory().add(lamp);
            if (!lamp.isEmpty()) {
                player.drop(lamp, false, Prediction.SERVER_ONLY);
            }
        }
        return List.of("“" + stage.line + "”", "“" + stage.next + "”");
    }

    private static Stage stage(ServerPlayer player) {
        String value = TownMarketMod.teamStore().dialogueNodes.getOrDefault(key(player), Stage.START.name());
        try {
            return Stage.valueOf(value);
        } catch (IllegalArgumentException ignored) {
            return Stage.START;
        }
    }

    private static String key(ServerPlayer player) {
        return player.getUUID() + "|story:north_gate_lamp";
    }
}
