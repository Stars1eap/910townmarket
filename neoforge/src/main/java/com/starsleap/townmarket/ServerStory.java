package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Server thread only. Presentation never ticks or loads remote chunks. */
final class ServerStory {
    private static final String BOX_EVIDENCE = "warehouse-transfer";
    private static final String LOOKUP_EVIDENCE = "catalog-lookup";
    private static final String OPENING_GIFT = "opening-keepsake";
    private static final String GIFT_WITNESS = "townmarket910_story_keepsake";
    static final String WITNESS = "townmarket910_story_supply";
    private static ServerStoryLedger ledger;
    private static MinecraftServer owner;
    private static List<ServerStoryPlan.Task> tasks;
    private static int rotationDays;
    private static final Map<String, String> FALLBACK = Map.of("cen_ting", "fisher", "lu_he", "baker",
            "luo_tao", "gardener", "xu_yang", "gatekeeper", "qiu_li", "quartermaster",
            "zhu_xin", "blacksmith", "ji_huizhou", "vendor");
    private static final Map<String, String> NAMES = Map.of("cen_ting", "岑汀", "lu_he", "陆禾", "luo_tao", "罗桃",
            "xu_yang", "许秧", "qiu_li", "邱砾", "zhu_xin", "祝炘", "ji_huizhou", "纪回舟");

    record Offer(String account, int task, String stall, Map<String, Integer> goods, long cents, long expiresAt) {}
    record NightOffer(String account, NightMarket.Period period, NightRoute first, NightRoute second,
                      long expiresAt, ServerStoryLedger.RotationStatus status) {
        boolean open() { return status.state() == ServerStoryLedger.RotationState.OPEN; }
    }
    record NightRoute(List<ServerStoryPlan.Need> needs, Map<String, Integer> goods, long cents, String unavailable) {}
    private record Take(int slot, int amount) {}
    private record Basket(List<Take> slots, Map<String, Integer> goods, long cents) {}
    private record Post(String role, BlockPos pos) {}

    static void load(MinecraftServer server) {
        reset();
        if (!SpecialFriend.enabledIn(server)) return;
        try {
            tasks = ServerStoryPlan.load(ServerStory.class.getResourceAsStream("/townmarket910/server-story.json"));
            var world = server.getWorldPath(LevelResource.ROOT);
            ledger = ServerStoryLedger.open(world);
            rotationDays = rotationDays(world);
            owner = server;
        } catch (IOException e) { TownMarketMod.LOGGER.error("Server story is unavailable", e); }
    }
    private static int rotationDays(java.nio.file.Path world) {
        var config = world.resolve("data/townmarket910/config/night-market.properties");
        try {
            if (java.nio.file.Files.notExists(config)) AtomicFiles.writeString(config,
                    "# Days per order. The interval is fixed when this world's market first opens.\nperiodDays=2\n", false);
            var properties = new java.util.Properties();
            try (var input = java.nio.file.Files.newBufferedReader(config)) { properties.load(input); }
            return Math.clamp(Integer.parseInt(properties.getProperty("periodDays", "2")), 1, 30);
        } catch (IOException | IllegalArgumentException e) {
            TownMarketMod.LOGGER.warn("Could not read night market schedule {}; using two game days", config, e);
            return 2;
        }
    }

    static void reset() { owner = null; ledger = null; tasks = null; }
    private static boolean loaded(ServerPlayer p) { return ledger != null && p.level().getServer() == owner; }
    private static boolean enabled(ServerPlayer p) { return loaded(p) && SpecialFriend.active(p) && TownVisits.registered(p); }
    private static ServerStoryPlan.Task next(String account) {
        int n = ledger.progress(account);
        return n >= tasks.size() ? null : tasks.get(n);
    }

    static boolean spawnAllowed(ServerLevel level, String role) {
        var profile = ServerStoryResidents.forRole(role);
        return profile == null || ledger != null && level.getServer() == owner && SpecialFriend.enabledIn(owner)
                && ledger.unlocked(profile.after());
    }

    static String residentLine(ServerPlayer player, ServerStoryResidents.Profile profile, boolean known) {
        if (enabled(player)) {
            if (!ledger.knows(player.getUUID(), "met/" + profile.role())) {
                remember(player, "met/" + profile.role());
                return profile.first();
            }
            if (ledger.opening() != null) return profile.afterOpening();
            int finish = switch (profile.role()) {
                case "cen_ting" -> 7; case "lu_he" -> 10; case "luo_tao" -> 12; case "xu_yang" -> 16;
                case "qiu_li" -> 20; case "zhu_xin" -> 28; default -> 32;
            };
            if (ledger.progress(SpecialFriend.team(player)) >= finish) return profile.followUp();
        }
        return enabled(player) || known ? "又见面了。收货前请先从手册核对清单。" + profile.duty() + "由我负责。" : profile.first();
    }

    private static Post post(ServerPlayer player, String speaker) {
        if (!player.level().dimension().equals(Level.OVERWORLD)) return null;
        var posts = TownNpcLoader.currentPosts(player.level());
        String role = speaker;
        if (!posts.containsKey(role) || !spawnAllowed(player.level(), role)) role = FALLBACK.getOrDefault(role, "vendor");
        if (!posts.containsKey(role)) role = "vendor";
        return posts.containsKey(role) ? new Post(role, posts.get(role)) : null;
    }

    private static boolean proxyRole(ServerPlayer p, String speaker, String role) {
        var posts = TownNpcLoader.currentPosts(p.level());
        return FALLBACK.containsKey(speaker) && posts.containsKey(role)
                && (role.equals(FALLBACK.get(speaker)) || role.equals("vendor"));
    }

    static Offer offer(ServerPlayer p, String role, BlockPos origin) {
        if (!enabled(p) || !SpecialFriend.eligible(p) || TownNpcLoader.visitorPosts(p).isEmpty()) return null;
        String account = SpecialFriend.team(p);
        var task = next(account);
        if (task == null) return null;
        var post = post(p, task.speaker());
        if (post == null || (!post.role().equals(role) && !proxyRole(p, task.speaker(), role)) || origin.distSqr(TownNpcLoader.currentPosts(p.level()).getOrDefault(role, post.pos())) > 32 * 32
                || p.distanceToSqr(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5) > 10 * 10) return null;
        var basket = basket(p, requirements(p, account, task));
        if (task.number() != 23 && basket != null && basket.cents() > TownMarketMod.marketFor(p).balanceRoomCents()) return null;
        return new Offer(account, task.number(), ledger.trial(account), basket == null ? Map.of() : basket.goods(),
                basket == null || task.number() == 23 ? 0 : basket.cents(), p.level().getGameTime() + 600);
    }

    static String label(Offer offer) { return tasks.get(offer.task() - 1).label(); }
    static String detail(Offer offer) {
        var task = tasks.get(offer.task() - 1);
        if (task.number() == 23) return "已交 " + (2 - ledger.preservesDue(offer.account())) + "/2 · 本批 "
                + offer.goods().getOrDefault(TeamWarehouse.PRESERVES, 0) + " · 保藏酱标准组件版，可分批";
        if (!requirements(offer.account(), task).isEmpty()) {
            return offer.goods().isEmpty() ? "材料还没备齐 · " + needText(requirements(offer.account(), task))
                    : "确认交付 · " + offer.goods() + " · " + (offer.cents() / 100.0) + " 货款";
        }
        return task.hint();
    }
    static boolean choice(Offer offer) { return offer != null && (offer.task() == 33 || offer.task() == 39); }
    static boolean canRevise(Offer offer) { return offer != null && (offer.task() == 34 || offer.task() == 35); }

    static List<String> revise(ServerPlayer p, String role, BlockPos pos, Offer shown) {
        var live = offer(p, role, pos);
        if (!canRevise(shown) || !canRevise(live) || !live.account().equals(shown.account())
                || live.task() != shown.task() || !java.util.Objects.equals(live.stall(), shown.stall()))
            return List.of("试卖单已变化，请重新核对。");
        String choice = "soup".equals(live.stall()) ? "pastry" : "soup";
        try {
            if (ledger.reviseTrial(live.account(), choice)) return List.of("已改选" + stallName(choice) + "。",
                    "准备三份新摊的试卖品，再回来查库存。未扣料。");
        } catch (IOException e) { TownMarketMod.LOGGER.warn("Could not change trial stall", e); }
        return List.of("已有交付正在核对，或试卖账暂时无法保存。");
    }

    private static String stallName(String stall) { return "soup".equals(stall) ? "渔火暖汤" : "树下果点"; }


    static List<String> act(ServerPlayer p, String role, BlockPos pos, Offer shown, String choice) {
        if (shown == null) return List.of("请重新打开对话。");
        var verified = offer(p, role, pos);
        if (p.level().getGameTime() >= shown.expiresAt() || verified == null
                || !shown.equals(new Offer(verified.account(), verified.task(), verified.stall(), verified.goods(),
                        verified.cents(), shown.expiresAt())))
            return List.of("报价已过期，或岗位、队伍、库存有变化。请返回并重新核对。");
        String account = shown.account();
        var task = tasks.get(shown.task() - 1);
        try {
            var pending = ledger.pending(account);
            if (pending != null) {
                if (pending.source() == null && p.getUUID().equals(pending.actor()) && SpecialFriend.hasWitness(p, WITNESS, pending.id())) {
                    finish(p, pending, true);
                    return reply(pending);
                }
                return List.of("订单收据正在核对。请原交货人重新登录后查询，不要再次交料。");
            }
            var needs = requirements(p, account, task);
            if (!needs.isEmpty()) {
                var basket = basket(p, needs);
                if (basket == null) return List.of("材料未齐，没有扣料。", needText(needs));
                if (task.number() == 23) basket = new Basket(basket.slots(), basket.goods(), 0);
                if (task.number() == 11 && !canReturnBottle(p, basket)) return List.of("请腾出一格，柜台需返还空瓶；没有扣料。");
                var receipt = ledger.reserve(account, task.number(), p.getUUID(), TownChapter.today(p.level()), basket.goods(), basket.cents());
                if (receipt == null) return List.of("本单已被处理，请重开手册。");
                debit(p, basket, receipt);
                return reply(receipt);
            }
            if (task.number() == 14 && !evidence(p, account, task) && holds(p, "minecraft:bread", 3)) {
                if (!note(p, account, "neighbor_contract", "许秧检查邻里口粮 · 普通面包 ×3（未扣料）"))
                    return List.of("邻里口粮无法记账，请稍后重试。");
            }
            if (choice(shown)) {
                if (!ledger.pick(account, task.number() == 39, choice)) return List.of("请选择暖汤或果点。");
            } else if (task.number() == 40) {
                if (!ledger.openMarket(account, TownChapter.today(p.level()), rotationDays)) return List.of("归档前请核对摊牌。");
            } else {
                if (!evidence(p, account, task)) return List.of("这一项还不能验收。", task.hint());
                if (!ledger.advance(account, task.number())) return List.of("账簿状态已变化，请重新查看。");
            }
            if (task.number() == 24) return preservesHistory(account);
            return List.of(task.hint(), ledger.progress(account) == 40 ? "九盏灯亮起来了。公共公告已经记下第一块摊牌。"
                    : "已归档。下一步：" + next(account).label());
        } catch (IOException | RuntimeException e) {
            TownMarketMod.LOGGER.warn("Could not settle server story task {}", task.id(), e);
            return List.of("账簿暂未确认；若已经提交，请查收据或重新登录，不要再交一份。");
        }
    }

    private static void debit(ServerPlayer p, Basket basket, ServerStoryLedger.Receipt receipt) throws IOException {
        for (Take take : basket.slots()) p.getInventory().getItem(take.slot()).shrink(take.amount());
        if (receipt.task() == 11) p.getInventory().add(new ItemStack(Items.GLASS_BOTTLE));
        p.getInventory().setChanged();
        p.getPersistentData().putString(WITNESS + "." + receipt.id(), receipt.id().toString());
        p.inventoryMenu.broadcastChanges();
        finish(p, receipt, true);
    }

    private static NightMarket.Period period(ServerPlayer p) {
        var opening = ledger.opening();
        return opening == null ? null : NightMarket.current(opening.day(), TownChapter.today(p.level()), opening.periodDays());
    }

    static NightOffer nightOffer(ServerPlayer p, String role, BlockPos origin) {
        if (!enabled(p) || !SpecialFriend.eligible(p) || TownNpcLoader.visitorPosts(p).isEmpty()) return null;
        var period = period(p);
        if (period == null) return null;
        String speaker = period.theme().role();
        var site = post(p, speaker);
        var actual = TownNpcLoader.currentPosts(p.level()).get(role);
        boolean inn = period.theme().id().equals("fish_soup") && role.equals("innkeeper");
        if (site == null || actual == null || !(site.role().equals(role) || proxyRole(p, speaker, role) || inn)
                || actual.distSqr(origin) > 32 * 32
                || p.distanceToSqr(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5) > 10 * 10) return null;
        String account = SpecialFriend.team(p);
        var theme = period.theme();
        var status = ledger.rotationStatus(account, period.id(), p.getUUID());
        boolean open = status.state() == ServerStoryLedger.RotationState.OPEN;
        return new NightOffer(account, period, open ? nightRoute(p, theme.first()) : null,
                open ? nightRoute(p, theme.alternate()) : null, p.level().getGameTime() + 600, status);
    }

    private static NightRoute nightRoute(ServerPlayer p, List<ServerStoryPlan.Need> needs) {
        var basket = basket(p, needs, false);
        if (basket == null) return new NightRoute(needs, Map.of(), 0, "背包材料不齐");
        long cents = 0;
        for (var entry : basket.goods().entrySet()) {
            String id = entry.getKey();
            int count = entry.getValue();
            if (count > TownMarketMod.remainingNightMarketLimit(p, id))
                return new NightRoute(needs, basket.goods(), 0, "当前经营身份今日交货额度不足 · " + id);
            var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
            cents += TownMarketMod.nightMarketLineCents(p, id, item.getDefaultMaxStackSize(), count);
        }
        cents = Math.min(cents, 1200);
        if (cents <= 0) return new NightRoute(needs, basket.goods(), 0, "本批物资没有可结算报价");
        if (cents > TownMarketMod.nightMarketFor(p).balanceRoomCents())
            return new NightRoute(needs, basket.goods(), 0, "经营账户余额已达上限");
        return new NightRoute(needs, basket.goods(), cents, "");
    }

    static String nightRoute(NightOffer offer, boolean alternate) {
        var route = alternate ? offer.second() : offer.first();
        return needText(route.needs()) + " · 来源：随身背包 · " + (offer.account().startsWith("solo:") ? "个人入账 · " : "队伍入账 · ")
                + (route.unavailable().isEmpty() ? "可用 " + route.goods() + " · 货款 " + money(route.cents())
                        : route.unavailable()) + " · 报价有效 30 秒，第 " + offer.period().expiresDay() + " 日换轮";
    }

    static List<String> nightStatus(NightOffer offer) {
        return nightStatus(offer.period(), offer.status());
    }

    private static List<String> nightStatus(NightMarket.Period period, ServerStoryLedger.RotationStatus status) {
        var receipt = status.receipt();
        return switch (status.state()) {
            case OPEN -> List.of("本轮可交货；两条路线任选其一。第 " + period.expiresDay() + " 日换轮。");
            case COMPLETED -> List.of("本轮已结单 · 货款 " + money(receipt.cents()), "收据 " + receipt.id());
            case PENDING -> List.of("当前经营账户有待核对的交货；请原交货人重新登录。", "待核对收据 " + receipt.id());
            case OTHER_ACCOUNT -> List.of("你已用其他经营身份提交本轮，不能重复交货。", "原收据 " + receipt.id());
        };
    }

    static int pendingMarketCount(ServerPlayer player, String itemId) {
        if (!loaded(player)) return 0;
        var pending = ledger.pending(SpecialFriend.team(player));
        return pending != null && pending.marketDay() != null && pending.marketDay() == TownMarketMod.marketDay(player)
                && !TownMarketMod.hasStorySettlement(pending.id()) ? pending.goods().getOrDefault(itemId, 0) : 0;
    }

    static List<String> deliverNight(ServerPlayer p, String role, BlockPos origin, NightOffer shown, boolean alternate) {
        if (!shown.account().equals(SpecialFriend.team(p))) return List.of("队伍已变化，请重新打开对话。");
        var live = nightOffer(p, role, origin);
        if (live == null || !shown.period().equals(live.period())) return List.of("委托已经换轮或收货岗不可用。");
        String order = live.period().id();
        if (!live.open()) return nightStatus(live);
        if (!shown.open() || p.level().getGameTime() >= shown.expiresAt()) return List.of("报价已过期或状态有变化，请重新打开对话。");
        var previous = alternate ? shown.second() : shown.first();
        var route = alternate ? live.second() : live.first();
        if (!route.unavailable().isEmpty()) return List.of(route.unavailable() + "，没有扣料。", needText(route.needs()));
        if (!route.equals(previous)) return List.of("库存或货款有变化，请重新打开对话确认新报价。");
        var basket = basket(p, route.needs(), false);
        if (basket == null) return List.of("材料未齐，没有扣料。", needText(route.needs()));
        try {
            var receipt = ledger.reserveRotation(live.account(), order, p.getUUID(), TownChapter.today(p.level()),
                    basket.goods(), route.cents(), TownMarketMod.marketDay(p));
            if (receipt == null) return List.of("本期委托已经结单，请查看镇志收据。");
            debit(p, basket, receipt);
            return reply(receipt);
        } catch (IOException | RuntimeException e) {
            TownMarketMod.LOGGER.warn("Could not settle night market order {}", order, e);
            return List.of("收据待核对。已经交料的玩家请重进世界后查收据。");
        }
    }

    private static String money(long cents) {
        return java.math.BigDecimal.valueOf(cents, 2).toPlainString();
    }

    record WarehouseOffer(String account, TeamWarehouse.View view, int count, int due, long expires) {}

    static String pendingWarehouse(UUID id) {
        if (ledger != null) for (var r : ledger.pending().values()) {
            if (!r.id().equals(id) || r.source() == null) continue;
            return "果箱扣货待对账 · " + id + " · " + r.actor() + " · " + r.source() + " · 请求 " + r.goods()
                    + " · 实扣未知（需核对 AE 快照） · 货款 0";
        }
        return "没有匹配的果箱待对账记录。";
    }
    static boolean reconcileWarehouse(UUID id, int observed, String operator, String evidence) throws IOException {
        return ledger != null && ledger.reconcileWarehouse(id, observed, operator, evidence);
    }

    static boolean hasPendingWarehouse(ServerPlayer p) {
        if (!loaded(p)) return false;
        var receipt = ledger.pending(SpecialFriend.team(p));
        return receipt != null && receipt.source() != null;
    }

    static WarehouseOffer warehouseOffer(ServerPlayer p, Offer deskOffer) {
        if (deskOffer == null || deskOffer.task() != 23 || !TownMarketMod.aeAvailable()) return null;
        var view = AeIntegration.queryWarehouse(p, TeamWarehouse.PRESERVES, true);
        int due = ledger.preservesDue(deskOffer.account());
        return new WarehouseOffer(deskOffer.account(), view, (int) Math.min(due, Math.max(0, view.available())), due, deskOffer.expiresAt());
    }

    static String warehouseDetail(WarehouseOffer shown) {
        return shown.view().describe() + " · 本批 " + shown.count() + " · 还欠 " + shown.due() + " 罐 · 货款 0（剧情验收） · 30 秒";
    }

    static List<String> fulfillWarehouse(ServerPlayer p, String role, BlockPos origin, WarehouseOffer shown) {
        if (shown == null || !shown.account().equals(SpecialFriend.team(p))) return List.of("队伍已变化，不扣库存。");
        var past = ledger.completed(shown.account(), 23);
        if (past != null) return reply(past);
        if (p.level().getGameTime() >= shown.expires()) return List.of("公仓报价已过期，请重开对话。");
        var live = warehouseOffer(p, offer(p, role, origin));
        if (live == null) return List.of("订单或收货岗已变化。");
        if (!live.view().ready()) return List.of(live.view().describe());
        if (!live.view().equals(shown.view()) || live.count() != shown.count() || live.due() != shown.due()) return List.of("公仓或数量已变化，请重新查看报价。");
        if (ledger.pending(shown.account()) != null) return List.of("本队已有待核对的收据，不会重复扣料。");
        var anchor = shown.view().anchor();
        int count = shown.count();
        if (count == 0 || AeIntegration.extractPreserves(p, shown.view(), count, true) != count)
            return List.of("授权公仓无足够的标准组件版保藏酱；没有扣料。");
        try {
            var receipt = ledger.reserveWarehouse(shown.account(), p.getUUID(), TownChapter.today(p.level()),
                    Map.of(TeamWarehouse.PRESERVES, count), anchor.receiptSource());
            if (receipt == null) return List.of("本单已结或正在核对。");
            int extracted = AeIntegration.extractPreserves(p, shown.view(), count, false);
            if (extracted == 0) {
                ledger.resolve(receipt, false);
                return List.of("公仓未能取出货物，没有扣料。");
            }
            if (extracted != count) return List.of("AE 只取出 " + extracted + " 罐，待对账。收据 " + receipt.id());
            if (!p.level().getServer().saveEverything(true, true, true)) throw new IOException("AE flush failed");
            ledger.resolve(receipt, true);
            return reply(receipt);
        } catch (IOException | RuntimeException e) {
            TownMarketMod.LOGGER.warn("Warehouse order requires reconciliation for {}", shown.account(), e);
            return List.of("公仓收据待对账，不要再次交料。可在任务页查看待核对编号。");
        }
    }

    private static boolean canReturnBottle(ServerPlayer p, Basket basket) {
        if (p.getInventory().getFreeSlot() >= 0) return true;
        return basket.slots().stream().anyMatch(take -> p.getInventory().getItem(take.slot()).getCount() == take.amount());
    }
    private static List<String> preservesHistory(String account) {
        var lines = new ArrayList<String>();
        lines.add("果箱单 · 已收 " + (2 - ledger.preservesDue(account)) + "/2 · 还欠 " + ledger.preservesDue(account));
        for (var batch : ledger.preservesBatches(account)) lines.add("批次 " + batch.goods().get(TeamWarehouse.PRESERVES)
                + " · " + batch.actor() + " · " + (batch.source() == null ? "柜台" : batch.source()) + " · " + batch.id());
        var complete = ledger.completed(account, 23);
        if (complete != null) lines.add("结单（末批凭证） · " + complete.id());
        return lines;
    }
    private static List<String> reply(ServerStoryLedger.Receipt r) {
        if (r.task() == 23) return preservesHistory(r.account());
        return List.of("已收货：" + r.goods(), "来源：" + (r.source() == null ? "背包柜台" : r.source()),
                "货款：" + money(r.cents()) + " · 收据 " + r.id(),
                r.repeating() ? NightMarket.result(r.order()) : tasks.get(r.task() - 1).hint());
    }
    private static void finish(ServerPlayer p, ServerStoryLedger.Receipt r, boolean verify) throws IOException {
        if (verify) SpecialFriend.saveAndVerify(p, WITNESS, r.id());
        if (r.cents() > 0 && !TownMarketMod.creditStorySettlement(p, r))
            throw new IOException("Market settlement could not be committed");
        ledger.resolve(r, true);
    }
    static void onLogin(ServerPlayer p) {
        if (!loaded(p)) return;
        for (var r : ledger.pending().values()) {
            if (!r.actor().equals(p.getUUID()) || r.source() != null) continue;
            try {
                if (SpecialFriend.hasWitness(p, WITNESS, r.id())) finish(p, r, false);
                else if (!TownMarketMod.hasStorySettlement(r.id())) ledger.resolve(r, false);
                else TownMarketMod.LOGGER.error("Inventory snapshot for paid story receipt {} was restored independently; manual reconciliation required", r.id());
            } catch (IOException e) { TownMarketMod.LOGGER.warn("Story receipt {} still pending", r.id(), e); }
        }
    }

    private static List<ServerStoryPlan.Need> requirements(String account, ServerStoryPlan.Task t) {
        return t.number() == 35 ? List.of(new ServerStoryPlan.Need(trialItem(account), 3)) : t.supplies();
    }
    private static List<ServerStoryPlan.Need> requirements(ServerPlayer p, String account, ServerStoryPlan.Task t) {
        var standard = requirements(account, t);
        if (t.number() == 23) {
            int due = ledger.preservesDue(account);
            return List.of(new ServerStoryPlan.Need(TeamWarehouse.PRESERVES, due > 1 && holds(p, TeamWarehouse.PRESERVES, 2) ? 2 : 1));
        }
        if (t.number() != 27 || basket(p, standard, false) != null) return standard;
        String fish = detail(p, account, "lava_catch");
        if (fish.isEmpty() || fish.equals("minecraft:magma_cream") || !holds(p, fish, 1)) return standard;
        return List.of(new ServerStoryPlan.Need("minecraft:basalt", 4), new ServerStoryPlan.Need(fish, 1));
    }
    private static String trialItem(String account) {
        return "pastry".equals(ledger.trial(account)) ? "townmarket910:night_market_pastry" : "townmarket910:inn_riverfish_meal";
    }
    private static String needText(List<ServerStoryPlan.Need> needs) {
        return needs.stream().map(n -> n.item() + " ×" + n.count()).collect(java.util.stream.Collectors.joining("；"));
    }
    private static Basket basket(ServerPlayer p, List<ServerStoryPlan.Need> requirements) {
        return basket(p, requirements, true);
    }

    private static Basket basket(ServerPlayer p, List<ServerStoryPlan.Need> requirements, boolean payable) {
        var slotAmounts = new LinkedHashMap<Integer, Integer>();
        var items = new LinkedHashMap<String, Integer>();
        var sizes = new LinkedHashMap<String, Integer>();
        boolean paid = payable && TownMarketMod.teamStore().hasTeam(p.getUUID());
        long cents = 0;
        for (var required : requirements) {
            int remaining = required.count();
            for (int slot = 0; slot < Inventory.INVENTORY_SIZE && remaining > 0; slot++) {
                var stack = p.getInventory().getItem(slot);
                if (!matches(stack, required.item())) continue;
                int n = Math.min(remaining, stack.getCount() - slotAmounts.getOrDefault(slot, 0));
                if (n <= 0) continue;
                var id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                slotAmounts.merge(slot, n, Integer::sum);
                items.merge(id, n, Integer::sum);
                remaining -= n;
                sizes.put(id, stack.getMaxStackSize());
            }
            if (remaining != 0) return null;
        }
        if (paid) for (var goods : items.entrySet()) {
            double value = TownMarketMod.sellValue(p, TownMarketMod.marketFor(p), goods.getKey(),
                    sizes.get(goods.getKey()), goods.getValue());
            cents += Math.clamp(Math.round(100 * value), 0, 100_000);
        }
        return new Basket(slotAmounts.entrySet().stream().map(e -> new Take(e.getKey(), e.getValue())).toList(),
                Map.copyOf(items), Math.min(100_000, cents));
    }
    private static boolean matches(ItemStack s, String filter) {
        if (s.isEmpty() || !s.getComponentsPatch().isEmpty()) return false;
        if (filter.startsWith("#")) return s.is(TagKey.create(Registries.ITEM, Identifier.parse(filter.substring(1))));
        return BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(filter);
    }
    private static boolean holds(ServerPlayer p, String id, int amount) {
        for (int i = 0; i < Inventory.INVENTORY_SIZE && amount > 0; i++) {
            var stack = p.getInventory().getItem(i);
            if (matches(stack, id)) amount -= stack.getCount();
        }
        return amount <= 0;
    }
    private static boolean evidence(ServerPlayer p, String account, ServerStoryPlan.Task t) {
        return switch (t.evidence()) {
            case "talk" -> true;
            case "first_supply" -> SpecialFriend.hasCompletedSupply(p);
            case "fish" -> holds(p, "#townmarket910:special_friend_cooked_fish", 1);
            case "harvest" -> townEvidence(p, account, "harvest") && holds(p, "minecraft:carrot", 1);
            case "village" -> townEvidence(p, account, "neighbor_contract") || townEvidence(p, account, "village") || completedAdvancement(p, "village_bounties:local_hero")
                    || p.getStats().getValue(Stats.CUSTOM.get(Stats.TRADED_WITH_VILLAGER)) > 0
                    || townEvidence(p, account, "village_trade");
            case "craft" -> (crafted(p, ModItems.ORCHARD_PRESERVES.get()) || holds(p, TeamWarehouse.PRESERVES, 1))
                    && townEvidence(p, account, "orchard") && townEvidence(p, account, "apiary");
            case "kiln" -> townEvidence(p, account, "kiln");
            case "travel_kit" -> holdsFood(p) && (holds(p, "minecraft:torch", 1) || !travelGear(p).isEmpty());
            case "trial_view" -> townEvidence(p, account, "trial_view") && ledger.progress(account) >= 35;
            case "bridge_sample" -> sampleStillPlaced(p, account);
            case "aquarium" -> townEvidence(p, account, "aquarium");
            case "mining" -> holds(p, "minecraft:copper_ingot", 1);
            case "stock" -> townEvidence(p, account, BOX_EVIDENCE);
            case "public_warehouse" -> gate(p, "opening910_works_signoff");
            case "lookup" -> townEvidence(p, account, LOOKUP_EVIDENCE) || ledger.knows(p.getUUID(), LOOKUP_EVIDENCE);
            case "receipt" -> ledger.completed(account, 23) != null;
            case "nether" -> townEvidence(p, account, "nether_site") || visited(p, "minecraft:the_nether", "minecraft:nether/root");
            case "coast" -> townEvidence(p, account, "coast");
            case "end" -> townEvidence(p, account, "end_site") || visited(p, "minecraft:the_end", "minecraft:end/root");
            case "trial_stock" -> holds(p, trialItem(account), 3);
            case "outcomes" -> tasks.stream().filter(x -> !x.outcome().isEmpty()).allMatch(x -> outcomeReady(p, account, x));
            case "pack_ending" -> gate(p, "opening910_market_bell");
            default -> false;
        };
    }
    private static boolean crafted(ServerPlayer p, net.minecraft.world.item.Item item) {
        return p.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0;
    }

    private static String evidencePrefix(String account, String type) { return "work/" + account + "/" + type + "/"; }
    private static boolean townEvidence(ServerPlayer p, String account, String type) {
        String key = evidencePrefix(account, type);
        return ledger.evidence(p.getUUID()).stream().anyMatch(v -> v.startsWith(key))
                || ledger.evidence(teamWitness(account)).stream().anyMatch(v -> v.startsWith(key));
    }
    private static String detail(ServerPlayer p, String account, String type) {
        String key = evidencePrefix(account, type);
        return java.util.stream.Stream.concat(ledger.evidence(p.getUUID()).stream(), ledger.evidence(teamWitness(account)).stream())
                .filter(v -> v.startsWith(key)).findFirst().map(v -> v.substring(key.length())).orElse("");
    }
    private static UUID teamWitness(String account) {
        return UUID.nameUUIDFromBytes(("townmarket910/work/" + account).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    private static boolean note(ServerPlayer p, String account, String type, String value) {
        try {
            ledger.setEvidence(java.util.Set.of("intake", "travel_kit", "lava_catch", "trim").contains(type) ? p.getUUID() : teamWitness(account),
                    evidencePrefix(account, type), value);
            return true;
        } catch (IOException e) {
            TownMarketMod.LOGGER.warn("Could not save worksite evidence {}", type, e);
            return false;
        }
    }
    private static boolean near(ServerPlayer p, String role, BlockPos pos, int radius) {
        var post = post(p, role);
        return post != null && !TownNpcLoader.visitorPosts(p).isEmpty() && post.pos().distSqr(pos) <= radius * radius;
    }
    private static boolean atStep(ServerPlayer p, int completed) {
        return enabled(p) && SpecialFriend.eligible(p) && !p.isSpectator() && !p.isCreative()
                && p.level().dimension().equals(Level.OVERWORLD) && ledger.progress(SpecialFriend.team(p)) == completed;
    }
    private static String coordinates(BlockPos pos) { return pos.getX() + ", " + pos.getY() + ", " + pos.getZ(); }
    private static boolean bridgePiece(net.minecraft.world.level.block.state.BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return state.is(net.minecraft.tags.BlockTags.WOODEN_FENCES)
                || id.getNamespace().equals("mcwbridges") && id.getPath().endsWith("_bridge_middle");
    }
    private static boolean sampleStillPlaced(ServerPlayer p, String account) {
        String sample = detail(p, account, "bridge_sample");
        int split = sample.indexOf(' ');
        if (split < 1) return false;
        var pos = BlockPos.of(Long.parseLong(sample.substring(0, split)));
        return p.level().getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null
                && near(p, "xu_yang", pos, 24) && bridgePiece(p.level().getBlockState(pos))
                && BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(pos).getBlock()).toString().equals(sample.substring(split + 1));
    }
    static void inspectPlacement(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.isCanceled() || !atStep(p, 15)
                || !bridgePiece(event.getPlacedBlock()) || !near(p, "xu_yang", event.getPos(), 24)) return;
        String id = BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()).toString();
        if (note(p, SpecialFriend.team(p), "bridge_sample", event.getPos().asLong() + " " + id))
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("许秧已登记桥件样品：" + coordinates(event.getPos()) + "。请保留样品并回岗验收。"));
    }

    private static boolean fieldPlayer(ServerPlayer p) {
        return enabled(p) && SpecialFriend.fieldEligible(p) && !p.isCreative() && !p.isSpectator();
    }

    private static void observe(ServerPlayer p, String account, String key, String description) {
        if (!townEvidence(p, account, key) && note(p, account, key, description))
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("镇志已登记 · " + description));
    }

    static void inspectHarvest(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer p) || event.isCanceled() || event.getDrops().isEmpty()) return;
        var state = event.getState();
        if (state.is(Blocks.CARROTS) && state.getBlock() instanceof net.minecraft.world.level.block.CropBlock crop
                && crop.isMaxAge(state) && atStep(p, 8))
            observe(p, SpecialFriend.team(p), "harvest", "成熟胡萝卜 · " + coordinates(event.getPos()));
        if ((state.is(Blocks.COPPER_ORE) || state.is(Blocks.DEEPSLATE_COPPER_ORE) || state.is(Blocks.IRON_ORE)
                || state.is(Blocks.DEEPSLATE_IRON_ORE)) && (atStep(p, 16) || atStep(p, 17)))
            observe(p, SpecialFriend.team(p), "ore_sample", "矿样来源 · " + StoryCompat.id(state) + " · " + coordinates(event.getPos()));
    }

    static void inspectAnimal(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !atStep(p, 9) || event.isCanceled()) return;
        if (event.getTarget() instanceof net.minecraft.world.entity.animal.Animal animal && animal.isFood(event.getItemStack()))
            observe(p, SpecialFriend.team(p), "pasture", "牧场饲喂观察 · " + BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType()));
    }

    static void inspectCatch(ServerPlayer p, net.neoforged.neoforge.event.entity.player.ItemFishedEvent event) {
        if (!fieldPlayer(p) || event.isCanceled() || event.getDrops().isEmpty()) return;
        String account = SpecialFriend.team(p);
        int done = ledger.progress(account);
        var hook = event.getHookEntity();
        if (done >= 4 && done <= 7 && p.level().dimension().equals(Level.OVERWORLD)) {
            for (var stack : event.getDrops()) if (stack.is(net.minecraft.tags.ItemTags.FISHES)) {
                observe(p, account, "catch", "真实鱼获 · " + StoryCompat.id(stack) + " · " + coordinates(hook.blockPosition()));
                break;
            }
        }
        // The addon changes where Aquaculture can fish, not which namespace owns the loot.
        if (done != 26 || !ModList.get().isLoaded("aq2lava") || !p.level().dimension().equals(Level.NETHER)
                || !(hook.isInLava() || p.level().getFluidState(hook.blockPosition()).is(net.minecraft.tags.FluidTags.LAVA)
                || p.level().getFluidState(hook.blockPosition().below()).is(net.minecraft.tags.FluidTags.LAVA))) return;
        for (var stack : event.getDrops()) if (!stack.isEmpty() && stack.getComponentsPatch().isEmpty()
                && (stack.is(net.minecraft.tags.ItemTags.FISHES) || StoryCompat.id(stack).toString().equals("minecraft:magma_cream"))) {
            var id = StoryCompat.id(stack).toString();
            if (!detail(p, account, "lava_catch").equals(id)) note(p, account, "lava_catch", id);
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("祝炘可验收这份岩浆渔获：" + id + "。保留一份并带两块玄武岩回镇。"));
            break;
        }
    }

    static void inspectWorksite(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.isCanceled()
                || event.getHand() != InteractionHand.MAIN_HAND || !fieldPlayer(p) || !p.level().dimension().equals(Level.OVERWORLD)) return;
        String account = SpecialFriend.team(p);
        int done = ledger.progress(account);
        var pos = event.getPos();
        var level = p.level();
        var state = level.getBlockState(pos);
        var id = StoryCompat.id(state).toString();
        if (done == 8 && state.is(Blocks.CARROTS) && state.getBlock() instanceof net.minecraft.world.level.block.CropBlock crop
                && crop.isMaxAge(state) && holds(p, "minecraft:carrot", 1))
            observe(p, account, "harvest", "成熟胡萝卜现场 · " + coordinates(pos));
        if (done == 7 && near(p, "cen_ting", pos, 32)) {
            int fish = StoryCompat.tankFish(state, level.getBlockEntity(pos));
            if (fish > 0) observe(p, account, "aquarium", "Better Fishtanks · " + fish + " 尾 · " + coordinates(pos));
        }
        if (done == 9 && id.equals("animal_feeding_trough:feeding_trough") && near(p, "lu_he", pos, 48)
                && StoryCompat.troughStocked(level.getBlockEntity(pos)))
            observe(p, account, "pasture", "有饲料的饲槽 · " + coordinates(pos));
        if (done >= 10 && done <= 11) {
            if (StoryCompat.orchard(state)) observe(p, account, "orchard", "苗圃 · " + id + " · " + coordinates(pos));
            if (StoryCompat.honeyReady(state)) observe(p, account, "apiary", "成熟蜂箱 · " + id + " · " + coordinates(pos));
        }
        if (done >= 10 && done <= 12 && StoryCompat.kitchen(id) && near(p, "innkeeper", pos, 48))
            observe(p, account, "kitchen", "厨房工位 · " + id + " · " + coordinates(pos));
        if (done >= 12 && done <= 13 && id.equals("easy_villagers:trader"))
            observe(p, account, "neighbor_worksite", "邻里交易工位 · " + id + " · " + coordinates(pos));
        if (done >= 12 && done <= 13 && StoryCompat.waypoint(id))
            observe(p, account, "waypoint", "商路站点 · " + id + " · " + coordinates(pos));
        if (done >= 35 && near(p, "innkeeper", pos, 32) && level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.SignBlockEntity) {
            String sample = StoryCompat.signSample(level.getBlockEntity(pos));
            if (!sample.isEmpty()) observe(p, account, "stall_sign", "商品标牌 · " + sample + " · " + coordinates(pos));
        }
        if (done == 27 && near(p, "zhu_xin", pos, 36)
                && state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                && state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                && (state.is(Blocks.FURNACE) || state.is(Blocks.BLAST_FURNACE) || state.is(Blocks.CAMPFIRE)
                    || state.is(Blocks.SOUL_CAMPFIRE) || state.is(Blocks.SMOKER)))
            observe(p, account, "kiln", "试炉已点火 · " + coordinates(pos));
    }

    record Exhibit(net.minecraft.world.item.Item item, String title, List<String> lines) {}

    static Exhibit exhibit(ServerPlayer p) {
        if (!enabled(p)) return null;
        String account = SpecialFriend.team(p);
        var opening = ledger.opening();
        var sale = ledger.completed(account, 35);
        if (sale == null && opening == null && ledger.progress(account) < 35) return null;
        boolean inTrialReview = ledger.progress(account) == 35 && sale != null;
        String stall = opening == null || inTrialReview ? ledger.trial(account) : opening.stall();
        var lines = new ArrayList<String>();
        lines.add(opening == null || inTrialReview ? "本队试卖 · 已供货三份" : "公共首摊 · 游戏日 " + opening.day());
        if (sale != null) lines.add("本队试卖收据 " + sale.id());
        var period = period(p);
        if (period != null) {
            lines.add("本轮：" + period.theme().title());
            var receipt = ledger.completedRotation(account, period.id());
            lines.add(receipt == null ? "本队尚未供货 · 第 " + period.expiresDay() + " 日换轮"
                    : "本队已供货 · " + receipt.id());
        }
        return new Exhibit("soup".equals(stall) ? ModItems.INN_RIVERFISH_MEAL.get() : ModItems.NIGHT_MARKET_PASTRY.get(),
                stallName(stall), List.copyOf(lines));
    }

    static boolean viewExhibit(ServerPlayer p, BlockPos origin) {
        if (!enabled(p) || !SpecialFriend.eligible(p)
                || !near(p, "innkeeper", origin, 32) || p.distanceToSqr(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5) > 100 || exhibit(p) == null) return false;
        if (atStep(p, 35)) {
            String account = SpecialFriend.team(p);
            var receipt = ledger.completed(account, 35);
            if (receipt != null) observe(p, account, "trial_view", "旅店展台 · " + stallName(ledger.trial(account)) + " · " + receipt.id());
            else if (ledger.progress(account) >= 35) observe(p, account, "trial_view", "旅店展台 · 旧版试卖已归档");
        }
        return true;
    }

    private static boolean completedAdvancement(ServerPlayer p, String id) {
        var adv = owner.getAdvancements().get(Identifier.parse(id));
        return adv != null && p.getAdvancements().getOrStartProgress(adv).isDone();
    }

    private static String travelGear(ServerPlayer p) {
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            var stack = p.getInventory().getItem(slot);
            if (!stack.isEmpty() && StoryCompat.travelGear(stack)) return StoryCompat.id(stack).toString();
        }
        return StoryCompat.equipped(p, StoryCompat::travelGear);
    }

    private static boolean holdsFood(ServerPlayer p) {
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++)
            if (p.getInventory().getItem(slot).has(DataComponents.FOOD)) return true;
        return false;
    }

    static void survey(ServerPlayer p) {
        if (!fieldPlayer(p)) return;
        String account = SpecialFriend.team(p);
        var pos = p.blockPosition();
        var level = p.level();
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return;
        int done = ledger.progress(account);
        if (level.dimension().equals(Level.NETHER)) {
            if (done >= 25 && done <= 27 && !townEvidence(p, account, "nether_site")) {
                var site = StoryCompat.site(level, pos, StoryCompat::nether);
                if (!site.isEmpty()) observe(p, account, "nether_site", "下界实勘 · " + site + " · " + coordinates(pos));
            }
            return;
        }
        if (level.dimension().equals(Level.END)) {
            if (done >= 29 && done <= 31 && !townEvidence(p, account, "end_site")) {
                var site = StoryCompat.site(level, pos, StoryCompat::end);
                if (!site.isEmpty()) observe(p, account, "end_site", "末地实勘 · " + site + " · " + coordinates(pos));
            }
            return;
        }
        if (!level.dimension().equals(Level.OVERWORLD)) return;
        if (done == 7 && !townEvidence(p, account, "aquarium") && near(p, "cen_ting", pos, 24)) {
            var fish = level.getEntities(p, p.getBoundingBox().inflate(6), e -> e.isAlive()
                    && e instanceof net.minecraft.world.entity.animal.fish.AbstractFish && e.isInWater());
            if (!fish.isEmpty()) observe(p, account, "aquarium", "展示水池 · " + coordinates(fish.getFirst().blockPosition()));
        }
        if (done == 13 && p.getStats().getValue(Stats.CUSTOM.get(Stats.TRADED_WITH_VILLAGER)) > 0)
            observe(p, account, "village_trade", "完成过村民交易 · " + p.getGameProfile().name());
        if (done == 13 && !townEvidence(p, account, "village") && TownNpcLoader.visitorPosts(p).isEmpty()) {
            var village = StoryCompat.site(level, pos, StoryCompat::village);
            if (!village.isEmpty()) observe(p, account, "village", "邻村到访 · " + village + " · " + coordinates(pos));
        }
        if (done == 28 && near(p, "ji_huizhou", pos, 32) && !townEvidence(p, account, "travel_kit")) {
            String gear = travelGear(p);
            if (!gear.isEmpty() && holdsFood(p)) observe(p, account, "travel_kit", "行囊替代 · " + gear);
        }
        if (done >= 35 && near(p, "innkeeper", pos, 32)) {
            if (!townEvidence(p, account, "music")) {
                String music = StoryCompat.usedMelody(p.getMainHandItem());
                if (music.isEmpty()) music = StoryCompat.usedMelody(p.getOffhandItem());
                if (!music.isEmpty()) observe(p, account, "music", "旅店表演 · " + music);
            }
            if (!townEvidence(p, account, "player_shop") && completedAdvancement(p, "ketket_shops:sp_adv_2"))
                observe(p, account, "player_shop", "商铺实绩 · 已在 Player Shops 领取一次营业收入（独立账）");
        }
        if (done >= 39 && near(p, "vendor", pos, 36) && !townEvidence(p, account, "trim")) {
            String trim = StoryCompat.equipped(p, StoryCompat::jewelry);
            if (!trim.isEmpty()) observe(p, account, "trim", "开市饰品 · " + trim);
        }
        if (done != 29 || townEvidence(p, account, "coast")) return;
        var terrain = MarketOutpostWorldgen.compactTerrain(level);
        var home = MarketOutpostWorldgen.resolvedOrigin(level);
        if (home == null) return;
        var site = StoryCompat.site(level, pos, StoryCompat::roadside);
        if (!site.isEmpty() && (StoryCompat.coastal(site) || TownNpcLoader.visitorPosts(p).isEmpty())) {
            observe(p, account, "coast", "实地航记 · " + site + " · " + coordinates(pos));
            return;
        }
        boolean afloat = p.isInWater() || p.getVehicle() instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat;
        boolean water = afloat && (level.getBiome(pos).is(net.minecraft.tags.BiomeTags.IS_OCEAN)
                || level.getBiome(pos).is(net.minecraft.tags.BiomeTags.IS_RIVER));
        boolean dock = terrain != null && terrain.harbor() != null
                && pos.distSqr(new BlockPos(terrain.harbor().x(), terrain.harbor().waterY(), terrain.harbor().z())) <= 48 * 48 && afloat;
        int extent = terrain == null ? 1050 : terrain.extent();
        boolean inland = (terrain == null || terrain.harbor() == null) && p.onGround()
                && TownTerritory.distanceTo(home.getX(), home.getZ(), extent, pos.getX(), pos.getZ()) >= 32;
        if (water || dock || inland) observe(p, account, "coast", (inland ? "内陆巡路" : "水路实勘") + " · " + coordinates(pos));
    }

    static void inspectDeliveryBox(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p)
                || event.isCanceled() || !atStep(p, 18)) return;
        String account = SpecialFriend.team(p);
        if (townEvidence(p, account, BOX_EVIDENCE)) return;
        var position = event.getPos();
        if (!near(p, "qiu_li", position, 24)) return;
        var block = p.level().getBlockEntity(position);
        if (!(block instanceof Container box) || block instanceof HopperBlockEntity
                || BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(block.getType()).getNamespace().equals("lootr")
                || block instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity random && random.getLootTable() != null) return;
        long copper = 0;
        for (int slot = 0; slot < box.getContainerSize(); slot++) {
            var stack = box.getItem(slot);
            if (matches(stack, "minecraft:copper_ingot")) copper += stack.getCount();
        }
        String key = "townmarket910_workshop_intake";
        if (p.isShiftKeyDown() && p.getMainHandItem().isEmpty()) {
            if (copper != 0) {
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal("登记前请先取出箱中的铜锭，验收只计真实到货。"));
                return;
            }
            var marker = UUID.randomUUID().toString();
            if (!note(p, account, "intake", position.asLong() + " " + marker)) return;
            block.getPersistentData().putString(key, marker);
            block.setChanged();
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("已登记空铜锭收货箱：" + coordinates(position) + "。请用手搬、漏斗或物品管放入铜锭，再打开同一箱。"));
            return;
        }
        var marker = block.getPersistentData().getStringOr(key, "");
        if (!marker.isEmpty() && copper > 0 && detail(p, account, "intake").equals(position.asLong() + " " + marker)
                && note(p, account, BOX_EVIDENCE, coordinates(position) + " · 到货 " + copper))
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("指定箱位确认铜锭到货 " + copper + "；样品仍留在箱中。"));
    }

    static boolean canClaimOpening(ServerPlayer p) {
        return enabled(p) && ledger.progress(SpecialFriend.team(p)) == 40 && !ledger.knows(p.getUUID(), OPENING_GIFT);
    }

    static String claimOpening(ServerPlayer p) {
        if (!canClaimOpening(p)) return "没有待领的九号窗纪念货签。";
        UUID id = UUID.nameUUIDFromBytes((OPENING_GIFT + "/" + p.getUUID()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        try {
            if (!SpecialFriend.hasWitness(p, GIFT_WITNESS, id)) {
                int slot = p.getInventory().getFreeSlot();
                if (slot < 0) return "背包已满，九号窗纪念货签仍可在这里领取。";
                var token = new ItemStack(Items.PAPER);
                token.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("九号窗纪念货签"));
                token.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                        net.minecraft.network.chat.Component.literal("910 菜市场 · 九盏灯"),
                        net.minecraft.network.chat.Component.literal("全城第一块摊牌：" + stallName(ledger.opening().stall())),
                        net.minecraft.network.chat.Component.literal("留给 " + p.getGameProfile().name()))));
                p.getInventory().setItem(slot, token);
                p.getInventory().setChanged();
                p.getPersistentData().putString(GIFT_WITNESS + "." + id, id.toString());
                p.inventoryMenu.broadcastChanges();
            }
            SpecialFriend.saveAndVerify(p, GIFT_WITNESS, id);
            ledger.remember(p.getUUID(), OPENING_GIFT);
            return "已领九号窗纪念货签。";
        } catch (IOException e) {
            TownMarketMod.LOGGER.warn("Could not confirm opening keepsake for {}", p.getUUID(), e);
            return "领取正在等待对账。请重新打开手册查阅。";
        }
    }

    static boolean canLookup(ServerPlayer p) {
        return enabled(p) && ledger.progress(SpecialFriend.team(p)) == 21;
    }

    static String lookup(ServerPlayer p, boolean desk) {
        if (!canLookup(p)) return "当前没有待查的目录订单。";
        String id = "townmarket910:orchard_preserves";
        if (BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).isEmpty()) return "该世界无法解析这个物品 ID。";
        int quantity = 0;
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            var stack = p.getInventory().getItem(i);
            if (matches(stack, id)) quantity += stack.getCount();
        }
        var view = !desk && TownMarketMod.aeAvailable() ? AeIntegration.queryWarehouse(p, id) : null;
        String pocket = id + " · 背包标准组件 " + quantity;
        String source = view == null ? "背包柜台（未读 AE 网络）"
                : "个人设备：" + view.describe();
        if (!desk && TownMarketMod.aeAvailable()) source += " · " + AeIntegration.showShared(p, id);
        if (!note(p, SpecialFriend.team(p), LOOKUP_EVIDENCE, pocket + " · " + source))
            return "目录已找到，但查库记录暂未写入，请稍后重试。";
        return pocket + " · " + source;
    }

    private static boolean remember(ServerPlayer p, String key) {
        try {
            ledger.remember(p.getUUID(), key);
            return true;
        } catch (IOException e) {
            TownMarketMod.LOGGER.warn("Could not save personal server story evidence {}", key, e);
            return false;
        }
    }

    private static boolean outcomeReady(ServerPlayer p, String account, ServerStoryPlan.Task milestone) {
        if (ledger.progress(account) < milestone.number()) return false;
        int receiptTask = switch (milestone.outcome()) {
            case "河埠" -> 7; case "田牧" -> 10; case "蜂果" -> 11; case "邻里" -> 15;
            case "工坊" -> 18; case "仓储" -> 23; case "下界" -> 27;
            default -> 0;
        };
        // Existing finished nodes are authoritative migration proof for older candidates.
        return receiptTask == 0 || ledger.completed(account, receiptTask) != null;
    }

    private static boolean visited(ServerPlayer p, String dimension, String advancement) {
        var milestone = owner.getAdvancements().get(Identifier.parse(advancement));
        return TownMarketMod.teamStore().hasTeam(p.getUUID()) && TownMarketMod.marketFor(p).visitedDimensions.contains(dimension)
                || milestone != null && p.getAdvancements().getOrStartProgress(milestone).isDone();
    }
    private static boolean gate(ServerPlayer p, String quest) {
        if (!ModList.get().isLoaded("boundless")) return true;
        var result = ServerStoryBoundless.check(owner, p.level(), quest, p.getUUID(),
                TownMarketMod.teamStore().hasTeam(p.getUUID()) ? TownMarketMod.marketFor(p).memberRoles.keySet() : java.util.Set.of());
        return result == ServerStoryBoundless.Result.DONE || result == ServerStoryBoundless.Result.ABSENT
                && !ModList.get().isLoaded("ae2");
    }

    private static String outcomeUse(String outcome) {
        return switch (outcome) {
            case "灶间" -> "晚饭灶间正式收货";
            case "河埠" -> "熟鱼入旅店备料账";
            case "田牧" -> "菜与蛋进早市与烘焙账";
            case "蜂果" -> "保藏酱进入果箱和果点备货";
            case "邻里" -> "登记实地来往和桥件样式";
            case "工坊" -> "样品箱线交工棚维护";
            case "仓储" -> "公仓/柜台果箱单可查";
            case "下界" -> "试炉材料入夜班炉火账";
            case "航记" -> "备用路线入纪回舟镇志";
            default -> "";
        };
    }

    static List<String> journal(ServerPlayer p, int page) {
        if (!enabled(p)) return List.of();
        var account = SpecialFriend.team(p);
        var task = next(account);
        var out = new ArrayList<String>();
        out.add("专属篇 · 已归档 " + ledger.progress(account) + " / 40");
        if (task != null) {
            out.add(task.label() + "：" + task.hint());
            if (task.number() >= 9 && task.number() <= 12) out.add(StoryCompat.season(p.level()));
            var post = post(p, task.speaker());
            if (post != null) out.add((post.role().equals(task.speaker()) ? "岗位：" : "代理岗位：") + TownStory.destination(p, post.role()));
            if (page == 17 && !requirements(account, task).isEmpty()) {
                out.add("材料：" + needText(requirements(account, task)));
                if (task.number() == 27 && !detail(p, account, "lava_catch").isEmpty())
                    out.add("可选原料：本人的岩浆竿鱼获 " + detail(p, account, "lava_catch") + " ×1，替代岩浆膏。");
            }
        }
        if (page == 18) NAMES.forEach((role, name) -> {
            var resident = post(p, role);
            String title = ledger.knows(p.getUUID(), "met/" + role) ? name : "？ 未相识";
            out.add(title + " · " + (resident == null ? "先找到主城" : TownStory.destination(p, resident.role())));
        });
        var pending = ledger.pending(account);
        if (pending != null) out.add("待对账收据 " + pending.id() + " · " + pending.goods()
                + (pending.source() == null ? "" : " · " + pending.source()));
        var opening = ledger.opening();
        if (opening != null) out.add("九盏灯都亮了。首次开市：" + stallName(opening.stall()) + " · 游戏日 " + opening.day());
        if (page == 16) for (var milestone : tasks) {
            if (milestone.outcome().isEmpty()) continue;
            var resident = post(p, milestone.speaker());
            out.add((ledger.unlocked(milestone.number()) ? "已挂牌 · " : "待验收 · ") + milestone.outcome()
                    + " · " + (resident == null ? "等主城登记" : TownStory.destination(p, resident.role()))
                    + " · " + outcomeUse(milestone.outcome()));
        }
        if (page == 17) {
            var period = period(p);
            if (period != null) {
                var theme = period.theme();
                var site = post(p, theme.role());
                var status = ledger.rotationStatus(account, period.id(), p.getUUID());
                out.addFirst("夜市轮换 · " + theme.title() + " · 第 " + period.expiresDay() + " 日换轮");
                int index = 1;
                out.add(index++, "经营账户 · " + (account.startsWith("solo:") ? "个人夜市" : "当前队伍")
                        + " · 余额 " + money(TownMarketMod.nightMarketFor(p).balanceCents()));
                out.add(index++, site == null ? "收货岗暂不可用；请先找到主城。" : "收货岗 · " + TownStory.destination(p, site.role()));
                if (status.state() == ServerStoryLedger.RotationState.OPEN && SpecialFriend.eligible(p)) {
                    out.add(index++, "路线一 · " + needText(theme.first()));
                    out.add(index++, "路线二 · " + needText(theme.alternate()));
                    out.add(index, "两条任选其一；收货岗按随身背包报价，货款进当前经营账户。");
                } else if (status.state() == ServerStoryLedger.RotationState.OPEN) {
                    out.add(index, "先完成当前存档的 Friend 入门条件，再到收货岗交货。");
                } else out.addAll(index, nightStatus(period, status));
                for (var past : ledger.recentRotations(account, 8)) {
                    out.add("游戏日 " + past.day() + " · " + NightMarket.title(past.order()) + " · " + past.goods()
                            + " · 货款 " + money(past.cents()) + " · " + past.id() + " · " + NightMarket.result(past.order()));
                }
            }
            if (ledger.progress(account) >= 22) out.addAll(preservesHistory(account));
            for (String evidence : List.of("catch", "aquarium", "harvest", "pasture", "orchard", "apiary", "kitchen", "village", "village_trade", "neighbor_contract", "neighbor_worksite", "waypoint", "ore_sample", BOX_EVIDENCE, LOOKUP_EVIDENCE, "nether_site", "kiln", "travel_kit", "coast", "end_site", "trial_view", "stall_sign", "player_shop", "music", "trim")) {
                String proof = detail(p, account, evidence);
                if (!proof.isEmpty()) out.add("实地记录 · " + proof);
            }
            for (int i = ledger.progress(account); i > 0; i--) {
                var receipt = ledger.completed(account, i);
                if (receipt != null) out.add("已交 专属篇 " + i + " · " + receipt.goods() + " · " + (receipt.source() == null ? "背包柜台" : receipt.source()) + " · " + money(receipt.cents()) + " · " + receipt.id());
            }
        }
        return out;
    }
    static void copyWitnesses(net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone event) {
        var before = event.getOriginal().getPersistentData();
        var after = event.getEntity().getPersistentData();
        for (String key : before.keySet()) if (key.startsWith(WITNESS + ".") || key.startsWith(GIFT_WITNESS + "."))
            before.getString(key).ifPresent(value -> after.putString(key, value));
    }
}
