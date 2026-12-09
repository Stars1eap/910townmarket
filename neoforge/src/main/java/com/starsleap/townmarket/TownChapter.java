package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.starsleap.townmarket.TownChapterRules.*;

/** Main-thread liaison between personal progress, the inventory and the reserved civic plots. */
final class TownChapter {
    private static final Map<Project, List<Supply>> SUPPLIES = Map.of(
            Project.BRIDGE, List.of(new Supply(Items.SPRUCE_PLANKS, 24, "云杉木板"), new Supply(Items.IRON_INGOT, 4, "铁锭")),
            Project.LAMPS, List.of(new Supply(Items.STONE_BRICKS, 12, "石砖"), new Supply(Items.LANTERN, 3, "灯笼")));
    private static TownChapterStore store;
    private static MinecraftServer owner;
    private static boolean reportedWriteFailure;

    private TownChapter() {}

    static void load(MinecraftServer server) {
        close();
        owner = server;
        try {
            store = TownChapterStore.open(server.getWorldPath(LevelResource.ROOT));
        } catch (IOException error) {
            TownMarketMod.LOGGER.error("Could not load 910 chapter progress; public works disabled for this session", error);
        }
    }

    static void close() {
        store = null;
        owner = null;
        reportedWriteFailure = false;
    }

    static boolean available(ServerLevel level) { return store != null && level.getServer() == owner; }

    static Personal personal(ServerPlayer player) {
        return available(player.level()) ? store.player(player.getUUID()) : Personal.FRESH;
    }

    static void recordTerminal(ServerPlayer player) {
        var current = personal(player);
        if (!current.terminal()) savePersonal(player, current.withTerminal());
    }

    /** Migrate players already carrying a real local terminal; no Creative permission shortcut. */
    private static void observeExistingTerminal(ServerPlayer player) {
        if (personal(player).terminal()) return;
        boolean obtained = TownMarketMod.procurementEnabled() ? ProcurementService.hasTerminal(player)
                : TownMarketMod.teamStore().isAuthorized(player.getUUID()) && TownMarketMod.hasMarketTerminal(player);
        if (obtained) recordTerminal(player);
    }

    static boolean savePersonal(ServerPlayer player, Personal next) {
        if (!available(player.level())) return false;
        try {
            store.writePlayer(player.getUUID(), next);
            return true;
        } catch (IOException error) {
            report(error);
            return false;
        }
    }

    static boolean introduced(ServerPlayer player) {
        return TownVisits.profile(player).knows("vendor") && TownVisits.registered(player);
    }

    static boolean mayTalk(ServerPlayer player, String role) {
        var posts = TownNpcLoader.visitorPosts(player);
        if (!available(player.level()) || !introduced(player) || !hasCast(posts)) return false;
        Beat beat = personal(player).beat();
        return beat.speaker.equals(role) || TownChapterDialogue.memory(personal(player), role) != null;
    }

    static boolean hasCast(Map<String, BlockPos> posts) {
        for (Beat beat : Beat.values()) if (beat != Beat.DONE && !posts.containsKey(beat.speaker)) return false;
        for (Project project : Project.values()) if (TownWorksPlot.find(posts, project) == null) return false;
        return true;
    }

    static List<String> introduction(ServerPlayer player) {
        observeExistingTerminal(player);
        boolean registered = TownVisits.registered(player);
        boolean met = TownVisits.profile(player).knows("vendor");
        boolean terminal = personal(player).terminal();
        return List.of(chapterOne(registered, met, terminal) ? "已完成 · 你已取得自己的 910 菜市场终端。"
                        : "第一章主线 · 从访客名册走到自己的 910 菜市场终端。",
                mark(registered) + MarketTownPlacement.registrationAdvice(player.level().getServer().overworld()) + "。城外可用 /910 town-trail 打听方向。",
                mark(met) + "进市政厅和镇长阿玖见面。",
                mark(terminal) + (TownMarketMod.procurementEnabled()
                        ? "通过采购公函满足团队资格，在阿玖柜台组装终端。"
                        : "通过工作台合成取得授权，或完成阿玖的长期供货取得终端。"),
                "终端放进箱子也不会抹掉这条记录。采购贡献不等于居民好感。",
                "登记并认识阿玖后，第二章可与终端进度并行；北门旧灯委托也仍可接取。");
    }

    private static String mark(boolean done) { return done ? "✓ " : "○ "; }

    static List<String> journal(ServerPlayer player) {
        if (!available(player.level())) return List.of("剧情存档暂不可写，请联系管理员检查存档。", "采购、旧灯与原有服务仍可使用。");
        if (!introduced(player)) return List.of("先完成访客登记，再去市政厅见阿玖。", "第二章从旅店的送餐簿开始。" );
        var posts = TownNpcLoader.visitorPosts(player);
        if (posts.isEmpty()) return List.of("回到 910 菜市场范围后，手册会列出工程和实际岗位。", "当前线索：" + personal(player).beat().goal);
        if (!hasCast(posts)) return List.of("这座城没有配齐第二章的工地和接应人，暂无法接这条线。", "已生成的旧版城镇不回填、不改地形；新建启用结构的世界可体验。");
        Beat beat = personal(player).beat();
        return List.of((beat == Beat.DONE ? "已完成 · " : "下一步 · ") + beat.goal,
                beat == Beat.DONE ? "回访居民时，他们会提起街巷的变化。" : TownStory.destination(player, beat.speaker),
                journalLine(player, Project.BRIDGE), journalLine(player, Project.LAMPS),
                "两处工程各收一份用料，全镇共享；你和居民的故事单独记录。",
                "交料后的两个游戏内午夜分别进入施工和完工。请在工地附近查看变化。");
    }

    static String journalLine(ServerPlayer player, Project project) {
        Works works = works(player.level(), project);
        String text = project.title + " · " + works.phase().title;
        if (works.phase() == Phase.OPEN) return text;
        Phase target = works.target(today(player.level()));
        if (target == works.phase()) return text;
        var plot = TownWorksPlot.find(TownNpcLoader.visitorPosts(player), project);
        if (plot == null || !loaded(player.level(), plot.cells())) return text + "（工地未加载）";
        return text + "（" + plotStatus(player.level(), plot, works, target) + "）";
    }

    private static String plotStatus(ServerLevel level, TownWorksPlot plot, Works works, Phase target) {
        var cells = plot.cells();
        if (!loaded(level, cells)) return "工地未全部加载，请靠近工程入口 " + plot.entry().toShortString();
        var conflict = TownWorksPlot.firstConflict(cells, level::getBlockState, works.phase(), target);
        if (conflict != null) {
            return "暂停：" + conflict.pos().toShortString() + " 应为 "
                    + conflict.at(works.phase()).getBlock().getName().getString();
        }
        var occupied = occupiedCell(level, cells, target);
        return occupied == null ? "等待现场写入" : "请让开施工位置 " + occupied.toShortString();
    }

    static String retry(ServerLevel level, Project project) {
        if (!available(level)) return "剧情存档未加载。";
        var center = MarketOutpostWorldgen.resolvedOrigin(level);
        var plot = TownWorksPlot.find(TownNpcLoader.currentPosts(level), project);
        if (center == null || plot == null) return "没有已登记的工程现场。";
        var current = works(level, project);
        if (current.phase() == Phase.OPEN) return project.title + " · 尚未收料。";
        var target = current.target(today(level));
        if (target == current.phase()) return project.title + " · " + target.title;
        advancePlot(level, center, plot);
        var result = works(level, project);
        return project.title + " · " + result.phase().title + (result.phase() == target ? ""
                : " · " + plotStatus(level, plot, current, target));
    }

    static Works works(ServerLevel level, Project project) {
        if (!available(level)) return Works.OPEN;
        BlockPos center = MarketOutpostWorldgen.resolvedOrigin(level);
        return center == null ? Works.OPEN : store.works(center.asLong(), project);
    }

    static long today(ServerLevel level) { return day(level.getServer().overworld().getOverworldClockTime()); }

    static String materials(Project project) {
        return SUPPLIES.get(project).stream().map(s -> s.name + " ×" + s.count).collect(java.util.stream.Collectors.joining("、"));
    }

    static List<String> donate(ServerPlayer player, Project project) {
        ServerLevel level = player.level();
        var posts = TownNpcLoader.visitorPosts(player);
        var plot = TownWorksPlot.find(posts, project);
        BlockPos center = MarketOutpostWorldgen.resolvedOrigin(level);
        Works current = works(level, project);
        if (!mayTalk(player, project.speaker) || !canFund(personal(player).beat(), project, current)
                || plot == null || center == null || player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(plot.desk())) > 144) return List.of("这笔工程材料不能再收；请查看手册上的当前进度。");
        var cells = plot.cells();
        if (!loaded(level, cells)) return List.of("还有一角工地没加载。请先到工程入口，材料没有扣除。");
        var conflict = TownWorksPlot.firstConflict(cells, level::getBlockState, Phase.OPEN, Phase.OPEN);
        if (conflict != null) return List.of("预留工地已改动。材料没有扣除。", plotStatus(level, plot, current, Phase.OPEN));
        Inventory inventory = player.getInventory();
        var supplies = SUPPLIES.get(project);
        for (Supply supply : supplies) if (supply.available(inventory) < supply.count) {
            return List.of("需要普通材料：" + materials(project) + "。", "请一次备齐，未扣除任何物品。");
        }
        // The world ledger is the one-time acceptance receipt. Main-thread processing serializes simultaneous clicks.
        try {
            store.writeWorks(center.asLong(), project, Works.funded(today(level)));
        } catch (IOException error) {
            report(error);
            return List.of("工程簿暂时不能写入，未收走任何材料。" );
        }
        for (Supply supply : supplies) supply.consume(inventory);
        inventory.setChanged();
        return List.of(project == Project.BRIDGE ? "方栎在用料单画了个榫头：‘正好够。我把两岸的尺寸再量一遍。’"
                        : "闻星给三箱灯都系了红绳：‘明天先立柱，后天再把灯全挂上。’",
                "镇里已收下这一批材料，其他访客不必再交。",
                "过下一次游戏内午夜可看施工，再过一次可来验收。");
    }

    static void tick(MinecraftServer server) {
        if (store == null || server != owner || server.getTickCount() % 20 != 0) return;
        ServerLevel level = server.overworld();
        var posts = TownNpcLoader.currentPosts(level);
        BlockPos center = MarketOutpostWorldgen.resolvedOrigin(level);
        if (center != null && !posts.isEmpty()) {
            for (Project project : Project.values()) {
                var plot = TownWorksPlot.find(posts, project);
                if (plot != null) advancePlot(level, center, plot);
            }
        }
        if (server.getTickCount() % 100 == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                observeExistingTerminal(player);
                if (player.containerMenu instanceof TownJournalMenu journal) journal.refreshChapter();
            }
        }
    }

    private static void advancePlot(ServerLevel level, BlockPos center, TownWorksPlot plot) {
        Works current = works(level, plot.project());
        Phase target = current.target(today(level));
        if (target == current.phase()) return;
        var cells = plot.cells();
        if (!loaded(level, cells) || !TownWorksPlot.matches(cells, level::getBlockState, current.phase(), target)) return;
        if (occupiedCell(level, cells, target) != null) return;
        // Bottom-up, and never rewrite unchanged cells, block entities, or player decorations.
        var ordered = cells.stream().sorted(java.util.Comparator.comparingInt(cell -> cell.pos().getY())).toList();
        for (var cell : ordered) if (!cell.matches(level.getBlockState(cell.pos()), target)) {
            level.setBlock(cell.pos(), cell.at(target), Block.UPDATE_ALL);
        }
        if (!TownWorksPlot.matches(cells, level::getBlockState, target, target)) return;
        try {
            store.writeWorks(center.asLong(), plot.project(), current.withPhase(target));
            TownMarketMod.LOGGER.info("910 public works {} @ {}: {} -> {}", plot.project(), plot.entry(), current.phase(), target);
        } catch (IOException error) {
            report(error);
        }
    }

    private static BlockPos occupiedCell(ServerLevel level, List<TownWorksPlot.Cell> cells, Phase target) {
        for (var cell : cells) {
            if (!cell.matches(level.getBlockState(cell.pos()), target) && !cell.at(target).isAir()
                    && !level.getEntitiesOfClass(LivingEntity.class, new AABB(cell.pos()), LivingEntity::isAlive).isEmpty()) return cell.pos();
        }
        return null;
    }

    private static boolean loaded(ServerLevel level, List<TownWorksPlot.Cell> cells) {
        // Check all touched chunks up front. getChunkNow never requests a ticket.
        for (var cell : cells) {
            var p = cell.pos();
            if (level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) == null) return false;
        }
        return true;
    }

    static boolean thank(ServerPlayer player, Project project) {
        if (!introduced(player) || player.isSpectator()) return false;
        var current = personal(player);
        if (!current.knowsProject(project) || current.hasThanks(project) || works(player.level(), project).phase() != Phase.DONE) return false;
        if (!savePersonal(player, current.withThanks(project))) return false;
        player.sendSystemMessage(Component.literal(project == Project.BRIDGE
                ? "方栎 · ‘来啦？这回不用绕路了。你听，桥面一点儿也不响。’"
                : "闻星 · ‘看见那列暖光了吗？今后晚班回家，脚下有准儿了。多谢你。’").withStyle(ChatFormatting.GOLD));
        return true;
    }

    private static void report(IOException error) {
        if (!reportedWriteFailure) {
            reportedWriteFailure = true;
            TownMarketMod.LOGGER.error("Could not write 910 chapter progress", error);
        }
    }

    private record Supply(Item item, int count, String name) {
        private boolean isPlain(ItemStack stack, ItemStack sample) { return ItemStack.isSameItemSameComponents(stack, sample); }

        int available(Inventory inventory) {
            var sample = new ItemStack(item);
            int total = 0;
            for (var stack : inventory.getNonEquipmentItems()) if (isPlain(stack, sample)) total += stack.getCount();
            return total;
        }

        void consume(Inventory inventory) {
            var sample = new ItemStack(item);
            int left = count;
            for (var stack : inventory.getNonEquipmentItems()) if (isPlain(stack, sample)) {
                int removed = Math.min(left, stack.getCount());
                stack.shrink(removed);
                if ((left -= removed) == 0) break;
            }
        }
    }
}
