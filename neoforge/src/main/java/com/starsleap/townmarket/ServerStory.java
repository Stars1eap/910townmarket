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
    record NightOffer(String account, NightMarket.Period period, NightRoute first, NightRoute second, long expiresAt) {}
    record NightRoute(List<ServerStoryPlan.Need> needs, Map<String, Integer> goods, long cents, String unavailable) {}
    private record Take(int slot, int amount) {}
    private record Basket(List<Take> slots, Map<String, Integer> goods, long cents) {}
    private record Post(String role, BlockPos pos) {}

    static void load(MinecraftServer server) {
        reset();
        try {
            tasks = ServerStoryPlan.load();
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
    private static boolean enabled(ServerPlayer p) { return loaded(p) && SpecialFriend.active(p); }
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
        var basket = basket(p, requirements(account, task));
        if (basket != null && basket.cents() > TownMarketMod.marketFor(p).balanceRoomCents()) return null;
        return new Offer(account, task.number(), ledger.trial(account), basket == null ? Map.of() : basket.goods(),
                basket == null ? 0 : basket.cents(), p.level().getGameTime() + 600);
    }

    static String label(Offer offer) { return tasks.get(offer.task() - 1).label(); }
    static String detail(Offer offer) {
        var task = tasks.get(offer.task() - 1);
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
                if (p.getUUID().equals(pending.actor()) && SpecialFriend.hasWitness(p, WITNESS, pending.id())) {
                    finish(p, pending, true);
                    return reply(pending);
                }
                return List.of("订单收据正在核对。请原交货人重新登录后查询，不要再次交料。");
            }
            var needs = requirements(account, task);
            if (!needs.isEmpty()) {
                var basket = basket(p, needs);
                if (basket == null) return List.of("材料未齐，没有扣料。", needText(needs));
                if (task.number() == 11 && !canReturnBottle(p, basket)) return List.of("请腾出一格，柜台需返还空瓶；没有扣料。");
                var receipt = ledger.reserve(account, task.number(), p.getUUID(), TownChapter.today(p.level()), basket.goods(), basket.cents());
                if (receipt == null) return List.of("本单已被处理，请重开手册。");
                debit(p, basket, receipt);
                return reply(receipt);
            }
            if (choice(shown)) {
                if (!ledger.pick(account, task.number() == 39, choice)) return List.of("请选择暖汤或果点。");
            } else if (task.number() == 40) {
                if (!ledger.openMarket(account, TownChapter.today(p.level()), rotationDays)) return List.of("归档前请核对摊牌。");
            } else {
                if (!evidence(p, account, task)) return List.of("这一项还不能验收。", task.hint());
                if (!ledger.advance(account, task.number())) return List.of("账簿状态已变化，请重新查看。");
            }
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
        TownMarketMod.rollDay(p);
        return new NightOffer(account, period, nightRoute(p, theme.first()), nightRoute(p, theme.alternate()),
                p.level().getGameTime() + 600);
    }

    private static NightRoute nightRoute(ServerPlayer p, List<ServerStoryPlan.Need> needs) {
        var basket = basket(p, needs, false);
        if (!TownMarketMod.teamStore().hasTeam(p.getUUID())) return new NightRoute(needs, Map.of(), 0, "先加入采购队伍");
        if (basket == null) return new NightRoute(needs, Map.of(), 0, "背包材料不齐");
        long cents = 0;
        for (var entry : basket.goods().entrySet()) {
            String id = entry.getKey();
            int count = entry.getValue();
            if (count > TownMarketMod.remainingNightMarketLimit(p, id))
                return new NightRoute(needs, basket.goods(), 0, "今日团队交货额度不足 · " + id);
            var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
            cents += TownMarketMod.nightMarketLineCents(p, id, item.getDefaultMaxStackSize(), count);
        }
        cents = Math.min(cents, 1200);
        if (cents <= 0) return new NightRoute(needs, basket.goods(), 0, "本批物资没有可结算报价");
        if (cents > TownMarketMod.marketFor(p).balanceRoomCents())
            return new NightRoute(needs, basket.goods(), 0, "团队余额已达上限");
        return new NightRoute(needs, basket.goods(), cents, "");
    }

    static String nightRoute(NightOffer offer, boolean alternate) {
        var route = alternate ? offer.second() : offer.first();
        return needText(route.needs()) + " · 来源：随身背包 · "
                + (route.unavailable().isEmpty() ? "可用 " + route.goods() + " · 货款 " + money(route.cents())
                        : route.unavailable()) + " · 报价有效 30 秒，第 " + offer.period().expiresDay() + " 日换轮";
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
        var past = ledger.completedRotation(live.account(), order);
        if (past != null) return reply(past);
        if (p.level().getGameTime() >= shown.expiresAt()) return List.of("报价已过期，请重新打开对话。");
        var pending = ledger.pending(live.account());
        if (pending != null) return List.of("本队已有待核对的交货，请交货人重新登录。", "待核对收据 " + pending.id());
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

    private static boolean canReturnBottle(ServerPlayer p, Basket basket) {
        if (p.getInventory().getFreeSlot() >= 0) return true;
        return basket.slots().stream().anyMatch(take -> p.getInventory().getItem(take.slot()).getCount() == take.amount());
    }
    private static List<String> reply(ServerStoryLedger.Receipt r) {
        return List.of("已收货：" + r.goods(), "货款：" + money(r.cents()) + " · 收据 " + r.id(),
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
            if (!r.actor().equals(p.getUUID())) continue;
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
            case "harvest" -> p.getStats().getValue(Stats.BLOCK_MINED.get(Blocks.CARROTS)) > 0
                    && holds(p, "minecraft:carrot", 1);
            case "village" -> p.getStats().getValue(Stats.CUSTOM.get(Stats.TRADED_WITH_VILLAGER)) > 0;
            case "craft" -> t.number() == 12 ? crafted(p, ModItems.ORCHARD_PRESERVES.get())
                    : hasCraftedFence(p);
            case "mining" -> holds(p, "minecraft:copper_ingot", 1);
            case "stock" -> ledger.knows(p.getUUID(), BOX_EVIDENCE);
            case "public_warehouse" -> gate(p, "opening910_works_signoff");
            case "lookup" -> ledger.knows(p.getUUID(), LOOKUP_EVIDENCE);
            case "receipt" -> ledger.completed(account, 23) != null;
            case "nether" -> visited(p, "minecraft:the_nether", "minecraft:nether/root");
            case "coast" -> holds(p, "minecraft:filled_map", 1) || hasMap(p);
            case "end" -> visited(p, "minecraft:the_end", "minecraft:end/root");
            case "trial_stock" -> holds(p, trialItem(account), 3);
            case "outcomes" -> tasks.stream().filter(x -> !x.outcome().isEmpty()).allMatch(x -> ledger.progress(account) >= x.number());
            case "pack_ending" -> gate(p, "opening910_market_bell");
            default -> false;
        };
    }
    private static boolean hasCraftedFence(ServerPlayer p) {
        var tag = TagKey.create(Registries.ITEM, Identifier.parse("minecraft:wooden_fences"));
        for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) if (crafted(p, holder.value())) return true;
        return false;
    }

    private static boolean crafted(ServerPlayer p, net.minecraft.world.item.Item item) {
        return p.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0;
    }

    static void inspectDeliveryBox(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p)
                || !enabled(p) || p.isSpectator() || ledger.progress(SpecialFriend.team(p)) != 18
                || ledger.knows(p.getUUID(), BOX_EVIDENCE)) return;
        var post = post(p, "qiu_li");
        var position = event.getPos();
        if (post == null || post.pos().distSqr(position) > 24 * 24 || TownNpcLoader.visitorPosts(p).isEmpty()) return;
        var block = p.level().getBlockEntity(position);
        if (!(block instanceof Container box) || block instanceof HopperBlockEntity) return;
        for (int slot = 0; slot < box.getContainerSize(); slot++) {
            if (matches(box.getItem(slot), "minecraft:copper_ingot")) {
                if (remember(p, BOX_EVIDENCE)) p.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "工棚确认收货箱里已有铜锭，样品留在箱里。可以回柜台验收了。"));
                return;
            }
        }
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

    static String lookup(ServerPlayer p) {
        if (!canLookup(p)) return "当前没有待查的目录订单。";
        String id = "townmarket910:orchard_preserves";
        if (BuiltInRegistries.ITEM.getOptional(Identifier.parse(id)).isEmpty()) return "该世界无法解析这个物品 ID。";
        int quantity = p.getInventory().countItem(ModItems.ORCHARD_PRESERVES.get());
        if (!remember(p, LOOKUP_EVIDENCE)) return "目录已找到，但查库记录暂未写入，请稍后重试。";
        return id + " · 背包可用 " + quantity + " · 来源：个人背包，未访问队仓";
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

    private static boolean hasMap(ServerPlayer p) {
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            var stack = p.getInventory().getItem(i);
            if (stack.is(Items.FILLED_MAP) && stack.has(DataComponents.MAP_ID)) return true;
        }
        return false;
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
        return result == ServerStoryBoundless.Result.ABSENT || result == ServerStoryBoundless.Result.DONE;
    }

    static List<String> journal(ServerPlayer p, int page) {
        if (!enabled(p)) return List.of();
        var account = SpecialFriend.team(p);
        var task = next(account);
        var out = new ArrayList<String>();
        out.add("专属篇 · 已归档 " + ledger.progress(account) + " / 40");
        if (task != null) {
            out.add(task.label() + "：" + task.hint());
            var post = post(p, task.speaker());
            if (post != null) out.add((post.role().equals(task.speaker()) ? "岗位：" : "代理岗位：") + TownStory.destination(p, post.role()));
            if (page == 17 && !requirements(account, task).isEmpty()) out.add("材料：" + needText(requirements(account, task)));
        }
        if (page == 18) NAMES.forEach((role, name) -> {
            var resident = post(p, role);
            String title = ledger.knows(p.getUUID(), "met/" + role) ? name : "？ 未相识";
            out.add(title + " · " + (resident == null ? "先找到主城" : TownStory.destination(p, resident.role())));
        });
        var pending = ledger.pending(account);
        if (pending != null) out.add("待对账收据：" + pending.id());
        var opening = ledger.opening();
        if (opening != null) out.add("九盏灯都亮了。首次开市：" + stallName(opening.stall()) + " · 游戏日 " + opening.day());
        if (page == 16) for (var milestone : tasks) {
            if (milestone.outcome().isEmpty()) continue;
            var resident = post(p, milestone.speaker());
            out.add((ledger.unlocked(milestone.number()) ? "已挂牌 · " : "待验收 · ") + milestone.outcome()
                    + " · " + (resident == null ? "等主城登记" : TownStory.destination(p, resident.role())));
        }
        if (page == 17) {
            var period = period(p);
            if (period != null) {
                var theme = period.theme();
                var site = post(p, theme.role());
                var receipt = ledger.completedRotation(account, period.id());
                out.add("夜市轮换 · " + theme.title() + " · 第 " + period.expiresDay() + " 日换轮");
                if (site != null) out.add("收货岗 · " + TownStory.destination(p, site.role()));
                if (receipt == null) {
                    out.add("路线一 · " + needText(theme.first()));
                    out.add("路线二 · " + needText(theme.alternate()));
                    out.add("两条任选其一；到收货岗查看背包来源报价，货款记入团队余额。");
                } else out.add(theme.result());
                for (var past : ledger.recentRotations(account, 8))
                    out.add("游戏日 " + past.day() + " · " + NightMarket.title(past.order()) + " · " + past.goods() + " · 货款 " + money(past.cents()) + " · " + past.id() + " · " + NightMarket.result(past.order()));
            }
            for (int i = ledger.progress(account); i > 0; i--) {
                var receipt = ledger.completed(account, i);
                if (receipt != null) out.add("已交 专属篇 " + i + " · " + receipt.goods() + " · " + receipt.cents() / 100.0 + " · " + receipt.id());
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
