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
    private final ServerPlayer player;
    private final SimpleContainer container;
    private final String residentName;
    private final boolean special;
    private final String role;
    private final String dialogueKey;
    private final Entity resident;
    private final TownCharacters.Character character;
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
                ? "910 菜市场居民"
                : residentName;
        this.special = special;
        this.role = role == null || role.isBlank() ? "resident" : role;
        this.resident = resident;
        this.character = TownCharacters.resident(resident, this.role);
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
        if (!TownVisits.requireRegistration(player) || !canTalkTo(player, resident)) {
            return;
        }
        TownVisits.meetPerson(player, resident.getStringUUID(), residentName, special ? role : "resident");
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

    private ServerStory.Offer storyOffer;
    private TownWorkPlan workOffer;
    private ServerStory.WarehouseOffer warehouseOffer;
    private ServerStory.NightOffer nightOffer;

    private void rebuildRoot() {
        replied = false;
        setNodeIfAbsent("resident:root");
        clear();
        var profile = ServerStoryResidents.forRole(role);
        if (profile != null) container.setItem(4, named(profile.prop(), residentName,
                ServerStory.residentLine(player, profile, false)));
        else container.setItem(4, named(Items.EMERALD, residentName,
                TownVisits.acquaintanceLine(player, resident.getStringUUID(),
                        "“" + character.greeting() + "”", "“" + TownCharacters.familiar(resident, role) + "”")));
        topicOption(10, character.work());
        String errand = errandOption();
        if (errand != null) {
            option(11, Items.WRITABLE_BOOK, errand, "查看委托要求和报酬。");
            topicOption(16, character.past());
        } else {
            topicOption(11, character.past());
        }
        String story = storyOption();
        if (story != null) {
            option(12, Items.LANTERN, story, TownStory.TITLE);
            topicOption(17, TownCharacters.personal(resident, role));
        } else {
            topicOption(12, TownCharacters.personal(resident, role));
        }
        option(13, Items.COMPASS, "告辞", "结束交谈。");
        String chapter = special ? TownChapterDialogue.option(player, role) : null;
        if (chapter != null) {
            option(18, Items.WRITABLE_BOOK, chapter, TownChapterDialogue.description(player, role));
        }
        workOffer = special ? TownWorkOrders.offer(player, role) : null;
        if (workOffer != null) option(27, Items.WRITABLE_BOOK, workOffer.title + " · " + workOffer.action,
                "镇民委托 · 与 Friend 供货和普通职业委托分开记录。");
        storyOffer = special ? ServerStory.offer(player, role, resident.blockPosition()) : null;
        if (storyOffer != null) {
            if (ServerStory.choice(storyOffer)) {
                option(21, ModItems.INN_RIVERFISH_MEAL.get(), "选择暖汤", ServerStory.label(storyOffer));
                option(22, ModItems.NIGHT_MARKET_PASTRY.get(), "选择果点", ServerStory.label(storyOffer));
            } else {
                option(21, Items.WRITABLE_BOOK, ServerStory.label(storyOffer), ServerStory.detail(storyOffer));
                if (ServerStory.canRevise(storyOffer)) option(22, Items.PAPER, "改选试卖品", "重新验收试卖备货，改选时不会扣料。");
            }
        }
        var exhibit = special && role.equals("innkeeper") ? ServerStory.exhibit(player) : null;
        if (exhibit != null) option(26, exhibit.item(), "查看旅店展台 · " + exhibit.title(), "只读查看签收商品和开市轮次，不会扣料或发货。");
        warehouseOffer = ServerStory.warehouseOffer(player, storyOffer);
        if (warehouseOffer != null) option(25, Items.BARREL, "从团队授权 AE 仓提交果箱单", ServerStory.warehouseDetail(warehouseOffer));
        nightOffer = special ? ServerStory.nightOffer(player, role, resident.blockPosition()) : null;
        if (nightOffer != null) {
            String theme = nightOffer.period().theme().title();
            if (nightOffer.open()) {
                option(23, Items.LANTERN, theme + " · 路线一", "确认交付 · " + ServerStory.nightRoute(nightOffer, false));
                option(24, Items.BARREL, theme + " · 路线二", "确认交付 · " + ServerStory.nightRoute(nightOffer, true));
            } else option(23, Items.PAPER, theme + " · 查看账单状态", "只读查看，不会收取材料。");
        }
        if (specialFriendPost()) {
            option(19, ModItems.INN_RIVERFISH_MEAL.get(), SpecialFriend.option(player), SpecialFriend.TITLE);
            if (SpecialFriend.hasSecondReply(player)) option(20, Items.BOOK, "问问送餐以后", "送餐回访 · 记入手册");
        }
        if (special) {
            option(14, roleIcon(), TownNpcServices.optionLabel(role), TownNpcServices.description(role));
            if (TownMarketMod.procurementEnabled() && TownCounter.hasShop(role)) {
                option(15, Items.EMERALD, "查看" + TownNpcServices.title(role) + "的货架", "本地报价随市场变化，商品按全镇好感度开放。");
            }
        } else if (!TownNpcLoader.visitorPosts(player).isEmpty()) {
            option(14, Items.COMPASS, "问问镇内怎么走", "查看已生成的公共岗位。");
        }
        flush();
    }

    private void topicOption(int slot, TownCharacters.Topic topic) {
        option(slot, Items.BOOK, topic.question(), "和这位镇民聊聊。");
    }

    private void discuss(int index, TownCharacters.Topic topic) {
        boolean learned = TownVisits.discuss(player, resident.getStringUUID(), index);
        String reply = "“" + topic.reply() + "”";
        showReply(Items.BOOK, topic.question(), learned ? List.of(reply, "新话题 · 个人好感 +1") : List.of(reply));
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
                discuss(0, character.work());
            }
        } else if (slotId == 11 && !replied) {
            if (errandOption() != null) {
                showReply(Items.WRITABLE_BOOK, TownErrands.title(role), TownErrands.act(player, role));
            } else {
                discuss(1, character.past());
            }
        } else if (slotId == 12 && !replied) {
            if (storyOption() != null) {
                tellStory();
            } else {
                discuss(2, TownCharacters.personal(resident, role));
            }
        } else if (slotId == 16 && !replied && errandOption() != null) {
            discuss(1, character.past());
        } else if (slotId == 17 && !replied && storyOption() != null) {
            discuss(2, TownCharacters.personal(resident, role));
        } else if (slotId == 18 && !replied && special) {
            showReply(Items.WRITABLE_BOOK, TownChapterDialogue.TITLE,
                    TownChapterDialogue.talk(player, role, resident.getStringUUID()));
        } else if (slotId == 26 && !replied && special && role.equals("innkeeper")) {
            var exhibit = ServerStory.exhibit(player);
            if (exhibit != null && ServerStory.viewExhibit(player, resident.blockPosition()))
                showReply(exhibit.item(), exhibit.title(), exhibit.lines());
        } else if (slotId == 27 && !replied && workOffer != null) {
            showReply(Items.WRITABLE_BOOK, workOffer.title,
                    TownWorkOrders.act(player, role, resident.getStringUUID(), workOffer));
        } else if (slotId == 25 && !replied && warehouseOffer != null) {
            showReply(Items.BARREL, "果箱单 · 团队授权 AE 仓", ServerStory.fulfillWarehouse(player, role, resident.blockPosition(), warehouseOffer));
        } else if ((slotId == 23 || slotId == 24) && !replied && nightOffer != null) {
            showReply(Items.LANTERN, nightOffer.period().theme().title(),
                    nightOffer.open() ? ServerStory.deliverNight(player, role, resident.blockPosition(), nightOffer, slotId == 24)
                            : ServerStory.nightStatus(nightOffer));
        } else if (slotId == 22 && !replied && ServerStory.canRevise(storyOffer)) {
            showReply(Items.PAPER, "试卖品", ServerStory.revise(player, role, resident.blockPosition(), storyOffer));
        } else if ((slotId == 21 || slotId == 22 && ServerStory.choice(storyOffer)) && !replied && storyOffer != null) {
            showReply(Items.WRITABLE_BOOK, ServerStory.label(storyOffer),
                    ServerStory.act(player, role, resident.blockPosition(), storyOffer, slotId == 22 ? "pastry" : "soup"));
        } else if (slotId == 19 && !replied && specialFriendPost()) {
            showReply(ModItems.INN_RIVERFISH_MEAL.get(), SpecialFriend.TITLE, SpecialFriend.talk(player, role, resident.blockPosition()));
        } else if (slotId == 20 && !replied && specialFriendPost() && SpecialFriend.hasSecondReply(player)) {
            showReply(Items.BOOK, "送餐后记", SpecialFriend.secondReply(player, role));
        } else if (slotId == 14 && !replied) {
            if (special) performService();
            else if (!TownNpcLoader.visitorPosts(player).isEmpty()) TownJournalMenu.open(player, 13);
        } else if (slotId == 15 && !replied && special && TownCounter.hasShop(role)
                && TownMarketMod.procurementEnabled()) {
            MarketMenu.openCounter(player, new TownCounter(resident, role), false);
        } else if (slotId == 13 || slotId == 53) {
            player.closeContainer();
        }
    }

    private boolean specialFriendPost() {
        if (!special || !(role.equals("innkeeper") || role.equals("vendor"))) return false;
        return SpecialFriend.atPost(player, role, resident.blockPosition());
    }

    private void performService() {
        replied = true;
        setNode("resident:service:" + role);
        int page = TownNpcServices.journalPage(role);
        if (page >= 0) {
            TownJournalMenu.open(player, page);
            return;
        }
        String message = TownNpcServices.use(player, role);
        TownNpcServices.message(player, role, message);
        clear();
        container.setItem(4, named(
                Items.EMERALD,
                residentName,
                message,
                "“有事再来找我。”"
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

    boolean talkingTo(Entity entity) { return resident == entity; }

    @Override
    public boolean stillValid(Player player) {
        return player == this.player && canTalkTo(this.player, resident);
    }

    private static boolean canTalkTo(ServerPlayer player, Entity resident) {
        return TownVisits.registered(player) && !player.isRemoved() && resident.isAlive() && player.level() == resident.level()
                && player.distanceToSqr(resident) <= 64;
    }
}
