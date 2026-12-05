package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

public final class ResidentDialogueMenu extends TownMarketMenu {
    public static final String RESIDENT_TAG = "townmarket910_resident";
    private static final List<String> MARKET_LINES = List.of(
            "“以前赶一次集要走半天。现在摊位就在街心，日子像是一下子短了。”",
            "“阿玖收账很精，可他从不在秤上骗人。这样的市场，住着心里踏实。”",
            "“孩子们最爱看那些蓝黑色的旗子。他们说，看见旗子就知道晚饭有着落。”",
            "“市场热闹归热闹，夜里还是安静。有人守门，大家睡得比以前安稳。”"
    );
    private static final List<String> SAFETY_LINES = List.of(
            "“入口的守卫不爱笑，但怪物真来了，他们总是先站出去。”",
            "“以前晚上没人敢出门，现在路灯亮着，巡逻的人也一直在。”",
            "“暗哨藏在哪儿我不知道。可知道他们还在，本身就是一件安心的事。”",
            "“这镇子不算富，可孩子能在街上跑，老人能坐在门口晒太阳。”"
    );
    private static final List<String> LIFE_LINES = List.of(
            "“我想把屋顶修一修，再给孩子添一张自己的床。日子总得往前看。”",
            "“等攒够钱，我想在市场边开一家小店，不只卖货，也给别人歇脚。”",
            "“我不求大富大贵。街上有灯，锅里有汤，朋友敲门时能笑着开门，就够了。”",
            "“也许以后这里会有学校、戏台和更大的广场。现在先把今天过好。”"
    );

    private final ServerPlayer player;
    private final SimpleContainer container;
    private final String residentName;
    private final boolean special;
    private final String dialogueKey;
    private boolean replied;

    private ResidentDialogueMenu(
            int id,
            Inventory inventory,
            SimpleContainer container,
            ServerPlayer player,
            String residentName,
            boolean special,
            String npcId
    ) {
        super(id, inventory, container);
        this.player = player;
        this.container = container;
        this.residentName = residentName == null || residentName.isBlank()
                ? "910城镇居民"
                : residentName;
        this.special = special;
        this.dialogueKey = player.getUUID() + "|" + npcId;
        rebuildRoot();
    }

    static void open(
            ServerPlayer player,
            String residentName,
            boolean special,
            String npcId
    ) {
        SimpleContainer container = new SimpleContainer(54);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new ResidentDialogueMenu(
                        id,
                        inventory,
                        container,
                        player,
                        residentName,
                        special,
                        npcId
                ),
                Component.literal("townmarket910:dialogue_resident")
        ));
    }

    private void rebuildRoot() {
        replied = false;
        setNodeIfAbsent("resident:root");
        boolean returning = !"resident:root".equals(
                TownMarketMod.teamStore().dialogueNodes.get(dialogueKey)
        );
        clear();
        container.setItem(4, named(
                Items.EMERALD,
                residentName,
                returning
                        ? "镇民认出了你，放下手里的活。"
                        : "镇民放下手里的活，朝你点了点头。",
                returning
                        ? "“又见面了。上回说的话，我还记得。今天想聊什么？”"
                        : "“客人？还是来赶集的？这条街现在可比从前像样多了。”"
        ));
        option(10, Items.BREAD, "市场现在怎么样？", "听听居民对菜市街的看法。");
        option(11, Items.IRON_SWORD, "这里安全吗？", "问问守卫和城镇治安。");
        option(12, Items.CAKE, "你对以后有什么期待？", "聊聊居民对未来生活的向往。");
        option(13, Items.COMPASS, "告辞", "结束交谈。");
        if (special) {
            option(14, Items.EMERALD, "有什么委托吗？",
                    "询问未来会开放的城镇任务。");
        }
        flush();
    }

    private void respond(List<String> lines) {
        replied = true;
        clear();
        String response = lines.get(player.level().getRandom().nextInt(lines.size()));
        container.setItem(4, named(
                Items.EMERALD,
                residentName,
                "居民想了想，语气平和。",
                response
        ));
        option(10, Items.BOOK, "再听听别的", "继续听这位居民讲述城镇生活。");
        option(13, Items.COMPASS, "结束对话", "向居民道别。");
        flush();
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player clickedPlayer) {
        if (!(clickedPlayer instanceof ServerPlayer serverPlayer) || serverPlayer != player) {
            return;
        }
        if (slotId == 10) {
            if (replied) {
                respond(pickAnyLine());
            } else {
                setNode("resident:market");
                respond(MARKET_LINES);
            }
        } else if (slotId == 11 && !replied) {
            setNode("resident:safety");
            respond(SAFETY_LINES);
        } else if (slotId == 12 && !replied) {
            setNode("resident:life");
            respond(LIFE_LINES);
        } else if (slotId == 14 && special && !replied) {
            respondedPlaceholder();
        } else if (slotId == 13) {
            player.closeContainer();
        }
    }

    private void respondedPlaceholder() {
        replied = true;
        setNode("resident:quest_placeholder");
        clear();
        container.setItem(4, named(
                Items.EMERALD,
                residentName,
                "“现在还没有需要你出手的事。”",
                "“等城镇再热闹一些，我会把真正重要的委托交给你。”"
        ));
        option(13, Items.COMPASS, "结束对话", "结束交谈。");
        flush();
    }

    private List<String> pickAnyLine() {
        return switch (player.level().getRandom().nextInt(3)) {
            case 0 -> MARKET_LINES;
            case 1 -> SAFETY_LINES;
            default -> LIFE_LINES;
        };
    }

    private void setNode(String nodeId) {
        String previous = TownMarketMod.teamStore().dialogueNodes.put(dialogueKey, nodeId);
        if (!nodeId.equals(previous)) {
            TownMarketMod.saveTeamData();
        }
    }

    private void setNodeIfAbsent(String nodeId) {
        String previous = TownMarketMod.teamStore().dialogueNodes.putIfAbsent(
                dialogueKey,
                nodeId
        );
        if (previous == null) {
            TownMarketMod.saveTeamData();
        }
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        clicked(id, 0, ContainerInput.PICKUP, player);
        return true;
    }

    private void clear() {
        for (int slot = 0; slot < 54; slot++) {
            container.setItem(slot, ItemStack.EMPTY);
        }
        container.setItem(53, named(Items.BARRIER, "关闭", "结束对话。"));
    }

    private void option(
            int slot,
            net.minecraft.world.item.Item icon,
            String name,
            String description
    ) {
        container.setItem(slot, named(icon, name, description));
    }

    private void flush() {
        container.setChanged();
        broadcastChanges();
    }

    private static ItemStack named(
            net.minecraft.world.item.Item icon,
            String name,
            String... lore
    ) {
        ItemStack stack = new ItemStack(icon);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name)
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
        }
        stack.set(DataComponents.LORE, new ItemLore(lines));
        return stack;
    }

    @Override
    public boolean stillValid(Player player) {
        return player == this.player && !player.isRemoved();
    }
}
