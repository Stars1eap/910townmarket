package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** P1: optional, world-scoped introductory supply order. Called only on the server thread. */
final class SpecialFriend {
    static final String TITLE = "迟到的一锅鱼";
    static final String STORY_TAB = "专属剧情";
    static final String ORDERS_TAB = "专属任务";
    static final String PEOPLE_TAB = "专属人物";
    static final String MEAL = "inn_riverfish_meal";
    static final int COUNT = 3;
    private static final String DEBIT_KEY = "townmarket910_special_friend_debits";
    private static MinecraftServer server;
    private static SpecialFriendStore store;
    private static boolean enabled;

    static void load(MinecraftServer current) {
        reset();
        server = current;
        Path world = current.getWorldPath(LevelResource.ROOT);
        Path config = world.resolve("data/townmarket910/config/special-friend.properties");
        try {
            if (Files.notExists(config)) {
                try (var bundled = SpecialFriend.class.getResourceAsStream("/townmarket910/special-friend.properties")) {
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

    private static boolean active(ServerPlayer player) {
        return store != null && enabled && player.level().getServer() == server;
    }

    private static boolean eligible(ServerPlayer player) {
        if (!active(player) || !player.level().dimension().equals(Level.OVERWORLD) || !TownVisits.registered(player)) return false;
        var posts = TownNpcLoader.visitorPosts(player);
        if (posts.isEmpty()) return false;
        var terrain = MarketOutpostWorldgen.compactTerrain(player.level());
        // Only pre-chapter cities bypass chapter two, not a new city with a missing or broken plot.
        if (terrain == null || !terrain.chapterTwoLayout()) return true;
        return TownChapter.personal(player).beat() == TownChapterRules.Beat.DONE
                && TownChapter.works(player.level(), TownChapterRules.Project.BRIDGE).phase() == TownChapterRules.Phase.DONE
                && TownChapter.works(player.level(), TownChapterRules.Project.LAMPS).phase() == TownChapterRules.Phase.DONE;
    }

    static boolean atPost(ServerPlayer player, String role, BlockPos home) {
        if (!eligible(player)) return false;
        var posts = TownNpcLoader.visitorPosts(player);
        BlockPos post = posts.get(role);
        boolean responsible = role.equals("innkeeper") || role.equals("vendor") && !posts.containsKey("innkeeper");
        return responsible && post != null && home != null && home.distSqr(post) <= 32 * 32;
    }

    private static String team(ServerPlayer player) {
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
        return store.accepted(player.getUUID()) ? "交付三份旅店炖鱼" : "听听迟到的一锅鱼";
    }

    static List<String> talk(ServerPlayer player, String role) {
        UUID id = player.getUUID();
        String team = team(player);
        try {
            var receipt = store.receipt(team);
            if (receipt != null && !receipt.complete()) {
                if (receipt.player().equals(id) && witnessed(player, receipt.id())) {
                    confirmSavedPlayer(player, team, receipt);
                }
                receipt = store.receipt(team);
                if (!receipt.complete()) return List.of("这笔订单正在核对交货人的收据，暂不重复收料。", "请交货人重进世界后再查；写盘异常请联系服主。");
            }
            if (receipt != null) {
                boolean first = store.readBack(id, 1);
                return List.of(role.equals("vendor") ? "阿玖把旅店捎来的纸条递给你：夜巡的伙计们出班前都喝上了热汤。"
                                : "玛拉：这回谁也没空着肚子出门。桥通了，却还得有人愿意把晚饭送来。",
                        first ? "手册已记下旅店回访。再聊一次可听送餐后的消息。" : "收据与食谱仍可在手册查阅。",
                        receiptLine(receipt));
            }
            if (store.accept(id)) return List.of("夜巡的人今晚又要赶着吃饭。能给旅店备三碗鱼汤吗？",
                    "熟鱼、米或马铃薯，再加胡萝卜。做法见手册「专属任务」。",
                    role.equals("vendor") ? "旧城的旅店没有常设收货岗，由市政厅代收。" : "带三份回来，我在旅店收货。");
            if (held(player) < COUNT) return List.of("现在带着 " + held(player) + " / " + COUNT + " 份。少一份也不收，带齐再来。",
                    "用熟鳕鱼或熟鲑鱼、马铃薯和胡萝卜即可制作；联动食材另见配方。没有扣除任何物品。");
            var intent = store.reserve(team, id, TownChapter.today(player.level()));
            if (intent == null) return List.of("队伍已在处理这笔订单，请查询收据。");
            debit(player);
            player.getPersistentData().putString(witnessKey(intent.id()), intent.id().toString());
            confirmSavedPlayer(player, team, intent);
            return List.of("三份都收到了。锅里还有热气，我让伙计趁热送到值勤室。", "队伍收据已归档。",
                    "下次来可问问夜巡的晚饭；随后还能听一段送餐回访。", receiptLine(store.receipt(team)));
        } catch (IOException error) {
            TownMarketMod.LOGGER.warn("Could not commit special-friend order for {}", id, error);
            return List.of("账簿暂时写不进去。若已经提交，请查收据，不要再交一份。", "待确认订单可由交货人重新登录后恢复。");
        }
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
            if (key.startsWith(DEBIT_KEY + ".")) before.getString(key).ifPresent(value -> after.putString(key, value));
        }
    }

    private static void debit(ServerPlayer player) {
        var inventory = player.getInventory();
        int remaining = COUNT;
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
        // The receipt only closes after the inventory and its witness are in the same, readable player snapshot.
        var current = player.level().getServer();
        current.getPlayerList().getPlayerIo().save(player);
        Path file = current.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player.getStringUUID() + ".dat");
        var persisted = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        if (!persisted.getCompound("NeoForgeData").map(tag -> receipt.id().toString().equals(
                tag.getStringOr(witnessKey(receipt.id()), ""))).orElse(false)) {
            throw new IOException("Inventory debit witness was not saved");
        }
        store.recover(team, receipt, true);
    }

    private static String witnessKey(UUID id) { return DEBIT_KEY + "." + id; }
    private static boolean witnessed(ServerPlayer player, UUID id) {
        return id.toString().equals(player.getPersistentData().getStringOr(witnessKey(id), ""));
    }

    static List<String> page(ServerPlayer player, int page) {
        if (!active(player)) return List.of(store == null ? "专属记录暂不可用，请联系服主。" : "本世界没有启用专属玩法。原有章节不受影响。",
                "设置位于本存档的 data/townmarket910/config/special-friend.properties，重启后读取。");
        int memories = store.readbacks(player.getUUID());
        var receipt = store.receipt(team(player));
        if (page == 16) return List.of("朋友服专属篇 · 迟到的一锅鱼",
                "桥修好以后，玛拉终于能把热饭及时送到西市。她想请你在下一班夜巡开始前帮厨房备菜。",
                "新城请登记并完成第二章后去旅店。没有第二章工程的旧城，登记后可从现有旅店或市政厅代收岗继续。",
                "旅店晚饭：" + ((memories & 1) != 0 ? "已回访" : "未回访") + " · 送餐后记：" + ((memories & 2) != 0 ? "已记录" : "未记录"));
        if (page == 18) return List.of("玛拉 · 旅店主人。担心的是晚饭凉，不是锅里的鱼太少。",
                "阿玖 · 市政厅。仅在旧城没有旅店岗位时代理这笔供货。",
                "请查看「镇内去处」的实际岗位；若尚未找到城镇，先按「初识 910」探索并登记。",
                "完成首单的队员可以分别回访，不必重复交货。");
        String status = receipt == null ? (store.accepted(player.getUUID()) ? "待交付" : eligible(player) ? "可接取" : "未开放")
                : receipt.complete() ? receiptLine(receipt) : "收据核对中 · 不再重复收料";
        return List.of("首单 · " + status,
                "1 / 渔获：烹熟鳕鱼或鲑鱼。装有联动模组时可在配方中查看额外食材。",
                "2 / 配料：一份熟鱼、一份马铃薯或适配的米、一份胡萝卜，合成一份旅店炖鱼。",
                "3 / 交货：包中 " + held(player) + " / " + COUNT + " 份；到玛拉的对话菜单确认。",
                "奖项：手册食谱、队伍收据和两段回访，不发采购贡献或货款。");
    }

    private static String receiptLine(SpecialFriendStore.Receipt receipt) {
        return "已收三份 · 游戏日 " + receipt.day() + " · 收据 " + receipt.id().toString().substring(0, 8);
    }
}
