package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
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
            "“阿九收账很精，可他从不在秤上骗人。这样的市场，住着心里踏实。”",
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
    private final String role;
    private final String dialogueKey;
    private final Entity resident;
    private boolean replied;

    private ResidentDialogueMenu(
            int id,
            Inventory inventory,
            SimpleContainer container,
            ServerPlayer player,
            String residentName,
            boolean special,
            String role,
            Entity resident
    ) {
        super(id, inventory, container);
        this.player = player;
        this.container = container;
        this.residentName = residentName == null || residentName.isBlank()
                ? "910城镇居民"
                : residentName;
        this.special = special;
        this.role = role == null || role.isBlank() ? "resident" : role;
        this.resident = resident;
        this.dialogueKey = player.getUUID() + "|" + resident.getStringUUID();
        rebuildRoot();
    }

    static void open(
            ServerPlayer player,
            String residentName,
            boolean special,
            String role,
            Entity resident
    ) {
        if (!canTalkTo(player, resident)) {
            return;
        }
        String portrait = special ? role : "resident";
        if (!special && resident instanceof TownResident townResident) {
            portrait = "resident_" + townResident.skinVariant();
        }
        SimpleContainer container = new SimpleContainer(54);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new ResidentDialogueMenu(
                        id,
                        inventory,
                        container,
                        player,
                        residentName,
                        special,
                        role,
                        resident
                ),
                Component.literal("townmarket910:dialogue_resident|" + portrait)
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
                        : special
                        ? "这位主城居民停下手里的工作，向你点了点头。"
                        : "镇民放下手里的活，朝你点了点头。",
                returning
                        ? "“又见面了。上回说的话，我还记得。今天想聊什么？”"
                        : "“客人？还是来赶集的？这条街现在可比从前像样多了。”"
        ));
        option(10, Items.BREAD, "市场现在怎么样？", "听听居民对菜市街的看法。");
        String errand = errandOption();
        if (errand != null) {
            option(11, Items.WRITABLE_BOOK, errand, "查看委托要求和报酬。");
        } else {
            option(11, Items.IRON_SWORD, "这里安全吗？", "问问守卫和城镇治安。");
        }
        String story = storyOption();
        if (story != null) {
            option(12, Items.LANTERN, story, TownStory.TITLE);
        } else {
            option(12, Items.CAKE, "你对以后有什么期待？", "聊聊居民对未来生活的向往。");
        }
        option(13, Items.COMPASS, "告辞", "结束交谈。");
        if (special) {
            option(14, roleIcon(), TownNpcServices.optionLabel(role),
                    "这是一项与主城建筑职能相关的日常服务。");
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
        option(10, Items.BOOK, "继续交谈", "返回话题列表。");
        option(13, Items.COMPASS, "结束对话", "向居民道别。");
        flush();
    }

    private String storyOption() {
        return special && MarketOutpostWorldgen.isCompact(player.level()) ? TownStory.option(player, role) : null;
    }

    private String errandOption() {
        return special ? TownErrands.option(player, role) : null;
    }

    private void tellStory() {
        List<String> lines = TownStory.advance(player, role);
        showReply(Items.LANTERN, TownStory.TITLE, lines);
    }

    private void showReply(net.minecraft.world.item.Item icon, String title, List<String> lines) {
        if (lines.isEmpty()) {
            rebuildRoot();
            return;
        }
        replied = true;
        clear();
        container.setItem(4, named(icon, residentName + " · " + title,
                lines.toArray(String[]::new)));
        option(10, Items.BOOK, "继续交谈", "返回话题列表。");
        option(13, Items.COMPASS, "告辞", "离开对话。");
        flush();
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player clickedPlayer) {
        if (!stillValid(clickedPlayer)) {
            return;
        }
        if (slotId == 10) {
            if (replied) {
                rebuildRoot();
            } else {
                setNode("resident:market");
                respond(MARKET_LINES);
            }
        } else if (slotId == 11 && !replied) {
            if (errandOption() != null) {
                showReply(Items.WRITABLE_BOOK, TownErrands.title(role), TownErrands.act(player, role));
            } else {
                setNode("resident:safety");
                respond(SAFETY_LINES);
            }
        } else if (slotId == 12 && !replied) {
            if (storyOption() != null) {
                tellStory();
            } else {
                setNode("resident:life");
                if (resident instanceof TownResident townResident && TownResident.isChildVariant(townResident.variant())) {
                    respond(List.of("“我想去风车上面看麦田。娘说站得够高，连城外的驿道都能看见。”",
                            "“我会帮家里把麦穗扎好。做完了就去找伙伴，看谁先跑到樱花池。”"));
                } else if (resident instanceof TownResident townResident && TownResident.isElderVariant(townResident.variant())) {
                    respond(List.of("“看着孩子在坊间跑来跑去，我就想给家门口添一张长凳，坐久一点。”",
                            "“我年轻时这里还只有磨坊和小路。如今每天要过两趟集，都认不齐摊主了。”"));
                } else {
                    respond(LIFE_LINES);
                }
            }
        } else if (slotId == 14 && special && !replied) {
            performService();
        } else if (slotId == 13 || slotId == 53) {
            player.closeContainer();
        }
    }

    private void performService() {
        replied = true;
        setNode("resident:service:" + role);
        String message = TownNpcServices.use(player, role);
        TownNpcServices.message(player, role, message);
        clear();
        container.setItem(4, named(
                Items.EMERALD,
                residentName,
                message,
                "“910 城会记住每一次往来。”"
        ));
        option(13, Items.COMPASS, "结束对话", "结束交谈。");
        flush();
    }

    private net.minecraft.world.item.Item roleIcon() {
        return switch (role) {
            case "blacksmith" -> Items.IRON_INGOT;
            case "guildmaster" -> ModItems.TOWN_TOKEN.get();
            case "fisher" -> Items.FISHING_ROD;
            case "innkeeper" -> Items.CAKE;
            case "quartermaster" -> Items.CHEST;
            case "priest" -> Items.GOLD_INGOT;
            case "captain" -> Items.IRON_SWORD;
            case "steward" -> Items.EMERALD;
            case "baker" -> Items.BREAD;
            case "gardener" -> Items.POPPY;
            case "airship" -> Items.FIREWORK_ROCKET;
            case "gatekeeper" -> Items.LANTERN;
            case "clerk" -> Items.WRITABLE_BOOK;
            default -> Items.EMERALD;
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
        return player == this.player && canTalkTo(this.player, resident);
    }

    private static boolean canTalkTo(ServerPlayer player, Entity resident) {
        return !player.isRemoved() && resident.isAlive() && player.level() == resident.level()
                && player.distanceToSqr(resident) <= 64;
    }
}
