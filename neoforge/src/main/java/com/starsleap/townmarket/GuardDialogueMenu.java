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
    private final boolean captain;
    private boolean responded;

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
        rebuildIntro();
    }

    static void open(ServerPlayer player, MarketGuard guard) {
        if (!canTalk(player, guard)) return;
        TownVisits.meetPerson(player, guard.getStringUUID(), TownCharacters.guardName(guard), "guard");
        SimpleContainer container = new SimpleContainer(54);
        String portrait = guard.holdsGuardBow() ? "archer" : "guard";
        if (guard.skinVariant() != 0) portrait += "_" + guard.skinVariant();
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

    private void rebuildIntro() {
        responded = false;
        clear();
        container.setItem(4, named(
                Items.IRON_HELMET,
                TownCharacters.guardName(guard),
                TownVisits.acquaintanceLine(player, guard.getStringUUID(), "“" + character.greeting() + "”",
                        "“又是你。等我数完这一轮岗，就能聊两句。”")
        ));
        option(10, Items.BOOK, character.work().question(), "打听这一带的守备工作。");
        option(11, Items.COMPASS, "该怎么去市政厅？", "请守卫指路。");
        option(12, Items.WRITABLE_BOOK, character.past().question(), "听听守卫记得最清楚的那一次值勤。");
        option(15, Items.NAME_TAG, TownCharacters.offDuty(guard).question(), "聊聊换班之后的生活。");
        option(13, Items.CAKE, "送上一份礼物",
                hasGiftToday() ? "今天已经送过礼物，守卫记得你的心意。" :
                        "送出一件高价值物资，每天只能赠送一次。");
        if (captain) option(14, Items.COMPASS, "问问巡逻和进城路线", "查看城门、市政厅和守备岗位。");
        flush();
    }

    private void respond(int option) {
        responded = true;
        clear();
        String response = switch (option) {
            case 10 -> character.work().reply();
            case 11 -> TownVisits.registered(player)
                    ? "沿主路进入中央广场，市政厅就在两座交易所中间。"
                    : "先" + MarketTownPlacement.registrationAdvice(player.level().getServer().overworld()) + "，再走主路去中央广场。";
            case 12 -> character.past().reply();
            case 13 -> "我收下你的心意。等我交班，我会把东西送到公共仓里。";
            case 15 -> TownCharacters.offDuty(guard).reply();
            default -> throw new IllegalArgumentException("Unknown guard dialogue option: " + option);
        };
        int topic = switch (option) {
            case 10 -> 0;
            case 12 -> 1;
            case 15 -> 2;
            default -> -1;
        };
        boolean learned = topic >= 0 && TownVisits.discuss(player, guard.getStringUUID(), topic);
        container.setItem(4, named(Items.IRON_HELMET, TownCharacters.guardName(guard), learned
                ? new String[]{"“" + response + "”", "新话题 · 个人好感 +1"} : new String[]{"“" + response + "”"}));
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
        } else if (slotId == 14 && captain) {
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
        return player.isAlive() && !player.isSpectator() && guard.isAlive()
                && player.level() == guard.level() && player.distanceToSqr(guard) <= 36;
    }
}
