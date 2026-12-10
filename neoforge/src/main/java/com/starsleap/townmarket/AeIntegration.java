package com.starsleap.townmarket;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import appeng.me.helpers.PlayerSource;
import appeng.items.tools.powered.WirelessTerminalItem;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Loaded only when AE2 is present. A 910 device links directly to an AE2
 * wireless access point. Links belong to items, never to the trade team.
 */
public final class AeIntegration {
    private AeIntegration() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        CommandNode<CommandSourceStack> root = dispatcher.getRoot()
                .getChild("910")
                .getChild("townmarket");
        if (root == null) {
            return;
        }
        root.addChild(Commands.literal("ae")
                .then(warehouseCommands().requires(source -> SpecialFriend.enabledIn(source.getServer())))
                .then(Commands.literal("status").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    if (!TownMarketMod.requireMarketBook(player)) {
                        return 0;
                    }
                    TerminalContext terminal = findTerminal(player);
                    if (terminal == null) {
                        player.sendSystemMessage(Component.literal(
                                terminalError(player)
                        ).withStyle(ChatFormatting.RED));
                    } else {
                        player.sendSystemMessage(Component.literal(
                                terminal.nativeItem != null
                                        ? "AE 无线市场已连接，终端电量：" + Math.floor(terminal.nativeItem.getAECurrentPower(terminal.nativeStack))
                                        : "910 设备已连接 AE 仓 · " + terminal.anchor.location()
                        ).withStyle(ChatFormatting.GREEN));
                    }
                    return 1;
                }))
                .then(Commands.literal("search")
                        .then(Commands.argument("query", StringArgumentType.greedyString())
                                .executes(context -> {
                                    search(
                                            context.getSource().getPlayerOrException(),
                                            StringArgumentType.getString(context, "query")
                                    );
                                    return 1;
                                })))
                .then(Commands.literal("sell")
                        .then(Commands.argument("item", StringArgumentType.word())
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 1000000))
                                        .executes(context -> {
                                            sellItem(
                                                    context.getSource().getPlayerOrException(),
                                                    StringArgumentType.getString(context, "item"),
                                                    IntegerArgumentType.getInteger(context, "amount")
                                            );
                                            return 1;
                                        }))))
                .then(Commands.literal("buy")
                        .then(Commands.argument("item", StringArgumentType.string())
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 10000))
                                        .executes(context -> {
                                            buyItem(
                                                    context.getSource().getPlayerOrException(),
                                                    StringArgumentType.getString(context, "item"),
                                                    IntegerArgumentType.getInteger(context, "count")
                                            );
                                            return 1;
                                        }))))
                .build());
    }

    private static final String ANCHOR_MARKER = "townmarket910_ae_receipt_source";
    private static final String DEVICE_LINK = "townmarket910_ae_link";
    private static final Map<UUID, UUID> ACTIVE_DEVICES = new HashMap<>();
    private static final Map<UUID, DepositQuote> DEPOSIT_QUOTES = new HashMap<>();
    private record Device(UUID id, TeamWarehouse.Anchor anchor) { }
    private record Access(TeamWarehouse.Anchor anchor, TerminalContext terminal, String error) { }
    private record DepositQuote(TeamWarehouse.Anchor anchor, IGrid grid, UUID device, String team, int slot,
                                ItemStack stack, int count, int possible, boolean shared, long expires) { }

    static void resetWarehouseQuotes() { DEPOSIT_QUOTES.clear(); ACTIVE_DEVICES.clear(); }
    static void closeWarehouseQuote(ServerPlayer player) {
        DEPOSIT_QUOTES.remove(player.getUUID());
        ACTIVE_DEVICES.remove(player.getUUID());
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> warehouseCommands() {
        return Commands.literal("warehouse")
                .executes(c -> { openWarehouse(c.getSource().getPlayerOrException(), null); return 1; })
                .then(Commands.literal("team")
                        .executes(c -> publicWarehouse(c.getSource().getPlayerOrException(), "status"))
                        .then(Commands.literal("grant").executes(c -> publicWarehouse(c.getSource().getPlayerOrException(), "grant")))
                        .then(Commands.literal("revoke").executes(c -> publicWarehouse(c.getSource().getPlayerOrException(), "revoke")))
                        .then(Commands.literal("query").then(Commands.argument("item", StringArgumentType.greedyString())
                                .executes(c -> send(c.getSource().getPlayerOrException(), showShared(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "item"))))))
                        .then(Commands.literal("deposit").then(Commands.argument("count", IntegerArgumentType.integer(1, 99))
                                .executes(c -> send(c.getSource().getPlayerOrException(), prepareDeposit(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "count"), true))))))
                .then(Commands.literal("reconcile")
                        .requires(src -> src.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_ADMIN))
                        .then(Commands.argument("receipt", StringArgumentType.word())
                                .executes(c -> reconcile(c.getSource(), StringArgumentType.getString(c, "receipt"), -1, ""))
                                .then(Commands.argument("observed", IntegerArgumentType.integer(0, 99))
                                        .then(Commands.argument("evidence", StringArgumentType.greedyString())
                                                .executes(c -> reconcile(c.getSource(), StringArgumentType.getString(c, "receipt"), IntegerArgumentType.getInteger(c, "observed"), StringArgumentType.getString(c, "evidence")))))))
                .then(Commands.literal("status").executes(c -> say(c.getSource().getPlayerOrException(), false)))
                .then(Commands.literal("query").then(Commands.argument("item", StringArgumentType.greedyString())
                        .executes(c -> {
                            var p = c.getSource().getPlayerOrException();
                            p.sendSystemMessage(Component.literal(queryWarehouse(p, StringArgumentType.getString(c, "item")).describe()));
                            return 1;
                        })))
                .then(Commands.literal("deposit").then(Commands.argument("count", IntegerArgumentType.integer(1, 99))
                        .executes(c -> {
                            var p = c.getSource().getPlayerOrException();
                            p.sendSystemMessage(Component.literal(prepareDeposit(p, IntegerArgumentType.getInteger(c, "count"), false)));
                            return 1;
                        })))
                .then(Commands.literal("confirm").executes(c -> say(c.getSource().getPlayerOrException(), true)));
    }

    private static int reconcile(CommandSourceStack src, String raw, int observed, String evidence) {
        UUID id;
        try { id = UUID.fromString(raw); }
        catch (IllegalArgumentException e) { src.sendFailure(Component.literal("凭证编号必须是 UUID。")); return 0; }
        var deposit = TownMarketMod.teamStore().pendingAeDeposits.values().stream().filter(d -> d.id().equals(id)).findFirst().orElse(null);
        if (observed < 0) {
            String text = deposit == null ? ServerStory.pendingWarehouse(id)
                    : "入库待对账 · " + deposit.id() + " · " + deposit.actor() + " · " + deposit.anchor().location()
                      + " · " + deposit.item() + " · 请求 " + deposit.requested() + " · 尝试 " + deposit.attempted()
                      + " · 实际 " + (deposit.applied() < 0 ? "需查快照" : deposit.applied()) + " · 货款 0";
            src.sendSuccess(() -> Component.literal(text), false);
            return 1;
        }
        if (evidence.isBlank() || evidence.length() > 300) { src.sendFailure(Component.literal("请填写不超过 300 字的库存快照/对账证据。")); return 0; }
        try {
            boolean result = deposit == null ? ServerStory.reconcileWarehouse(id, observed, src.getTextName(), evidence)
                    : TownMarketMod.reconcileDeposit(id, observed, src.getTextName(), evidence);
            if (result) {
                src.sendSuccess(() -> Component.literal("已按实际数量记录恢复（未再移动库存） · " + id + " · " + observed), true);
                return 1;
            }
        } catch (java.io.IOException e) { TownMarketMod.LOGGER.warn("Warehouse reconciliation not saved: {}", id, e); }
        src.sendFailure(Component.literal("记录不存在、数量与证据冲突或写盘失败；未修改库存。"));
        return 0;
    }

    private static int send(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal(text));
        return 1;
    }

    static String showShared(ServerPlayer p, String item) {
        return "团队授权仓 · " + queryWarehouse(p, item, true).describe();
    }

    private static int publicWarehouse(ServerPlayer p, String action) {
        if (action.equals("status")) return send(p, showShared(p, TeamWarehouse.PRESERVES));
        if (!TownVisits.registered(p) || !TownMarketMod.teamStore().hasTeam(p.getUUID()) || !TownMarketMod.marketFor(p).canManage(p.getStringUUID()))
            return send(p, "仅当前团队队长和管理员可登记、换绑或撤销公仓授权。");
        if (action.equals("revoke")) return send(p, TownMarketMod.setWarehouseGrant(p, null) ? "团队公仓授权已撤销。" : "撤销未保存。");
        var current = access(p);
        if (current.terminal() == null) return send(p, current.error());
        var grant = new TeamWarehouse.Grant(current.anchor(), UUID.randomUUID(), p.getUUID());
        return send(p, TownMarketMod.setWarehouseGrant(p, grant) ? "团队公仓授权已更新 · " + grant.anchor().location() : "登记未保存。");
    }

    private static Access teamAccess(ServerPlayer p) {
        var store = TownMarketMod.teamStore();
        if (p.isSpectator() || !TownVisits.registered(p) || !store.hasTeam(p.getUUID())) return new Access(null, null, "没有可用的采购队伍公仓。");
        var team = store.teamFor(p.getUUID());
        if (!team.memberRoles.containsKey(p.getStringUUID())) return new Access(null, null, "当前玩家并非授权队伍成员。");
        var grant = store.warehouseGrant(team.id);
        return grant == null ? new Access(null, null, "本队尚未登记公仓。请队长或管理员通过已绑定的设备登记。")
                : access(p, new Device(grant.revision(), grant.anchor()));
    }

    private static int say(ServerPlayer p, boolean confirm) {
        p.sendSystemMessage(Component.literal(confirm ? confirmDeposit(p) : warehouseStatus(p)));
        return 1;
    }

    private static String warehouseStatus(ServerPlayer p) {
        var orders = TownMarketMod.teamStore();
        var order = orders.pendingAeDeposits.get(p.getUUID());
        if (order != null) return "入库待对账 · " + order.id() + " · " + order.item() + " ×" + order.requested()
                + " · " + order.anchor().location() + "；请管理员查库存快照。";
        var view = queryWarehouse(p, TeamWarehouse.PRESERVES).describe();
        var last = orders.lastAeDeposits.get(p.getUUID());
        return last == null ? view : view + " · 最近入库 " + last.applied() + "/" + last.requested() + " · " + last.id();
    }

    static void registerDevices() {
        var handler = new appeng.api.features.IGridLinkableHandler() {
            @Override public boolean canLink(ItemStack stack) {
                var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
                // The remote client has no server instance; final authorization is in link().
                return isLinkDevice(stack) && (server == null || SpecialFriend.enabledIn(server));
            }
            @Override public void link(ItemStack stack, net.minecraft.core.GlobalPos target) {
                // The native linking menu calls this server-side with its own block position.
                var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
                if (server == null || !server.isSameThread() || !SpecialFriend.enabledIn(server)) return;
                var level = server.getLevel(target.dimension());
                if (level == null || !(level.getBlockEntity(target.pos()) instanceof IWirelessAccessPoint)) return;
                var entity = level.getBlockEntity(target.pos());
                UUID marker = pointMarker(entity);
                if (marker == null) {
                    marker = UUID.randomUUID();
                    entity.getPersistentData().putString(ANCHOR_MARKER, marker.toString());
                    entity.setChanged();
                }
                var previous = device(stack);
                var id = previous == null ? UUID.randomUUID() : previous.id();
                var link = new CompoundTag();
                link.putString("device", id.toString());
                link.putString("dimension", target.dimension().identifier().toString());
                link.putLong("position", target.pos().asLong());
                link.putString("point", marker.toString());
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(DEVICE_LINK, link));
            }
            @Override public void unlink(ItemStack stack) {
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(DEVICE_LINK));
            }
        };
        appeng.api.features.GridLinkables.register(ModItems.AE_WAREHOUSE_LINK.get(), handler);
        appeng.api.features.GridLinkables.register(ModItems.MARKET_TERMINAL.get(), handler);
    }

    static boolean selectDevice(ServerPlayer player, ItemStack stack) {
        var device = device(stack);
        if (device == null) return false;
        ACTIVE_DEVICES.put(player.getUUID(), device.id());
        return true;
    }

    private static boolean isLinkDevice(ItemStack stack) {
        return stack.is(ModItems.MARKET_TERMINAL.get()) || stack.is(ModItems.AE_WAREHOUSE_LINK.get());
    }

    private static Device device(ItemStack stack) {
        if (!isLinkDevice(stack)) return null;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        var link = data.copyTag().getCompound(DEVICE_LINK).orElse(null);
        if (link == null) return null;
        try {
            String dimension = link.getStringOr("dimension", "");
            if (Identifier.tryParse(dimension) == null) return null;
            var anchor = new TeamWarehouse.Anchor(dimension, link.getLongOr("position", 0),
                    UUID.fromString(link.getStringOr("point", "")));
            return new Device(UUID.fromString(link.getStringOr("device", "")), anchor);
        } catch (IllegalArgumentException ignored) { return null; }
    }

    private static UUID pointMarker(BlockEntity entity) {
        try { return UUID.fromString(entity.getPersistentData().getStringOr(ANCHOR_MARKER, "")); }
        catch (IllegalArgumentException ignored) { return null; }
    }

    private static Access access(ServerPlayer player) {
        if (player.isSpectator()) return new Access(null, null, "旁观者不能使用 AE 仓库。");
        var inv = player.getInventory();
        UUID preferred = ACTIVE_DEVICES.get(player.getUUID());
        Device picked = null;
        boolean ambiguous = false;
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            var candidate = device(inv.getItem(slot));
            if (candidate == null) continue;
            if (candidate.id().equals(preferred)) return access(player, candidate);
            if (picked == null) picked = candidate;
            else if (!picked.anchor().equals(candidate.anchor())) ambiguous = true;
        }
        if (ambiguous) return new Access(null, null, "背包里有多台设备。先打开要用的 910 设备以选定其 AE 仓。");
        return picked == null ? new Access(null, null, "请携带已绑定的 910 设备：在 AE2 无线收发器右侧绑定槽放入设备并取回。")
                : access(player, picked);
    }

    private static Access access(ServerPlayer player, Device device) {
        var anchor = device.anchor();
        var dimension = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                Identifier.parse(anchor.dimension()));
        var level = player.level().getServer().getLevel(dimension);
        var pos = BlockPos.of(anchor.position());
        if (level == null || level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null)
            return new Access(anchor, null, "已绑定，但收发器区块未加载 · " + anchor.location() + "。910 不强制加载区块。");
        var entity = level.getBlockEntity(pos);
        if (!(entity instanceof IWirelessAccessPoint point) || !anchor.marker().equals(pointMarker(entity)))
            return new Access(anchor, null, "收发器已拆除或被替换，请用设备重新绑定。");
        long chunk = net.minecraft.world.level.ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4);
        var grid = point.getGrid();
        if (!level.getChunkSource().isPositionTicking(chunk) || !point.isActive() || grid == null)
            return new Access(anchor, null, "收发器未工作，请检查 ME 网络、供电和频道 · " + anchor.location());
        return new Access(anchor, new TerminalContext(device.id(), anchor, grid, grid.getStorageService().getInventory()), "");
    }

    static void openWarehouse(ServerPlayer player, ItemStack stack) {
        if (stack != null && !selectDevice(player, stack)) {
            player.sendSystemMessage(Component.literal("设备尚未绑定。请把设备放入 AE2 无线收发器的原生绑定槽再取回。"));
            return;
        }
        var access = access(player);
        if (access.terminal() == null) {
            player.sendSystemMessage(Component.literal(access.error()));
            return;
        }
        AeWarehouseMenu.open(player, access.terminal());
    }

    static TerminalContext liveDevice(ServerPlayer player, TerminalContext shown) {
        if (player.isSpectator() || hasPendingDeposit(player) || ServerStory.hasPendingWarehouse(player)) return null;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            var device = device(player.getInventory().getItem(slot));
            if (device == null || !device.id().equals(shown.device()) || !device.anchor().equals(shown.anchor())) continue;
            var live = access(player, device).terminal();
            if (live != null && live.grid() == shown.grid()) return live;
        }
        return null;
    }

    static TeamWarehouse.View queryWarehouse(ServerPlayer p, String raw) {
        return queryWarehouse(p, raw, false);
    }

    static TeamWarehouse.View queryWarehouse(ServerPlayer p, String raw, boolean shared) {
        boolean hand = raw.equals("hand");
        var id = hand ? BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()) : Identifier.tryParse(raw);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id) || BuiltInRegistries.ITEM.getValue(id) == Items.AIR)
            return new TeamWarehouse.View(null, "未知物品 ID 或主手为空 · " + raw, 0, 0, false, null, null);
        var access = shared ? teamAccess(p) : access(p);
        if (access.terminal == null) return new TeamWarehouse.View(access.anchor, access.error, 0, 0, false, null, null);
        var key = AEItemKey.of(hand ? p.getMainHandItem() : BuiltInRegistries.ITEM.getValue(id).getDefaultInstance());
        var inventory = access.terminal.storage;
        long count = inventory.extract(key, Long.MAX_VALUE, Actionable.SIMULATE, new PlayerSource(p));
        long other = 0;
        for (var entry : inventory.getAvailableStacks()) {
            if (entry.getKey() instanceof AEItemKey item && item.getId().equals(id) && !item.equals(key)) {
                long n = Math.max(0, entry.getLongValue());
                other += Math.min(Long.MAX_VALUE - other, n);
            }
        }
        return new TeamWarehouse.View(access.anchor, "", count, other, access.terminal.grid.getCraftingService().isCraftable(key), access.terminal.device, access.terminal.grid);
    }

    private static String prepareDeposit(ServerPlayer p, int requested, boolean shared) {
        DEPOSIT_QUOTES.remove(p.getUUID());
        var access = shared ? teamAccess(p) : access(p);
        if (access.terminal == null) return access.error;
        if (hasPendingDeposit(p) || ServerStory.hasPendingWarehouse(p)) return "存在待对账的仓储变更。";
        var stack = p.getMainHandItem();
        if (stack.isEmpty() || requested > stack.getCount()) return "主手数量不足，没有扣料。";
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if (!id.equals(TeamWarehouse.PRESERVES) || !stack.getComponentsPatch().isEmpty())
            return "此入库口仅接收标准果园保藏酱；其他物品可用 AE2 原生终端存入。";
        int possible = (int) access.terminal.storage.insert(AEItemKey.of(stack), requested, Actionable.SIMULATE, new PlayerSource(p));
        if (possible <= 0) return "当前 AE 仓已满或拒收此组件，没有扣料。";
        DEPOSIT_QUOTES.put(p.getUUID(), new DepositQuote(access.anchor, access.terminal.grid, access.terminal.device, SpecialFriend.team(p),
                p.getInventory().getSelectedSlot(), stack.copy(), requested, possible, shared, p.level().getGameTime() + 600));
        return "本次可入库 " + possible + "/" + requested + "，余量留在主手，货款 0。30 秒内执行 /910 townmarket ae warehouse confirm。";
    }

    private static String confirmDeposit(ServerPlayer p) {
        var quote = DEPOSIT_QUOTES.remove(p.getUUID());
        if (quote == null || p.level().getGameTime() >= quote.expires) return "无有效报价，请重新预览。";
        var access = quote.shared() ? teamAccess(p) : access(p);
        if (access.terminal == null) return access.error;
        var orders = TownMarketMod.teamStore();
        var actor = p.getUUID();
        var stack = p.getMainHandItem();
        if (!SpecialFriend.team(p).equals(quote.team) || !access.anchor.equals(quote.anchor) || access.terminal.grid != quote.grid || !access.terminal.device.equals(quote.device)
                || p.getInventory().getSelectedSlot() != quote.slot || !ItemStack.matches(stack, quote.stack)
                || hasPendingDeposit(p) || ServerStory.hasPendingWarehouse(p))
            return "队伍、仓库、主手或账簿已变化，没有扣料。";
        var key = AEItemKey.of(stack);
        var source = new PlayerSource(p);
        if (access.terminal.storage.insert(key, quote.count, Actionable.SIMULATE, source) != quote.possible)
            return "可入库数量已变化，请重新预览。";
        var debit = new TeamWarehouse.Deposit(java.util.UUID.randomUUID(), p.getUUID(), access.anchor, TeamWarehouse.PRESERVES, quote.count, quote.possible, -1);
        orders.pendingAeDeposits.put(actor, debit);
        if (!TownMarketMod.saveWarehouse()) { orders.pendingAeDeposits.remove(actor); return "无法保存入库意向，未扣料。"; }
        try {
            int real = (int) access.terminal.storage.insert(key, quote.possible, Actionable.MODULATE, source);
            if (real < 0 || real > quote.possible) throw new IllegalStateException("Invalid AE insert count: " + real);
            if (real > 0) {
                stack.shrink(real);
                p.getInventory().setChanged();
                p.getPersistentData().putString(ServerStory.WITNESS + "." + debit.id(), debit.id().toString());
                SpecialFriend.saveAndVerify(p, ServerStory.WITNESS, debit.id());
                if (!p.level().getServer().saveEverything(true, true, true)) throw new java.io.IOException("AE flush failed");
            }
            var applied = new TeamWarehouse.Deposit(debit.id(), debit.actor(), debit.anchor(), debit.item(), debit.requested(), debit.attempted(), real);
            var prior = orders.lastAeDeposits.put(actor, applied);
            orders.pendingAeDeposits.remove(actor);
            if (!TownMarketMod.saveWarehouse()) {
                if (prior == null) orders.lastAeDeposits.remove(actor);
                else orders.lastAeDeposits.put(actor, prior);
                orders.pendingAeDeposits.put(actor, applied);
                throw new java.io.IOException("Deposit ledger write failed");
            }
            return "已存入 " + real + "，本单未入库 " + (quote.count - real) + "。入库凭证 " + debit.id();
        } catch (RuntimeException | java.io.IOException error) {
            TownMarketMod.LOGGER.warn("AE deposit {} needs manual reconciliation", debit.id(), error);
            return "入库状态待核对，不要重复放货。凭证 " + debit.id();
        }
    }

    private static boolean hasPendingDeposit(ServerPlayer p) {
        return TownMarketMod.teamStore().pendingAeDeposits.containsKey(p.getUUID());
    }

    static int extractPreserves(ServerPlayer p, TeamWarehouse.View expected, int count, boolean simulate) {
        var access = teamAccess(p);
        if (access.terminal == null || !access.anchor.equals(expected.anchor()) || !access.terminal.device.equals(expected.device())
                || access.terminal.grid != expected.network() || hasPendingDeposit(p)) return 0;
        var key = AEItemKey.of(ModItems.ORCHARD_PRESERVES.get().getDefaultInstance());
        return (int) access.terminal.storage.extract(key, count, simulate ? Actionable.SIMULATE : Actionable.MODULATE, new PlayerSource(p));
    }

    private static void search(ServerPlayer player, String query) {
        if (!TownMarketMod.requireMarketBook(player)) {
            return;
        }
        TerminalContext terminal = requireTerminal(player);
        if (terminal == null) {
            return;
        }
        String needle = query.toLowerCase(Locale.ROOT);
        List<StoredItem> matches = storedItems(player, terminal.storage).stream()
                .filter(item -> item.id.contains(needle) || item.name.contains(needle))
                .sorted(Comparator.comparing(item -> item.id))
                .toList();

        player.sendSystemMessage(Component.literal("AE 库存搜索结果：" + matches.size())
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        int shown = Math.min(matches.size(), 30);
        for (int index = 0; index < shown; index++) {
            StoredItem item = matches.get(index);
            double unit = TownMarketMod.sellValue(
                    player,
                    TownMarketMod.marketState(player),
                    item.id,
                    item.key.getReadOnlyStack().getMaxStackSize(),
                    1
            );
            player.sendSystemMessage(Component.literal(
                    "• " + item.name + " [" + item.id + "] ×" + item.amount
                            + " · 单价 " + TownMarketMod.formatMoney(unit)
                            + " · /910 townmarket ae sell " + item.id + " " + item.amount
            ).withStyle(ChatFormatting.WHITE));
        }
    }

    public static boolean sellItem(ServerPlayer player, String rawItemId, int amount) {
        if (!TownMarketMod.requireMarketBook(player)) {
            return false;
        }
        TerminalContext terminal = requireTerminal(player);
        if (terminal == null) {
            return false;
        }
        Identifier id = Identifier.tryParse(rawItemId);
        if (id == null || !TownMarketMod.canSellItem(player, id.toString())) {
            player.sendSystemMessage(Component.literal("该物品不能通过当前渠道交易。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == Items.AIR) return false;
        ItemStack prototype = item.getDefaultInstance();
        AEItemKey key = AEItemKey.of(prototype);
        if (key == null) return false;
        var source = new PlayerSource(player);

        TownMarketMod.rollDay(player);
        long requested = amount;
        requested = Math.min(
                requested,
                TownMarketMod.remainingDailySellLimit(player, id.toString())
        );
        if (requested <= 0) {
            player.sendSystemMessage(Component.literal("该物品今日团队出售额度已用完。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        long available = terminal.storage.extract(key, requested, Actionable.SIMULATE, source);
        if (available <= 0) {
            player.sendSystemMessage(Component.literal("AE 没有该物品的标准组件版本；改名、附魔及其他版本未被取出。"));
            return false;
        }
        long extracted = terminal.storage.extract(key, Math.min(available, requested), Actionable.MODULATE, source);
        if (extracted <= 0) {
            player.sendSystemMessage(Component.literal("AE 网络未能取出物品，请检查网络连接。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        chargeNativeTerminal(player, terminal, extracted, 32.0);
        double value = TownMarketMod.sellValue(
                player,
                TownMarketMod.marketState(player),
                id.toString(),
                prototype.getMaxStackSize(),
                (int) extracted
        );
        double balance = TownMarketMod.sellAeItems(
                player, id.toString(), (int) extracted, value
        );
        player.sendSystemMessage(Component.literal(
                "已从 AE 出售 " + prototype.getHoverName().getString() + " ×" + extracted
                        + "，获得 " + TownMarketMod.formatMoney(value)
                        + "，共享余额 " + TownMarketMod.formatMoney(balance)
        ).withStyle(ChatFormatting.GREEN));
        return true;
    }

    public static boolean buyItem(ServerPlayer player, String rawItemId, int count) {
        if (!TownMarketMod.requireMarketBook(player)) {
            return false;
        }
        TerminalContext terminal = requireTerminal(player);
        if (terminal == null) {
            return false;
        }
        Identifier id = Identifier.tryParse(rawItemId);
        if (id == null || !TownMarketMod.canBuyItem(player, id.toString())) {
            player.sendSystemMessage(Component.literal("该物品不能通过当前渠道购买。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == Items.AIR) {
            player.sendSystemMessage(Component.literal("找不到物品：" + rawItemId)
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        TownMarketMod.rollDay(player);
        var market = TownMarketMod.marketState(player);
        ItemStack prototype = item.getDefaultInstance();
        int requested = (int) Math.min(
                count,
                TownMarketMod.remainingDailyBuyLimit(player, id.toString())
        );
        if (requested <= 0) {
            player.sendSystemMessage(Component.literal("该商品今日团队购买额度已用完。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        String itemId = id.toString();
        AEItemKey key = AEItemKey.of(prototype);
        if (key == null) {
            player.sendSystemMessage(Component.literal("无法生成 AE 物品键。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        var source = new PlayerSource(player);
        requested = (int) Math.min(requested, terminal.storage.insert(key, requested, Actionable.SIMULATE, source));
        if (requested <= 0) {
            player.sendSystemMessage(Component.literal("AE 网络已满，本次可接收 0，未扣款。").withStyle(ChatFormatting.RED));
            return false;
        }
        boolean preview = TownMarketMod.procurementEnabled();
        double unitCost = TownMarketMod.buyCost(player, itemId, prototype.getMaxStackSize(), 1);
        double fullCost = preview ? unitCost * requested
                : TownMarketMod.buyCost(player, itemId, prototype.getMaxStackSize(), requested);
        long previous = market.balanceCents();
        if (!market.spendBalance(fullCost)) {
            player.sendSystemMessage(Component.literal(
                    "共享余额不足：需要 " + TownMarketMod.formatMoney(fullCost)
                            + "，当前 " + TownMarketMod.formatMoney(market.balance)
            ).withStyle(ChatFormatting.RED));
            return false;
        }

        long inserted = terminal.storage.insert(
                key,
                requested,
                Actionable.MODULATE,
                source
        );
        if (inserted <= 0) {
            market.setBalanceCents(previous);
            player.sendSystemMessage(Component.literal("AE 网络存储空间不足。")
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        double cost = preview ? unitCost * inserted
                : TownMarketMod.buyCost(player, itemId, prototype.getMaxStackSize(), (int) inserted);
        if (inserted != requested) {
            market.setBalanceCents(previous);
            market.spendBalance(cost);
        }
        chargeNativeTerminal(player, terminal, inserted, 16.0);
        market.recordPurchase(itemId, (int) inserted, preview);
        TownMarketMod.saveMarket();
        TownMarketMod.awardExternal(player, "first_order");
        player.sendSystemMessage(Component.literal(
                "已从市场购买 " + prototype.getHoverName().getString()
                        + " ×" + inserted + " 并直接送入 AE，花费 "
                        + TownMarketMod.formatMoney(cost) + "。"
        ).withStyle(ChatFormatting.GREEN));
        return true;
    }

    public static boolean hasTerminal(ServerPlayer player) {
        return findTerminal(player) != null;
    }

    private static TerminalContext requireTerminal(ServerPlayer player) {
        TerminalContext terminal = findTerminal(player);
        if (terminal == null) {
            player.sendSystemMessage(Component.literal(
                    terminalError(player)
            ).withStyle(ChatFormatting.RED));
        }
        return terminal;
    }

    private static TerminalContext findTerminal(ServerPlayer player) {
        if (hasPendingDeposit(player) || ServerStory.hasPendingWarehouse(player)) return null;
        if (SpecialFriend.enabledIn(player.level().getServer())) {
            TerminalContext device = access(player).terminal;
            if (device != null) return device;
        }
        return findNativeTerminal(player);
    }

    private static String terminalError(ServerPlayer player) {
        if (hasPendingDeposit(player) || ServerStory.hasPendingWarehouse(player))
            return "存在待对账的仓储变更，暂不能交易。";
        if (SpecialFriend.enabledIn(player.level().getServer())) return warehouseStatus(player);
        return "请携带已绑定 Wireless Access Point 且有电的 AE2 无线终端。";
    }

    private static TerminalContext findNativeTerminal(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        boolean freePower = TownMarketMod.economyConfig().freeAePower;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!(stack.getItem() instanceof WirelessTerminalItem terminal)) continue;
            IGrid grid = terminal.getLinkedGrid(stack, player.level(), null);
            if (grid == null || (!freePower && (terminal.getAECurrentPower(stack) <= 0
                    || (grid.getEnergyService() != null && !grid.getEnergyService().isNetworkPowered())))) continue;
            return new TerminalContext(null, null, grid, grid.getStorageService().getInventory(), stack, terminal);
        }
        return null;
    }

    private static void chargeNativeTerminal(ServerPlayer player, TerminalContext terminal, long count, double divisor) {
        if (terminal.nativeItem != null && !TownMarketMod.economyConfig().freeAePower)
            terminal.nativeItem.usePower(player, Math.max(10.0, count / divisor), terminal.nativeStack);
    }

    private static List<StoredItem> storedItems(ServerPlayer player, MEStorage storage) {
        List<StoredItem> result = new ArrayList<>();
        for (var entry : storage.getAvailableStacks()) {
            if (!(entry.getKey() instanceof AEItemKey key) || entry.getLongValue() <= 0) {
                continue;
            }
            String id = key.getId().toString();
            if (!key.matches(key.getItem().getDefaultInstance()) || !TownMarketMod.canSellItem(player, id)) {
                continue;
            }
            result.add(new StoredItem(
                    key,
                    id,
                    key.getDisplayName().getString().toLowerCase(Locale.ROOT),
                    entry.getLongValue()
            ));
        }
        return result;
    }

    record TerminalContext(UUID device, TeamWarehouse.Anchor anchor, IGrid grid, MEStorage storage,
                           ItemStack nativeStack, WirelessTerminalItem nativeItem) {
        TerminalContext(UUID device, TeamWarehouse.Anchor anchor, IGrid grid, MEStorage storage) {
            this(device, anchor, grid, storage, null, null);
        }
    }

    private record StoredItem(
            AEItemKey key,
            String id,
            String name,
            long amount
    ) {
    }
}
