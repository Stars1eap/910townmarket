package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** P1: optional, world-scoped introductory supply order. Called only on the server thread. */
final class SpecialFriend {
    static final String TITLE = "迟到的一锅鱼";
    static final String MEAL = "inn_riverfish_meal";
    static final int COUNT = SpecialFriendStore.COUNT;
    private static final String DEBIT_KEY = "townmarket910_special_friend_debits";
    private static final String REWARD_KEY = "townmarket910_special_friend_rewards";
    private static MinecraftServer server;
    private static SpecialFriendStore store;
    private static boolean enabled;

    static void load(MinecraftServer current) {
        reset();
        var addon = com.starsleap.townmarket.api.FriendExtension.content();
        if (addon == null) return;
        server = current;
        Path world = current.getWorldPath(LevelResource.ROOT);
        Path config = world.resolve("data/townmarket910/config/special-friend.properties");
        try {
            if (Files.notExists(config)) {
                try (var bundled = addon.defaults().get()) {
                    if (bundled == null) throw new IOException("Missing bundled special-friend configuration");
                    AtomicFiles.writeString(config, new String(bundled.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8), false);
                }
            }
            var properties = new java.util.Properties();
            try (var input = Files.newBufferedReader(config)) { properties.load(input); }
            String flag = properties.getProperty("enabled", "true").trim();
            if (!flag.equals("true") && !flag.equals("false")) throw new IOException("Invalid enabled flag in " + config);
            enabled = flag.equals("true");
            store = SpecialFriendStore.open(world);
        } catch (IOException | RuntimeException error) {
            unavailable(error);
        }
    }

    static void reset() { server = null; store = null; enabled = false; }

    private static void unavailable(Exception error) {
        store = null;
        TownMarketMod.LOGGER.error("Special Friend data unavailable; delivery disabled", error);
    }

    static boolean enabledIn(MinecraftServer current) { return store != null && enabled && current == server; }

    static boolean active(ServerPlayer player) {
        return store != null && enabled && player.level().getServer() == server;
    }

    static boolean eligible(ServerPlayer player) {
        return player.level().dimension().equals(Level.OVERWORLD) && fieldEligible(player);
    }

    static boolean fieldEligible(ServerPlayer player) {
        if (!active(player) || !TownVisits.registered(player)) return false;
        var world = player.level().getServer().overworld();
        var post = receivingPost(world);
        if (post == null) return false;
        if (!hasChapterTwo(world)) return TownVisits.profile(player).knows(post.role());
        return TownChapter.personal(player).beat() == TownChapterRules.Beat.DONE && worksDone(world) == 2;
    }

    private record Post(String role, BlockPos pos) {
        String direction() {
            String name = role.equals("vendor") ? "市政厅 · 阿玖（旧城代收）" : "旅店 · 玛拉";
            return name + "（X " + pos.getX() + " / Z " + pos.getZ() + "）";
        }
    }

    private static boolean hasChapterTwo(ServerPlayer player) {
        return hasChapterTwo(player.level());
    }

    private static boolean hasChapterTwo(net.minecraft.server.level.ServerLevel level) {
        var terrain = MarketOutpostWorldgen.compactTerrain(level);
        return terrain != null && terrain.chapterTwoLayout();
    }

    private static int worksDone(ServerPlayer player) {
        return worksDone(player.level());
    }

    private static int worksDone(net.minecraft.server.level.ServerLevel level) {
        int count = 0;
        for (var project : List.of(TownChapterRules.Project.BRIDGE, TownChapterRules.Project.LAMPS)) {
            if (TownChapter.works(level, project).phase() == TownChapterRules.Phase.DONE) count++;
        }
        return count;
    }

    private static Post receivingPost(ServerPlayer player) {
        if (!player.level().dimension().equals(Level.OVERWORLD)) return null;
        return receivingPost(player.level());
    }

    private static Post receivingPost(net.minecraft.server.level.ServerLevel level) {
        var posts = TownNpcLoader.currentPosts(level);
        var inn = posts.get("innkeeper");
        if (inn != null) return new Post("innkeeper", inn);
        var hall = posts.get("vendor");
        return hall == null || hasChapterTwo(level) ? null : new Post("vendor", hall);
    }

    static boolean atPost(ServerPlayer player, String role, BlockPos home) {
        if (!eligible(player) || TownNpcLoader.visitorPosts(player).isEmpty()) return false;
        var post = receivingPost(player);
        return post != null && post.role().equals(role) && home != null && home.distSqr(post.pos()) <= 32 * 32;
    }
    static String team(ServerPlayer player) {
        // Unaffiliated visitors each have a solo order, not the shared market fallback account.
        return TownMarketMod.teamStore().hasTeam(player.getUUID())
                ? "team:" + TownMarketMod.marketFor(player).id : "solo:" + player.getUUID();
    }

    private static int held(ServerPlayer player) {
        int count = 0;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            var stack = player.getInventory().getItem(slot);
            if (stack.is(ModItems.INN_RIVERFISH_MEAL.get())) count += stack.getCount();
        }
        return count;
    }

    static String option(ServerPlayer player) {
        var receipt = store.receipt(team(player));
        if (receipt != null) {
            if (!receipt.complete()) return "查询待确认的收据";
            return (store.readbacks(player.getUUID()) & 1) == 0 ? "问候夜巡的晚饭" : "再聊这顿热饭";
        }
        return store.accepted(player.getUUID()) ? "交付一份旅店炖鱼" : "听听迟到的一锅鱼";
    }

    static List<String> talk(ServerPlayer player, String role, BlockPos home) {
        if (!atPost(player, role, home)) return List.of("收货岗或交货条件已经变化，请查看手册。");
        UUID id = player.getUUID();
        String team = team(player);
        try {
            var receipt = store.receipt(team);
            if (receipt != null && !receipt.complete()) {
                if (receipt.player().equals(id) && witnessed(player, receipt.id())) {
                    confirmSavedPlayer(player, team, receipt);
                }
                receipt = store.receipt(team);
                if (receipt != null && !receipt.complete()) return List.of("这笔订单正在核对交货人的收据，暂不重复收料。", "请交货人重进世界后再查；写盘异常请联系服主。");
            }
            if (receipt != null) {
                boolean first = store.readBack(id, 1);
                return List.of(role.equals("vendor") ? "阿玖把旅店捎来的纸条递给你：夜巡的伙计们出班前都喝上了热汤。"
                                : "玛拉：这回谁也没空着肚子出门。桥通了，却还得有人愿意把晚饭送来。",
                        first ? "手册已记下旅店回访。再聊一次可听送餐后的消息。" : "收据与食谱仍可在手册查阅。",
                        receiptLine(receipt));
            }
            if (store.accept(id)) return List.of("夜巡的人今晚又要赶着吃饭。能给旅店备一份炖鱼吗？",
                    "熟鱼、米或马铃薯，再加胡萝卜。做法见手册「专属任务」。",
                    role.equals("vendor") ? "旧城的旅店没有常设收货岗，由市政厅代收。" : "带一份回来，我在旅店收货。");
            if (held(player) < COUNT) return List.of("现在带着 " + held(player) + " / " + COUNT + " 份。少一份也不收，带齐再来。",
                    "用熟鳕鱼或熟鲑鱼、马铃薯和胡萝卜即可制作；联动食材另见配方。没有扣除任何物品。");
            var intent = store.reserve(team, id, TownChapter.today(player.level()));
            if (intent == null) return List.of("队伍已在处理这笔订单，请查询收据。");
            debit(player, intent.quantity());
            player.getPersistentData().putString(witnessKey(intent.id()), intent.id().toString());
            confirmSavedPlayer(player, team, intent);
            String reward = claimReward(player, team, store.receipt(team));
            return List.of("炖鱼收到了。我让伙计趁热送到值勤室。", reward,
                    "下次来可问问夜巡的晚饭；随后还能听一段送餐回访。", receiptLine(store.receipt(team)));
        } catch (IOException error) {
            TownMarketMod.LOGGER.warn("Could not commit special-friend order for {}", id, error);
            return List.of("账簿暂时写不进去。若已经提交，请查收据，不要再交一份。", "待确认订单可由交货人重新登录后恢复。");
        }
    }

    static boolean hasCompletedSupply(ServerPlayer player) {
        if (!active(player)) return false;
        var receipt = store.receipt(team(player));
        return receipt != null && receipt.complete();
    }

    static boolean hasSecondReply(ServerPlayer player) {
        var receipt = store.receipt(team(player));
        return receipt != null && receipt.complete() && (store.readbacks(player.getUUID()) & 1) != 0;
    }

    static List<String> secondReply(ServerPlayer player, String role) {
        if (!hasSecondReply(player)) return List.of("先问问旅店的晚饭吧。");
        try {
            store.readBack(player.getUUID(), 2);
            return List.of(role.equals("vendor") ? "阿玖：送饭的人后来还托我说声谢谢。停在路边聊两句，也算这座城有人情味。"
                            : "玛拉：上回来取汤的小伙子把空碗还了，还捎来一把花。他说，再走那条桥时，灯已经亮了。",
                    "回访已写入个人镇务手册，换队也能看见。再次做菜不影响首单。");
        } catch (IOException error) {
            TownMarketMod.LOGGER.warn("Could not save special-friend reply", error);
            return List.of("这段回访暂未记入手册，请稍后再问。");
        }
    }

    static void onLogin(ServerPlayer player) {
        if (store == null || player.level().getServer() != server) return;
        store.receipts().forEach((team, receipt) -> {
            if (receipt.rewardPending() && receipt.player().equals(player.getUUID())
                    && hasWitness(player, REWARD_KEY, receipt.id())) {
                try { store.finishReward(team, receipt, player.getUUID()); }
                catch (IOException error) { TownMarketMod.LOGGER.warn("Could not recover special-friend reward {}", receipt.id(), error); }
            }
            if (!receipt.complete() && receipt.player().equals(player.getUUID())) {
                // Login has loaded the same snapshot that contains the inventory.
                try { store.recover(team, receipt, witnessed(player, receipt.id())); }
                catch (IOException error) { TownMarketMod.LOGGER.warn("Could not recover special-friend receipt {}", receipt.id(), error); }
            }
        });
    }

    static void copyDebitWitnesses(net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone event) {
        var before = event.getOriginal().getPersistentData();
        var after = event.getEntity().getPersistentData();
        for (String key : before.keySet()) {
            if (key.startsWith(DEBIT_KEY + ".") || key.startsWith(REWARD_KEY + ".")) before.getString(key).ifPresent(value -> after.putString(key, value));
        }
    }

    private static void debit(ServerPlayer player, int quantity) {
        var inventory = player.getInventory();
        int remaining = quantity;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE && remaining > 0; slot++) {
            var stack = inventory.getItem(slot);
            if (stack.is(ModItems.INN_RIVERFISH_MEAL.get())) {
                int amount = Math.min(remaining, stack.getCount());
                stack.shrink(amount);
                remaining -= amount;
            }
        }
        inventory.setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    private static void confirmSavedPlayer(ServerPlayer player, String team, SpecialFriendStore.Receipt receipt) throws IOException {
        saveAndVerify(player, DEBIT_KEY, receipt.id());
        store.recover(team, receipt, true);
    }

    static void saveAndVerify(ServerPlayer player, String witnessType, UUID receipt) throws IOException {
        // Inventory and its witness must appear in the same readable player snapshot.
        var current = player.level().getServer();
        current.getPlayerList().getPlayerIo().save(player);
        Path file = current.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player.getStringUUID() + ".dat");
        var persisted = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        if (!persisted.getCompound("NeoForgeData").map(tag -> receipt.toString().equals(
                tag.getStringOr(witnessType + "." + receipt, ""))).orElse(false)) {
            throw new IOException("Inventory witness was not saved: " + witnessType);
        }
    }

    private static String witnessKey(UUID id) { return DEBIT_KEY + "." + id; }
    private static boolean witnessed(ServerPlayer player, UUID id) { return hasWitness(player, DEBIT_KEY, id); }
    static boolean hasWitness(ServerPlayer player, String witnessType, UUID id) {
        return id.toString().equals(player.getPersistentData().getStringOr(witnessType + "." + id, ""));
    }

    private static Optional<Map.Entry<String, SpecialFriendStore.Receipt>> pendingReward(ServerPlayer player) {
        var id = player.getUUID();
        return store.receipts().entrySet().stream()
                .filter(entry -> entry.getValue().rewardPending() && entry.getValue().player().equals(id))
                .min(Comparator.<Map.Entry<String, SpecialFriendStore.Receipt>>comparingLong(entry -> entry.getValue().day())
                        .thenComparing(entry -> entry.getValue().id()));
    }

    static boolean hasPendingReward(ServerPlayer player) {
        return active(player) && pendingReward(player).isPresent();
    }

    static String claimReward(ServerPlayer player) {
        if (!active(player)) return "专属记录暂不可用。";
        var pending = pendingReward(player);
        if (pending.isEmpty()) return "没有待领取的纪念物。";
        var order = pending.get();
        return claimReward(player, order.getKey(), order.getValue());
    }

    private static String claimReward(ServerPlayer player, String team, SpecialFriendStore.Receipt receipt) {
        if (!receipt.rewardPending() || !receipt.player().equals(player.getUUID())) return "队伍收据已归档。";
        UUID id = receipt.id();
        if (!hasWitness(player, REWARD_KEY, id)) {
            var inventory = player.getInventory();
            int slot = inventory.getFreeSlot();
            if (slot < 0) return "背包已满：给你留了一份首供纪念货签。腾出一格后可在手册领取。";
            var keepsake = new ItemStack(Items.PAPER);
            keepsake.set(DataComponents.CUSTOM_NAME,
                    Component.translatable("item.townmarket910.inn_first_supply_keepsake"));
            inventory.setItem(slot, keepsake);
            inventory.setChanged();
            player.getPersistentData().putString(REWARD_KEY + "." + id, id.toString());
            player.inventoryMenu.broadcastChanges();
        }
        try {
            saveAndVerify(player, REWARD_KEY, id);
            store.finishReward(team, receipt, player.getUUID());
            return "首供纪念货签已领。队伍收据已归档。";
        } catch (IOException error) {
            TownMarketMod.LOGGER.warn("Could not commit special-friend reward {}", id, error);
            return "交货已结单，纪念物正在核对。可在手册重试或重新登录后查询。";
        }
    }
    static int lastPage(ServerPlayer player) { return active(player) ? store.journalPage(player.getUUID()) : 16; }

    static void rememberPage(ServerPlayer player, int page) {
        if (!active(player)) return;
        try { store.rememberPage(player.getUUID(), page); }
        catch (IOException error) { TownMarketMod.LOGGER.warn("Could not remember special-friend journal page", error); }
    }

    static boolean hasNotice(ServerPlayer player) { return active(player) && !TownNpcLoader.visitorPosts(player).isEmpty(); }

    static List<Component> page(ServerPlayer player, int page) {
        if (!active(player)) return List.of(text(store == null ? "专属记录暂不可用，请联系服主。" : "本世界没有启用专属玩法。原有章节不受影响。"));
        var id = player.getUUID();
        int memories = store.readbacks(id);
        var receipt = store.receipt(team(player));
        var post = receivingPost(player);
        String destination = post == null ? "暂无可用岗位。先按「初识 910」探索并登记；到城后再查本页。" : "收货：" + post.direction();
        String prerequisite = post == null ? "需在主世界找到城镇并登记。"
                : !TownVisits.registered(player) ? "先到南门或北门登记。"
                : hasChapterTwo(player) ? (eligible(player) ? "第二章已归档，柜台已开放。"
                    : "等西市木桥修好、东市暖灯亮起，并归档第二章。当前工程进度 " + worksDone(player) + "/2。")
                : "旧城无第二章工程：登记后与实际收货人对话。";
        if (page == 16) return List.of(intro("story"), text(destination), text(prerequisite),
                text("旅店晚饭：" + ((memories & 1) != 0 ? "已回访" : "未回访") + " · 送餐后记：" + ((memories & 2) != 0 ? "已记录" : "未记录")));
        if (page == 18) return List.of(intro("people"), text(destination), text(prerequisite),
                text(receipt != null && receipt.complete() ? "你可以分别问候夜巡的晚饭、再听一段送餐后记，不必再次交货。"
                        : "旅店的热饭赶不上夜巡出班。和现在负责收货的人聊聊，就能知道缘由。"));
        String status = receipt == null ? (store.accepted(id) && eligible(player) ? "待交付" : eligible(player) ? "可接取" : "未开放")
                : receipt.complete() ? receiptLine(receipt) : "收据核对中 · 不再重复收料";
        String reward = receipt == null || !receipt.complete() ? "实际交货者获一份首供纪念货签；满背包可稍后从手册领取。"
                : receipt.quantity() != COUNT ? "旧收据有效：按当时实收份数保留，不补发实物。"
                : !receipt.player().equals(id) ? "首供纪念货签只给实际交货者；你可以补读食谱和两段回访。"
                : receipt.rewardClaimed() ? "首供纪念货签已领取。" : "你的纪念货签待领取，可点击此页的领取入口。";
        return List.of(intro("orders"), text("迟到的一锅鱼 · " + status), text(destination), text(prerequisite),
                text("食谱：1 份熟鳕鱼、熟鲑鱼或适配熟鱼片，1 份马铃薯或适配米，1 份胡萝卜 → 1 份旅店炖鱼。"),
                text("包中 " + held(player) + " / " + COUNT + " 份。在收货人的对话菜单确认；沿河钓鱼即可备料，无需码头。"), text(reward));
    }

    private static Component intro(String key) {
        return Component.translatable("townmarket910.special.journal.intro." + key);
    }

    private static Component text(String line) { return Component.literal(line); }
    private static String receiptLine(SpecialFriendStore.Receipt receipt) {
        return "已收 " + receipt.quantity() + " 份 · 游戏日 " + receipt.day() + " · 收据 " + receipt.id().toString().substring(0, 8);
    }
}
