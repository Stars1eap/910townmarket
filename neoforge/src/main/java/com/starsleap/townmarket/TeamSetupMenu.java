package com.starsleap.townmarket;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

public final class TeamSetupMenu extends TownMarketMenu {
    private MarketGuard registrar;
    private TownVisitProfile.Identity identity;
    private String teamId;

    static void openAtGate(ServerPlayer player, MarketGuard registrar, TownVisitProfile.Identity identity) {
        var team = ProcurementService.team(player);
        String name = team == null ? "" : team.name;
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> {
            var menu = new TeamSetupMenu(id, inventory, new SimpleContainer(DISPLAY_SLOTS));
            menu.registrar = registrar;
            menu.identity = identity;
            menu.teamId = team == null ? null : team.id;
            return menu;
        }, Component.literal("910菜市场 · 欢迎|gate|" + name)));
    }

    boolean interviewing(ServerPlayer player, MarketGuard guard) {
        return registrar == guard && stillValid(player);
    }

    void submit(ServerPlayer player, GateTeamPayload payload) {
        if (payload.menuId() != containerId || !stillValid(player)) return;
        if (registrar == null) {
            TeamCommands.createTeam(player, payload.name());
            return;
        }
        if (!TownVisits.eligible(player, identity)) return;
        var team = ProcurementService.team(player);
        if (!java.util.Objects.equals(teamId, team == null ? null : team.id)) {
            reject(player, "团队归属已变化，请重新与门卫交谈。");
            player.closeContainer();
            return;
        }
        String name = payload.name().strip();
        if (team == null && !TeamCommands.validTeamName(name)) {
            reject(player, "团队名需为 2–16 个字母、汉字、数字、下划线或短横线。");
            return;
        }
        if (team == null && TownMarketMod.teamStore().nameExists(name, null)) {
            reject(player, "这个队名已经有人用了，换一个。");
            return;
        }
        if (!TownMarketMod.finishGateRegistration(player, identity, name)) {
            reject(player, "名册没有写入，请稍后重试，尚未放行。");
            return;
        }
        TownVisits.meetPerson(player, registrar.getStringUUID(), TownCharacters.guardName(registrar), "gate_registrar");
        TownVisits.forgetWarning(player.getUUID());
        player.sendSystemMessage(Component.literal(TownCharacters.guardName(registrar) + "：登记完毕，欢迎「"
                + TownMarketMod.marketFor(player).name + "」入城！身份：" + identity.gateTitle()
                + " · 初始好感 +" + identity.gateAffinity()).withStyle(net.minecraft.ChatFormatting.GREEN));
        if (TownWorkOrders.offer(player, "vendor") == TownWorkPlan.INTRO) {
            player.sendSystemMessage(Component.literal("第一站：沿主路到中央市政厅，找阿玖接第一单。"
                    + TownStory.destination(player, "vendor")).withStyle(net.minecraft.ChatFormatting.GOLD));
        }
        player.closeContainer();
    }

    private static void reject(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal("门卫：" + message).withStyle(net.minecraft.ChatFormatting.RED));
    }

    private TeamSetupMenu(int id, Inventory inventory, SimpleContainer container) {
        super(id, inventory, container);
    }

    public static void open(ServerPlayer player) {
        if (!TownVisits.requireRegistration(player)) return;
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, ignored) -> new TeamSetupMenu(
                        id,
                        inventory,
                        new SimpleContainer(54)
                ),
                Component.literal("910菜市场 · 欢迎")
        ));
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player player) {
        if (slotId == 53 && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.closeContainer();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player instanceof ServerPlayer serverPlayer && !player.isRemoved()
                && (registrar == null ? TownVisits.registered(serverPlayer)
                        : !TownVisits.registered(serverPlayer) && TownVisits.canRegister(serverPlayer, registrar));
    }
}
