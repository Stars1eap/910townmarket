package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.levelgen.Heightmap;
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
    private static final Map<UUID, Long> NEXT_QUESTION = new HashMap<>();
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
        NEXT_QUESTION.clear();
    }

    static void forgetWarning(UUID player) {
        WARNED.remove(player);
    }

    static void checkEntry(ServerLevel level, ServerPlayer player) {
        if (player.containerMenu instanceof RegistrationMenu registration && registration.stillValid(player)
                || player.containerMenu instanceof TeamSetupMenu setup && setup.stillValid(player)) {
            forgetWarning(player.getUUID());
            return;
        }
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
        return firstWarning != null && level.getGameTime() - firstWarning >= WARNING_TICKS && !registered(player)
                && !(player.containerMenu instanceof RegistrationMenu) && !(player.containerMenu instanceof TeamSetupMenu);
    }

    static boolean requireRegistration(ServerPlayer player) {
        if (registered(player)) return true;
        player.sendSystemMessage(Component.literal("你是谁？名册上没有你。先去城门找门卫登记，这里不接待未登记者。")
                .withStyle(ChatFormatting.RED));
        return false;
    }

    static void logout(UUID player) {
        forgetWarning(player);
        NEXT_QUESTION.remove(player);
    }

    static boolean interviewing(ServerPlayer player, MarketGuard registrar) {
        return player.containerMenu instanceof RegistrationMenu menu && menu.registrar == registrar
                && menu.stillValid(player)
                || player.containerMenu instanceof TeamSetupMenu setup && setup.interviewing(player, registrar);
    }

    static boolean shouldQuestion(ServerLevel level, ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !registered(player)
                && level.getGameTime() >= NEXT_QUESTION.getOrDefault(player.getUUID(), 0L)
                && !(player.containerMenu instanceof RegistrationMenu)
                && !(player.containerMenu instanceof TeamSetupMenu);
    }

    static boolean eligible(ServerPlayer player, TownVisitProfile.Identity choice) {
        boolean template = achieved(player, "townmarket910", "gate_netherite_template")
                || player.getStats().getValue(Stats.ITEM_PICKED_UP.get(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)) > 0
                || player.getInventory().contains(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        if (template) TownMarketMod.awardAdvancement(player, "gate_netherite_template", "obtain");
        return choice.eligible(template, achieved(player, "minecraft", "end/root"),
                achieved(player, "minecraft", "end/kill_dragon"));
    }

    private static boolean achieved(ServerPlayer player, String namespace, String path) {
        var advancement = player.level().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath(namespace, path));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static void turnAway(ServerPlayer player, MarketGuard registrar) {
        ServerLevel level = player.level();
        BlockPos origin = MarketOutpostWorldgen.resolvedOrigin(level);
        if (origin == null) return;
        BlockPos gate = registrar.home();
        int outward = gate.getZ() < origin.getZ() ? -1 : 1;
        BlockPos destination = null;
        for (int distance = 8; distance <= 112 && destination == null; distance++) {
            for (int dx : new int[]{0, -2, 2, -4, 4, -8, 8}) {
                BlockPos column = gate.offset(dx, 0, outward * distance);
                if (TownDefense.wallDistance(level, column) < 8
                        || level.getChunkSource().getChunkNow(column.getX() >> 4, column.getZ() >> 4) == null) continue;
                BlockPos feet = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                var floor = level.getBlockState(feet.below());
                if (level.getWorldBorder().isWithinBounds(feet) && floor.isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                        && floor.getFluidState().isEmpty() && !floor.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                        && !floor.is(net.minecraft.world.level.block.Blocks.CAMPFIRE) && !floor.is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE)
                        && level.isEmptyBlock(feet) && level.isEmptyBlock(feet.above())) {
                    destination = feet;
                    break;
                }
            }
        }
        if (destination == null) {
            player.sendSystemMessage(Component.literal("门卫：连路都走错了？外头没有安全落脚点，你沿原路退出去。")
                    .withStyle(ChatFormatting.GOLD));
        } else {
            player.sendSystemMessage(Component.literal("门卫：连城都能走错？路在那边，别又拐回来了。")
                    .withStyle(ChatFormatting.GOLD));
            player.stopRiding();
            player.teleportTo(level, destination.getX() + 0.5, destination.getY(), destination.getZ() + 0.5,
                    java.util.Set.of(), player.getYRot(), player.getXRot(), true);
            player.resetFallDistance();
            forgetWarning(player.getUUID());
        }
        NEXT_QUESTION.put(player.getUUID(), level.getGameTime() + 200);
        player.closeContainer();
    }

    static boolean canRegister(ServerPlayer player, MarketGuard registrar) {
        return registrar.isAlive() && registrar.isRegistrar() && player.isAlive() && !player.isSpectator()
                && player.level() == registrar.level() && player.distanceToSqr(registrar) <= 64
                && registrar.getSensing().hasLineOfSight(player);
    }

    static void openRegistration(ServerPlayer player, MarketGuard registrar) {
        if (!canRegister(player, registrar) || player.containerMenu instanceof TeamSetupMenu
                || player.containerMenu instanceof RegistrationMenu) return;
        // Stop following while the visitor is reading. Closing either stage requires a fresh check.
        registrar.getNavigation().stop();
        NEXT_QUESTION.put(player.getUUID(), player.level().getGameTime() + 80);
        if (registered(player)) meetPerson(player, registrar.getStringUUID(), TownCharacters.guardName(registrar), "gate_registrar");
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> new RegistrationMenu(id, inventory, registrar),
                Component.literal("townmarket910:dialogue_guard|registration")));
    }

    static void openJournal(ServerPlayer player) {
        var profile = profile(player);
        if (!requireRegistration(player) || !profile.knows("vendor")) return;
        SimpleContainer entries = new SimpleContainer(TownMarketMenu.DISPLAY_SLOTS);
        var team = ProcurementService.team(player);
        long contribution = team == null ? 0 : team.procurement.contribution();
        var identity = profile.identity();
        entries.setItem(0, entry(Items.WRITTEN_BOOK, "910 菜市场好感", "访客 " + (identity == null ? "未登记" : profile.identityTitle()),
                "个人初始好感 " + (identity == null ? 0 : profile.standing()) + "  ·  团队采购贡献 " + contribution));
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
        private static final String ERRAND_ROLE = "gatekeeper";
        private boolean reading;

        RegistrationMenu(int id, Inventory inventory, MarketGuard registrar) {
            super(id, inventory, new SimpleContainer(DISPLAY_SLOTS));
            this.registrar = registrar;
            showRegistration((ServerPlayer) inventory.player);
        }

        private void showRegistration(ServerPlayer player) {
            reading = false;
            display.clearContent();
            var identity = profile(player).identity();
            String greeting = "门卫：站一下，你是什么来头？选好身份，再报你的队名。";
            display.setItem(4, entry(Items.WRITABLE_BOOK, TownCharacters.guardName(registrar),
                    identity == null ? greeting : "登记簿上已有你的名字。" + identity.welcome));
            boolean gate = MarketGuard.GATE_REGISTRAR.equals(registrar.role());
            display.setItem(15, entry(Items.BOOK, gate ? "为什么在城门登记？" : "这里为什么设登记站？",
                    gate ? "听听门卫记得的往事。" : "听听登记官记得的往事。"));
            if (registered(player)) {
                display.setItem(17, entry(Items.PAPER, TownErrands.option(player, ERRAND_ROLE),
                        "南北门共用一份门卫委托进度。"));
            } else {
                var choices = TownVisitProfile.Identity.values();
                for (int i = 0; i < choices.length; i++) {
                    var choice = choices[i];
                    boolean allowed = eligible(player, choice);
                    display.setItem(10 + i, entry(allowed ? Items.NAME_TAG : Items.BARRIER,
                            (allowed ? "" : "[未解锁] ") + choice.gateTitle(),
                            choice.requirement() + " · 初始好感 +" + choice.gateAffinity()));
                }
                display.setItem(14, entry(Items.OAK_DOOR, "走错了，我现在就走", "不登记 · 由门卫送出城墙"));
                display.setItem(15, ItemStack.EMPTY);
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
            if (id == 14 && !registered(serverPlayer)) {
                turnAway(serverPlayer, registrar);
                return true;
            }
            if (id == 15 && registered(serverPlayer)) {
                if (!reading) {
                    reading = true;
                    display.clearContent();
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
            if (reading) return false;
            if (id == 17 && registered(serverPlayer)) {
                var lines = TownErrands.act(serverPlayer, ERRAND_ROLE);
                if (lines.isEmpty()) return false;
                reading = true;
                display.clearContent();
                display.setItem(4, entry(Items.WRITABLE_BOOK, TownErrands.title(ERRAND_ROLE), lines.toArray(String[]::new)));
                display.setItem(15, entry(Items.ARROW, "返回名册", "继续与门卫交谈。"));
                broadcastChanges();
                return true;
            }
            var choices = TownVisitProfile.Identity.values();
            if (id < 10 || id >= 10 + choices.length) return false;
            var choice = choices[id - 10];
            if (registered(serverPlayer)) return false;
            if (!eligible(serverPlayer, choice)) {
                serverPlayer.sendSystemMessage(Component.literal("门卫：这身份不能现编。需要" + choice.requirement() + "。")
                        .withStyle(ChatFormatting.GOLD));
                showRegistration(serverPlayer);
                return false;
            }
            TeamSetupMenu.openAtGate(serverPlayer, registrar, choice);
            return true;
        }
    }
}
