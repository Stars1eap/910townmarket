package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class TownVisits {
    private static final int WARNING_TICKS = 160;
    private static final Map<UUID, Long> WARNED = new HashMap<>();
    private static final List<String> PEOPLE = List.of("vendor", "registrar", "guard", GuardDialogueMenu.PATROL_ID, "gatekeeper", "captain",
            "innkeeper", "baker", "fisher", "gardener", "blacksmith", "quartermaster", "priest", "guildmaster",
            "steward", "airship", "bridgekeeper", "lamplighter", "resident", "tavern_drinker");

    private TownVisits() {}

    static TownVisitProfile profile(ServerPlayer player) {
        return TownMarketMod.teamStore().visitor(player.getUUID());
    }

    static boolean registered(ServerPlayer player) {
        return profile(player).identity() != null;
    }

    static void meet(ServerPlayer player, String role) {
        if (profile(player).meet(role)) {
            TownMarketMod.saveTeamData();
            if (role.equals("vendor")) sync(player, TownVisitPayload.SYNC_ONLY);
        }
    }

    static void meetPerson(ServerPlayer player, String key, String name, String role) {
        meet(player, role);
        if (profile(player).meetPerson(key, name, role)) TownMarketMod.saveTeamData();
    }

    static boolean discuss(ServerPlayer player, String key, int topic) {
        if (!profile(player).discuss(key, topic)) return false;
        TownMarketMod.saveTeamData();
        return true;
    }

    static String acquaintanceLine(ServerPlayer player, String key, String fallback, String familiar) {
        var person = profile(player).person(key);
        if (person == null || person.topics() == 0) return fallback;
        return familiar + " · 好感 " + profile(player).affinity(person);
    }

    static void sync(ServerPlayer player, int notice) {
        PacketDistributor.sendToPlayer(player, new TownVisitPayload(profile(player).knows("vendor"), notice));
    }

    static void clear() {
        WARNED.clear();
    }

    static void forgetWarning(UUID player) {
        WARNED.remove(player);
    }

    static void checkEntry(ServerLevel level, ServerPlayer player) {
        if (player.level() != level || player.isCreative() || player.isSpectator() || !player.isAlive()
                || registered(player) || !TownDefense.withinTown(level, player.blockPosition())) {
            forgetWarning(player.getUUID());
            return;
        }
        if (WARNED.putIfAbsent(player.getUUID(), level.getGameTime()) == null) {
            player.sendSystemMessage(Component.literal("城防卫兵：请先退出城墙范围，"
                    + MarketTownPlacement.registrationAdvice(level) + "！")
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    static boolean trespassing(ServerLevel level, ServerPlayer player) {
        var firstWarning = WARNED.get(player.getUUID());
        return firstWarning != null && level.getGameTime() - firstWarning >= WARNING_TICKS && !registered(player);
    }

    static boolean canRegister(ServerPlayer player, MarketGuard registrar) {
        return registrar.isAlive() && registrar.isRegistrar() && player.isAlive() && !player.isSpectator()
                && player.level() == registrar.level() && player.distanceToSqr(registrar) <= 64;
    }

    static void openRegistration(ServerPlayer player, MarketGuard registrar) {
        if (!canRegister(player, registrar)) return;
        meetPerson(player, registrar.getStringUUID(), TownCharacters.guardName(registrar), MarketGuard.GATE_REGISTRAR.equals(registrar.role()) ? "gate_registrar" : "registrar");
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> new RegistrationMenu(id, inventory, registrar),
                Component.literal("townmarket910:dialogue_guard|registration")));
    }

    static void openJournal(ServerPlayer player) {
        var profile = profile(player);
        if (!profile.knows("vendor")) return;
        SimpleContainer entries = new SimpleContainer(TownMarketMenu.DISPLAY_SLOTS);
        var team = ProcurementService.team(player);
        long contribution = team == null ? 0 : team.procurement.contribution();
        var identity = profile.identity();
        entries.setItem(0, entry(Items.WRITTEN_BOOK, "910 菜市场好感", "访客 " + (identity == null ? "未登记" : identity.title),
                "个人初始好感 " + (identity == null ? 0 : identity.standing) + "  ·  团队采购贡献 " + contribution));
        var contacts = profile.acquaintances();
        int slot = 1;
        for (String role : PEOPLE) {
            var contact = contacts.stream().filter(person -> person.role().equals(role)).findFirst();
            int affinity = contact.map(profile::affinity).orElseGet(() -> profile.affinity(role));
            entries.setItem(slot++, affinity < 0 ? entry(Items.PAPER, "？ 未知")
                    : entry(Items.NAME_TAG, contact.map(TownVisitProfile.Acquaintance::name).orElseGet(() -> personName(role)),
                    "好感 " + affinity));
        }
        var added = new java.util.HashSet<>(PEOPLE);
        for (var contact : contacts) {
            if (added.remove(contact.role())) continue;
            if (slot >= entries.getContainerSize()) break;
            entries.setItem(slot++, entry(Items.NAME_TAG, contact.name(), "好感 " + profile.affinity(contact)));
        }
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> new TownMarketMenu(id, inventory, entries),
                Component.literal("townmarket910:people_journal")));
    }

    private static String personName(String role) {
        return switch (role) {
            case "vendor" -> "阿玖";
            case "gate_registrar" -> "城门登记门卫";
            case "registrar" -> "边境登记官";
            case "guard" -> "城防卫兵";
            case "resident" -> "城镇居民";
            case "tavern_drinker" -> "酒馆旅客";
            default -> TownNpcServices.title(role);
        };
    }

    private static ItemStack entry(Item icon, String name, String... details) {
        ItemStack stack = new ItemStack(icon);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        stack.set(DataComponents.LORE, new ItemLore(java.util.Arrays.stream(details)
                .map(line -> (Component) Component.literal(line)).toList()));
        return stack;
    }

    private static final class RegistrationMenu extends TownMarketMenu {
        private final MarketGuard registrar;
        private boolean tellingStory;

        RegistrationMenu(int id, Inventory inventory, MarketGuard registrar) {
            super(id, inventory, new SimpleContainer(DISPLAY_SLOTS));
            this.registrar = registrar;
            showRegistration((ServerPlayer) inventory.player);
        }

        private void showRegistration(ServerPlayer player) {
            var identity = profile(player).identity();
            String greeting = TownCharacters.northRegistrar(registrar)
                    ? "北边的车要先核名册。请报来意，我来登记。"
                    : "走累了吧？先把来意告诉我，写完名字就可以进城。";
            display.setItem(4, entry(Items.WRITABLE_BOOK, TownCharacters.guardName(registrar),
                    identity == null ? greeting : "登记簿上已有你的名字。" + identity.welcome));
            boolean gate = MarketGuard.GATE_REGISTRAR.equals(registrar.role());
            display.setItem(15, entry(Items.BOOK, gate ? "为什么在城门登记？" : "这里为什么设登记站？",
                    gate ? "听听门卫记得的往事。" : "听听登记官记得的往事。"));
            if (identity == null) {
                var choices = TownVisitProfile.Identity.values();
                for (int i = 0; i < choices.length; i++) {
                    var choice = choices[i];
                    display.setItem(10 + i, entry(Items.NAME_TAG, choice.title, choice.welcome,
                            "城镇初始好感 +" + choice.standing));
                }
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return player instanceof ServerPlayer serverPlayer && canRegister(serverPlayer, registrar);
        }

        @Override
        public boolean clickMenuButton(Player player, int id) {
            if (!(player instanceof ServerPlayer serverPlayer) || !stillValid(player)) return false;
            if (id == 53) {
                serverPlayer.closeContainer();
                return true;
            }
            if (id == 15) {
                tellingStory = !tellingStory;
                for (int slot = 10; slot <= 15; slot++) display.setItem(slot, ItemStack.EMPTY);
                if (tellingStory) {
                    discuss(serverPlayer, registrar.getStringUUID(), 0);
                    String story = TownCharacters.northRegistrar(registrar)
                            ? "北门灯灭那晚，我把排队的车夫和孩子分开记，省得有人走丢。后来伊森留在城门管换灯，我把名册带到哨塔。"
                            : "北门封了一会儿，车全绕到南边。我把自己的凳子搬去田边给赶车人歇脚。第二天阿玖来看，那儿就成了登记站。";
                    if (MarketGuard.GATE_REGISTRAR.equals(registrar.role())) {
                        story = TownCharacters.northRegistrar(registrar)
                                ? "北门换灯那晚，城里人打着灯接车。我就把名册挪到门旁，既照得见字，也不耽误进出。"
                                : "南路下雨时车多。登记放在门旁，赶车的人不用绕路，巡逻队也能从主路过去。";
                    }
                    display.setItem(4, entry(Items.BOOK, TownCharacters.guardName(registrar), story));
                    display.setItem(15, entry(Items.ARROW, "返回登记", "回到访客名册。"));
                } else {
                    showRegistration(serverPlayer);
                }
                broadcastChanges();
                return true;
            }
            if (tellingStory) return false;
            var choices = TownVisitProfile.Identity.values();
            if (id < 10 || id >= 10 + choices.length) return false;
            var choice = choices[id - 10];
            if (!profile(serverPlayer).register(choice)) return false;
            forgetWarning(serverPlayer.getUUID());
            TownMarketMod.saveTeamData();
            serverPlayer.sendSystemMessage(Component.literal(TownCharacters.guardName(registrar) + " · 已登记为" + choice.title + "。" + choice.welcome)
                    .withStyle(ChatFormatting.GREEN));
            serverPlayer.closeContainer();
            return true;
        }
    }
}
