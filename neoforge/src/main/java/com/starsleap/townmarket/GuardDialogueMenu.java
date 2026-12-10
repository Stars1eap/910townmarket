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

public final class GuardDialogueMenu extends TownMarketMenu {
    public static final String GUARD_TAG = "townmarket910_guard";
    private final ServerPlayer player;
    private final SimpleContainer container;
    private final MarketGuard guard;
    private final TownCharacters.Character character;
    static final String PATROL_NAME = "910菜市场巡逻队";
    static final String PATROL_ID = "town_patrol";
    private final boolean captain;
    private final boolean patrol;
    private boolean responded;
    private TownWorkPlan workOffer;

    private GuardDialogueMenu(
            int id,
            Inventory inventory,
            SimpleContainer container,
            ServerPlayer player,
            MarketGuard guard
    ) {
        super(id, inventory, container);
        this.player = player;
        this.container = container;
        this.guard = guard;
        this.character = TownCharacters.guard(guard);
        this.captain = guard.role().endsWith(MarketGuard.CAPTAIN_SUFFIX);
        this.patrol = isPatrol(guard);
        rebuildIntro();
    }

    static void open(ServerPlayer player, MarketGuard guard) {
        if (!TownVisits.requireRegistration(player) || !canTalk(player, guard)) return;
        boolean patrol = isPatrol(guard);
        TownVisits.meetPerson(player, patrol ? PATROL_ID : guard.getStringUUID(),
                patrol ? PATROL_NAME : TownCharacters.guardName(guard), patrol ? PATROL_ID : "guard");
        SimpleContainer container = new SimpleContainer(54);
        String portrait = guard.holdsGuardBow() ? "archer" : "guard";
        if (guard.skinVariant() != 0) portrait += "_" + guard.skinVariant();
        if (patrol) portrait = "patrol";
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new GuardDialogueMenu(
                        id,
                        inventory,
                        container,
                        player,
                        guard
                ),
                Component.literal("townmarket910:dialogue_guard|" + portrait)
        ));
    }

    private static boolean isPatrol(MarketGuard guard) {
        return !guard.isRegistrar() && guard.role().contains("巡逻");
    }

    private String speaker() { return patrol ? PATROL_NAME : TownCharacters.guardName(guard); }
    private String contact() { return patrol ? PATROL_ID : guard.getStringUUID(); }

    private void rebuildIntro() {
        responded = false;
        clear();
        container.setItem(4, named(
                Items.IRON_HELMET,
                speaker(),
                TownVisits.acquaintanceLine(player, contact(), "“" + character.greeting() + "”",
                        "“又是你。等我数完这一轮岗，就能聊两句。”")
        ));
        if (patrol) {
            var profile = TownVisits.profile(player);
            container.setItem(4, named(Items.IRON_HELMET, PATROL_NAME, "“不论你在哪一班遇见我们，换岗簿都是同一本。”",
                    "巡逻队好感 " + profile.affinity(profile.person(PATROL_ID))));
        }
        option(10, Items.BOOK, patrol ? "巡逻队怎么换岗？" : character.work().question(), "打听这一带的守备工作。");
        option(11, Items.COMPASS, "该怎么去市政厅？", "请守卫指路。");
        option(12, Items.WRITABLE_BOOK, patrol ? "聊聊雾夜的换岗记号" : character.past().question(), "听听守卫记得最清楚的那一次值勤。");
        option(15, Items.NAME_TAG, patrol ? "巡完这一轮之后呢？" : TownCharacters.offDuty(guard).question(), "聊聊换班之后的生活。");
        option(13, Items.CAKE, "送上一份礼物",
                hasGiftToday() ? "今天已经送过礼物，守卫记得你的心意。" :
                        "送出一件高价值物资，每天只能赠送一次。");
        if (captain || patrol) option(14, Items.COMPASS, "问问巡逻和进城路线", "查看城门、市政厅和守备岗位。");
        workOffer = patrol ? TownWorkOrders.offer(player, PATROL_ID) : null;
        if (workOffer != null) option(16, Items.WRITABLE_BOOK, workOffer.title + " · " + workOffer.action, "南北门与主街巡逻队共用验收进度。");
        String role = errandRole();
        String errand = TownErrands.option(player, role);
        if (errand != null) option(17, Items.PAPER, errand, "个人委托 · 各巡逻队共用同一档案。");
        flush();
    }

    private String errandRole() {
        return guard.isRegistrar() ? "gatekeeper" : patrol ? PATROL_ID : captain ? "captain" : "";
    }

    private void respond(int option) {
        responded = true;
        clear();
        String response = switch (option) {
            case 10 -> patrol ? "南北门的巡队各看本侧来路，进门后由主街队接过下一段。" : character.work().reply();
            case 11 -> TownVisits.registered(player)
                    ? "沿主路进入中央广场，市政厅就在两座交易所中间。"
                    : "先" + MarketTownPlacement.registrationAdvice(player.level().getServer().overworld()) + "，再走主路去中央广场。";
            case 12 -> patrol ? "从前雾厚到看不见下一个灯口。自那以后，我们换岗一定留下书面记号。" : character.past().reply();
            case 13 -> "我收下你的心意。等我交班，我会把东西送到公共仓里。";
            case 15 -> patrol ? "换班就去喝水写巡簿。有人去休整，也有同一队的伙伴接着走。" : TownCharacters.offDuty(guard).reply();
            default -> throw new IllegalArgumentException("Unknown guard dialogue option: " + option);
        };
        int topic = switch (option) {
            case 10 -> 0;
            case 12 -> 1;
            case 15 -> 2;
            default -> -1;
        };
        boolean learned = topic >= 0 && TownVisits.discuss(player, contact(), topic);
        container.setItem(4, named(Items.IRON_HELMET, speaker(), learned
                ? new String[]{"“" + response + "”", patrol ? "新话题 · 巡逻队好感 +1" : "新话题 · 个人好感 +1"} : new String[]{"“" + response + "”"}));
        option(10, Items.ARROW, "继续交谈", "回到话题列表。");
        flush();
    }

    private void option(int slot, net.minecraft.world.item.Item icon, String name, String lore) {
        container.setItem(slot, named(icon, name, lore));
    }

    private void clear() {
        for (int slot = 0; slot < 54; slot++) {
            container.setItem(slot, ItemStack.EMPTY);
        }
        container.setItem(53, named(Items.BARRIER, "关闭", "结束对话"));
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
    public void clicked(int slotId, int button, ContainerInput input, Player clickedPlayer) {
        if (!(clickedPlayer instanceof ServerPlayer serverPlayer) || !stillValid(clickedPlayer)) {
            return;
        }
        if (slotId == 53) {
            serverPlayer.closeContainer();
        } else if (responded) {
            if (slotId == 10) rebuildIntro();
        } else if (slotId == 10 || slotId == 11 || slotId == 12 || slotId == 15) {
            respond(slotId);
        } else if (slotId == 13) {
            giveGift();
        } else if (slotId == 16 && patrol && workOffer != null) {
            responded = true;
            clear();
            container.setItem(4, named(Items.WRITABLE_BOOK, PATROL_NAME, TownWorkOrders.act(player, PATROL_ID, PATROL_ID, workOffer).toArray(String[]::new)));
            option(10, Items.ARROW, "继续交谈", "回到巡逻队页面。");
            flush();
        } else if (slotId == 17 && !errandRole().isEmpty()) {
            String role = errandRole();
            var lines = TownErrands.act(player, role);
            if (lines.isEmpty()) return;
            responded = true;
            clear();
            container.setItem(4, named(Items.WRITABLE_BOOK, TownErrands.title(role), lines.toArray(String[]::new)));
            option(10, Items.ARROW, "继续交谈", "回到守备页面。");
            flush();
        } else if (slotId == 14 && (captain || patrol)) {
            player.sendSystemMessage(Component.literal(TownNpcServices.use(player, "captain")));
            TownJournalMenu.open(player, 13);
        }
    }

    private void giveGift() {
        if (hasGiftToday()) {
            player.sendSystemMessage(Component.literal(
                    "守卫已经收过今天的礼物了。"
            ).withStyle(ChatFormatting.YELLOW));
            return;
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            net.minecraft.resources.Identifier id =
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id == null || !TownMarketMod.isVendorDonatable(id.toString())) {
                continue;
            }
            double gain = VendorReputation.giftGain(id.toString());
            double progress = TownMarketMod.vendorProgress(player) + gain;
            TownMarketMod.teamStore().vendorContributions.put(
                    player.getUUID().toString(),
                    Math.min(VendorContribution.REQUIRED, progress)
            );
            TownMarketMod.teamStore().guardGiftDays.put(
                    player.getUUID().toString(),
                    currentDay()
            );
            stack.shrink(1);
            if (stack.isEmpty()) {
                player.getInventory().setItem(slot, ItemStack.EMPTY);
            }
            TownMarketMod.saveTeamData();
            player.sendSystemMessage(Component.literal(
                    "守卫收下了礼物。菜市场贡献 +"
                            + String.format(java.util.Locale.ROOT, "%.1f", gain)
            ).withStyle(ChatFormatting.GREEN));
            respond(13);
            return;
        }
        player.sendSystemMessage(Component.literal(
                "背包里没有适合送给守卫的高价值物资。"
        ).withStyle(ChatFormatting.RED));
    }

    private boolean hasGiftToday() {
        Long day = TownMarketMod.teamStore().guardGiftDays.get(player.getUUID().toString());
        return day != null && day == currentDay();
    }

    private long currentDay() {
        return player.level().getGameTime() / 24000L;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (player instanceof ServerPlayer serverPlayer) {
            clicked(id, 0, ContainerInput.PICKUP, serverPlayer);
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return player == this.player && canTalk(this.player, guard);
    }

    private static boolean canTalk(ServerPlayer player, MarketGuard guard) {
        return TownVisits.registered(player) && player.isAlive() && !player.isSpectator() && guard.isAlive()
                && player.level() == guard.level() && player.distanceToSqr(guard) <= 36;
    }
}
