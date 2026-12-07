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
    private static final List<String> INTROS = List.of(
            "站住。你来 910 占领地有什么目的？",
            "帽子压低，手别乱碰。这里是 910 的地盘。",
            "陌生面孔。别在市场周围惹事，明白吗？",
            "你可以走，可以看，但不要说谎，也不要捣乱。"
    );

    private final ServerPlayer player;
    private final SimpleContainer container;
    private final String intro;
    private final boolean checkpoint;
    private boolean responded;

    private GuardDialogueMenu(
            int id,
            Inventory inventory,
            SimpleContainer container,
            ServerPlayer player,
            boolean checkpoint
    ) {
        super(id, inventory, container);
        this.player = player;
        this.container = container;
        this.checkpoint = checkpoint;
        this.intro = checkpoint ? "前面是 910 城镇。来赶集、交货，还是借路？"
                : INTROS.get(player.level().getRandom().nextInt(INTROS.size()));
        rebuildIntro();
    }

    public static void open(ServerPlayer player, boolean archer, boolean checkpoint) {
        SimpleContainer container = new SimpleContainer(54);
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new GuardDialogueMenu(
                        id,
                        inventory,
                        container,
                        player,
                        checkpoint
                ),
                Component.literal(archer ? "townmarket910:dialogue_guard|archer" : "townmarket910:dialogue_guard")
        ));
    }

    private void rebuildIntro() {
        responded = false;
        clear();
        container.setItem(4, named(
                Items.IRON_HELMET,
                "910 守备队",
                "守卫盯着你，手始终没有离开武器。",
                "“" + intro + "”"
        ));
        option(10, Items.EMERALD, "说明来意",
                checkpoint ? "说明你要进城赶集或交货。" : "告诉守卫你是为了黑市交易而来。");
        option(11, Items.COMPASS, "只是路过",
                checkpoint ? "询问怎样经过关卡。" : "表示自己只是经过这个村庄。");
        option(12, Items.BARRIER, "保持沉默",
                "不回答问题，等待对方继续。");
        option(13, Items.CAKE, "送上一份礼物",
                hasGiftToday() ? "今天已经送过礼物，守卫记得你的心意。" :
                        "送出一件高价值物资，每天只能赠送一次。");
        flush();
    }

    private void respond(int option) {
        responded = true;
        clear();
        String response = switch (option) {
            case 10 -> checkpoint ? "“沿灯笼大道走进城门，跟着市集路牌。交货去公会大厅。”"
                    : "“阿九的客人？那就守规矩。交易找掮客，别碰居民的箱子。”";
            case 11 -> checkpoint ? "“可以通行。麦田里有人干活，走石路就好。”"
                    : "“最好如此。旗帜和披风你看到了，就该知道这里谁说了算。”";
            case 13 -> "“有心了。礼物我收下，但别指望用几块金子买通守卫。”";
            default -> "“沉默也算回答。记住，手上沾了麻烦，我会先找到你。”";
        };
        container.setItem(4, named(
                Items.IRON_HELMET,
                "910 守备队",
                "守卫短暂打量了你。",
                "“" + response + "”"
        ));
        option(10, Items.ARROW, "结束对话",
                "离开守卫的盘问。");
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
        if (!(clickedPlayer instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (responded && (slotId == 10 || slotId == 14)) {
            player.closeContainer();
        } else if (slotId == 10 || slotId == 11 || slotId == 12) {
            respond(slotId);
        } else if (slotId == 13) {
            giveGift();
        } else if (slotId == 53) {
            serverPlayer.closeContainer();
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
        return player == this.player && !player.isRemoved();
    }
}
