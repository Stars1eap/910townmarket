package com.starsleap.townmarket;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static com.starsleap.townmarket.TownLabScene.Booth;
import static com.starsleap.townmarket.TownLabProgress.Works;

/** Branch-only prototypes. Not part of v0.0.5 repairs or of any existing save. */
final class TownPreviewLab {
    private static final String COMMAND = "town910lab";
    private static final String OPT_IN = "910 lab disposable world";
    private static final Identifier OPTIONAL_ITEM = Identifier.fromNamespaceAndPath("ae2", "certus_quartz_crystal");

    private TownPreviewLab() {}

    static void register(RegisterCommandsEvent event) {
        var open = Commands.literal("open");
        for (Booth booth : Booth.values()) {
            open.then(Commands.literal(booth.id).executes(c -> playerAction(c.getSource().getPlayerOrException(),
                    (p, s, dir) -> nearby(p, s, booth) ? show(p, dir, booth) : tooFar(p))));
        }
        LiteralArgumentBuilder<CommandSourceStack> act = Commands.literal("do");
        for (Action action : Action.values()) {
            act.then(Commands.literal(action.id).executes(c -> playerAction(c.getSource().getPlayerOrException(),
                    (p, s, dir) -> nearby(p, s, action.booth) ? apply(p, s, dir, action) : tooFar(p))));
        }
        event.getDispatcher().register(Commands.literal(COMMAND)
                .requires(source -> enabled(source.getLevel()))
                .then(Commands.literal("build").requires(source -> source.getPlayer() == null
                        && source.permissions().hasPermission(Permissions.COMMANDS_ADMIN)).executes(c -> install(c.getSource())))
                .then(Commands.literal("visit").executes(c -> playerAction(c.getSource().getPlayerOrException(), (p, s, dir) -> {
                    BlockPos at = s.entrance();
                    p.teleportTo(p.level(), at.getX() + .5, at.getY(), at.getZ() + .5, Set.of(), 180, 0, true);
                    line(p, "910 菜市场 · 三联试验场", ChatFormatting.GOLD);
                    line(p, "左边：阿玖 / 沈禾　｜　右边：石岑 / 程栩　｜　身后：待修的桥", ChatFormatting.GRAY);
                    line(p, "右键居民；选项出现在聊天栏，按 T 再点击。物资可从这里领取，不计入正式好感或贡献。", ChatFormatting.WHITE);
                    button(p, "[领取一次试玩物资]", "kit", ChatFormatting.YELLOW);
                    return 1;
                })))
                .then(Commands.literal("kit").executes(c -> playerAction(c.getSource().getPlayerOrException(), (p, s, dir) -> {
                    if (p.distanceToSqr(Vec3.atCenterOf(s.entrance())) > 64) return fail(p, "试玩物资只在入口发放。");
                    var progress = TownLabProgress.load(dir, p.getUUID()).takeKit();
                    if (progress == null) return fail(p, "你已经领过物资了。");
                    progress.save(dir, p.getUUID());
                    give(p, Items.WHEAT, 8);
                    give(p, Items.OAK_PLANKS, 8);
                    give(p, Items.COBBLESTONE, 8);
                    give(p, Items.EMERALD, 5);
                    line(p, "领取：8 小麦 / 8 橡木板 / 8 圆石 / 5 绿宝石", ChatFormatting.GREEN);
                    return 1;
                })))
                .then(open).then(act));
    }

    static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !enabled(player.level())
                || !Files.isRegularFile(directory(player.level()).resolve("scene.txt"))) return;
        line(player, "910 菜市场｜三条候选玩法，一张试玩地图。按 T 可以点击入口。", ChatFormatting.GOLD);
        button(player, "[ 进入三联试玩场 ]", "visit", ChatFormatting.AQUA);
    }

    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !enabled(player.level())) return;
        for (Booth booth : Booth.values()) {
            if (!event.getTarget().entityTags().contains(TownLabScene.TAG + booth.id)) continue;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
            if (event.getHand() == InteractionHand.MAIN_HAND) {
                playerAction(player, (p, scene, dir) -> nearby(p, scene, booth) ? show(p, dir, booth) : tooFar(p));
            }
            break;
        }
    }

    private enum Action {
        PRIVATE("private", Booth.MAYOR), PUBLIC("public", Booth.MAYOR), HEAR("hear", Booth.MILL),
        CLOSE("close", Booth.MAYOR), DELIVER("deliver", Booth.BUYER), BUY("buy", Booth.BUYER),
        SURVEY("survey", Booth.WORKS), BRIDGE("bridge", Booth.WORKS);

        final String id;
        final Booth booth;
        Action(String id, Booth booth) { this.id = id; this.booth = booth; }
    }

    private static Path directory(ServerLevel world) {
        return world.getServer().getWorldPath(LevelResource.ROOT).resolve("data/townmarket910/labs");
    }

    private static boolean enabled(ServerLevel world) {
        if (world.dimension() != Level.OVERWORLD || world.getServer().getWorldGenSettings().options().generateStructures()) return false;
        try {
            Path allow = directory(world).resolve("allow.txt");
            return Files.isRegularFile(allow) && Files.readString(allow).strip().equals(OPT_IN);
        } catch (IOException err) {
            return false;
        }
    }

    private static TownLabScene loadScene(ServerLevel level, Path dir) throws IOException {
        Path marker = dir.resolve("scene.txt");
        if (!Files.exists(marker)) return null;
        try {
            int y = Integer.parseInt(Files.readString(marker).strip());
            if (y < level.getMinY() + 3 || y > level.getMaxY() - 8) throw new NumberFormatException();
            return new TownLabScene(y);
        } catch (NumberFormatException ex) {
            throw new IOException("Invalid scene elevation", ex);
        }
    }

    private static int install(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        if (!enabled(level)) return 0;
        Path dir = directory(level);
        try {
            var scene = loadScene(level, dir);
            if (scene == null) {
                scene = TownLabScene.atGround(level);
                scene.install(level);
                AtomicFiles.writeString(dir.resolve("scene.txt"), scene.y() + "\n", false);
            }
            if (Works.load(dir) == Works.BUILT) scene.repairBridge(level);
            int floor = scene.y();
            source.sendSuccess(() -> Component.literal("910 labs ready (floor Y=" + floor + ") — /town910lab visit"), false);
            return 1;
        } catch (IOException | RuntimeException ex) {
            TownMarketMod.LOGGER.error("Unable to install the disposable 910 demo scene", ex);
            source.sendFailure(Component.literal("Could not install 910 experiment. See the dedicated server log."));
            return 0;
        }
    }

    private static int show(ServerPlayer player, Path dir, Booth booth) throws IOException {
        var progress = TownLabProgress.load(dir, player.getUUID());
        line(player, "━━━━  910 菜市场 · " + booth.title + "  ━━━━", booth.tint);
        switch (booth) {
            case MAYOR -> {
                if (progress.story() == 0) {
                    progress = progress.meetMayor();
                    progress.save(dir, player.getUUID());
                }
                switch (progress.story()) {
                    case 1 -> {
                        line(player, "阿玖：洪水那晚，磨坊借出了两袋公粮，簿上却没记。沈禾补上了欠粮，但他不想让邻居知道是谁断了炊。", ChatFormatting.WHITE);
                        line(player, "借粮缘由可以存入私档，也可以把借粮办法写成匿名的公开规约。你替我去问一问他的意思？", ChatFormatting.GRAY);
                        action(player, "先为沈禾保密，只补档", Action.PRIVATE);
                        action(player, "征得同意后，匿名公开互助办法", Action.PUBLIC);
                    }
                    case 2, 3 -> line(player, "阿玖：沈禾在隔壁磨坊亭。别替他作决定，问问他愿意留下什么。", ChatFormatting.WHITE);
                    case 4, 5 -> action(player, "向阿玖转述沈禾的决定", Action.CLOSE);
                    case 6 -> line(player, "阿玖：簿里只记了粮，没有记人。下次我带你看镇上是怎样存冬粮的。", ChatFormatting.WHITE);
                    default -> line(player, "阿玖：匿名借粮办法贴出来了。以后的乡亲不用为了两袋粮先说明自己的难处。", ChatFormatting.WHITE);
                }
            }
            case MILL -> {
                switch (progress.story()) {
                    case 0, 1 -> line(player, "沈禾：我不缺小麦，需要的是一本能记清人情和账目的簿子。去阿玖那边问问吧。", ChatFormatting.WHITE);
                    case 2 -> action(player, "告诉沈禾：账可以补，名字不会传出去", Action.HEAR);
                    case 3 -> action(player, "询问沈禾：只写规则、不写人，可以吗？", Action.HEAR);
                    case 4, 6 -> line(player, "沈禾：以后来磨坊，不用先报名字。在这条街上，谁也有手头紧的时候。", ChatFormatting.WHITE);
                    default -> line(player, "沈禾：空粮袋可以挂在门外，收到粮的人下次再给别人留一袋。我的名字不用写进去。", ChatFormatting.WHITE);
                }
            }
            case BUYER -> {
                int tier = progress.tier();
                line(player, "验收记录：" + tier + " / 2 个游戏日。交付不产出货币，采购和正式贡献互不影响。", ChatFormatting.GRAY);
                if (tier < 2) {
                    line(player, tier == 0 ? "石岑：先送 8 小麦确认供货，再来领下一张不同的订单。"
                            : "石岑：粮已经入库。跨过游戏午夜后，再交 4 橡木板给粮仓做货架。", ChatFormatting.WHITE);
                    action(player, tier == 0 ? "交付 8 小麦" : "交付 4 橡木板", Action.DELIVER);
                    if (tier == 1 && day(player.level()) <= progress.day()
                            && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
                        player.sendSystemMessage(Component.literal("[ 试玩管理员：将时钟快进一天 ]")
                                .withStyle(ChatFormatting.GRAY).withStyle(style -> style.withUnderlined(true)
                                .withClickEvent(new ClickEvent.SuggestCommand("/time add 24000"))));
                    }
                } else if (progress.bought()) {
                    line(player, "石岑：本轮样品已领完。实际版本会按经营周期安排配额。", ChatFormatting.WHITE);
                } else {
                    action(player, "用 5 绿宝石订购 4 铜锭（仅一次）", Action.BUY);
                }
                line(player, BuiltInRegistries.ITEM.getOptional(OPTIONAL_ITEM).isPresent()
                        ? "可选兼容目录：已探测到 AE2 赛特斯石英；展亭只展示探测结果。"
                        : "可选兼容目录：没有探测到 AE2 赛特斯石英，不显示这条商品。", ChatFormatting.DARK_GRAY);
            }
            case WORKS -> {
                switch (Works.load(dir)) {
                    case BROKEN -> {
                        line(player, "程栩：后面的桥只剩围挡，居民只好绕水渠。我们先把工程登记在公共账本上。", ChatFormatting.WHITE);
                        action(player, "登记桥梁工程 / 查看用料", Action.SURVEY);
                    }
                    case SURVEYED -> {
                        line(player, "程栩：桥面配了扶栏和灯笼，把料交齐，大家走路就不用绕到渠尾了。", ChatFormatting.WHITE);
                        action(player, "交付 8 圆石 + 4 橡木板，合龙亮灯", Action.BRIDGE);
                    }
                    case BUILT -> line(player, "程栩：桥已通行。往入口后方的水渠走，整座桥对这个世界所有人可见。", ChatFormatting.GREEN);
                }
            }
        }
        return 1;
    }

    private static int apply(ServerPlayer player, TownLabScene scene, Path dir, Action action) throws IOException {
        var current = TownLabProgress.load(dir, player.getUUID());
        TownLabProgress next;
        switch (action) {
            case PRIVATE, PUBLIC -> {
                next = current.choose(action == Action.PUBLIC);
                if (next == null) return fail(player, "这一段决定已作出，或者你还没有听阿玖说完。");
                next.save(dir, player.getUUID());
                line(player, "阿玖：我会记住你问事的方式。去隔壁找沈禾。", ChatFormatting.LIGHT_PURPLE);
            }
            case HEAR -> {
                next = current.listenAtMill();
                if (next == null) return fail(player, "先找阿玖商量，或者返回阿玖处回报。");
                next.save(dir, player.getUUID());
                line(player, next.story() == 4 ? "沈禾：多谢。账请对上，别把这段苦日子挂到谁的门上。"
                        : "沈禾：可以。就写『受助者不必署名，愿意的人下次补给别人』，别写人名。", ChatFormatting.YELLOW);
                line(player, "把意见带回阿玖的档案亭。", ChatFormatting.GRAY);
            }
            case CLOSE -> {
                next = current.finishStory();
                if (next == null) return fail(player, "请先听沈禾的决定。已归档的故事不能重交。");
                next.save(dir, player.getUUID());
                return show(player, dir, action.booth);
            }
            case DELIVER -> {
                next = current.deliver(day(player.level()));
                if (next == null) return fail(player, current.tier() == 2 ? "两张验收单已结清。"
                        : "这个游戏日已经验收过。等游戏时钟跨过午夜再回来；任何材料都不会扣。");
                Item material = current.tier() == 0 ? Items.WHEAT : Items.OAK_PLANKS;
                int count = current.tier() == 0 ? 8 : 4;
                if (!has(player, material, count)) return fail(player, "交付失败：背包里的物资未达到订单数量。");
                next.save(dir, player.getUUID());
                remove(player, material, count);
                line(player, "石岑：已验收（" + next.tier() + " / 2）。", ChatFormatting.AQUA);
                return show(player, dir, action.booth);
            }
            case BUY -> {
                next = current.buy();
                if (next == null) return fail(player, "订购资格尚未满足，或你已领过这份样品。");
                if (!has(player, Items.EMERALD, 5)) return fail(player, "需要 5 绿宝石，未扣除任何物品。");
                next.save(dir, player.getUUID());
                remove(player, Items.EMERALD, 5);
                give(player, Items.COPPER_INGOT, 4);
                line(player, "领取 4 铜锭。展亭不回购铜或发放货币。", ChatFormatting.GREEN);
            }
            case SURVEY -> {
                if (Works.load(dir) != Works.BROKEN) return fail(player, "工程已登记或已经竣工。");
                Works.SURVEYED.save(dir);
                return show(player, dir, action.booth);
            }
            case BRIDGE -> {
                if (Works.load(dir) != Works.SURVEYED) return fail(player, "请先登记工程；已竣工的工程不能再次扣料。");
                if (!has(player, Items.COBBLESTONE, 8) || !has(player, Items.OAK_PLANKS, 4))
                    return fail(player, "用料不足。需要 8 圆石及 4 橡木板，两种都齐全才扣除。");
                Works.BUILT.save(dir);
                remove(player, Items.COBBLESTONE, 8);
                remove(player, Items.OAK_PLANKS, 4);
                scene.repairBridge(player.level());
                player.level().players().stream().filter(p -> p.distanceToSqr(Vec3.atCenterOf(scene.entrance())) < 46 * 46)
                        .forEach(p -> line(p, "公共工程｜水渠桥合龙，已撤围挡并亮灯。", ChatFormatting.GREEN));
            }
        }
        return 1;
    }

    private static long day(ServerLevel world) {
        var clock = world.dimensionTypeRegistration().value().defaultClock().orElseThrow();
        return TownLabProgress.day(world.getServer().clockManager().getInstance(clock).totalTicks());
    }

    private static boolean nearby(ServerPlayer player, TownLabScene scene, Booth booth) {
        return player.distanceToSqr(Vec3.atCenterOf(scene.post(booth))) <= 36;
    }

    private static boolean has(ServerPlayer player, Item item, int needed) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (stack.is(item) && (needed -= stack.getCount()) <= 0) return true;
        }
        return false;
    }

    private static void remove(ServerPlayer player, Item item, int needed) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && needed > 0; slot++) {
            var stack = inventory.getItem(slot);
            if (stack.is(item)) needed -= inventory.removeItem(slot, Math.min(needed, stack.getCount())).getCount();
        }
        inventory.setChanged();
    }

    private static void give(ServerPlayer player, Item item, int count) {
        var stack = new ItemStack(item, count);
        player.getInventory().add(stack);
        if (!stack.isEmpty()) player.drop(stack, false, Prediction.SERVER_ONLY);
    }

    private static void action(ServerPlayer player, String text, Action action) {
        button(player, "[ " + text + " ]", "do " + action.id, action.booth.tint);
    }

    private static void button(ServerPlayer player, String text, String command, ChatFormatting tint) {
        player.sendSystemMessage(Component.literal(text).withStyle(tint).withStyle(s -> s.withUnderlined(true)
                .withClickEvent(new ClickEvent.RunCommand("/" + COMMAND + " " + command))));
    }

    private static void line(ServerPlayer player, String text, ChatFormatting tint) {
        player.sendSystemMessage(Component.literal(text).withStyle(tint));
    }

    private static int fail(ServerPlayer player, String text) { line(player, text, ChatFormatting.RED); return 0; }
    private static int tooFar(ServerPlayer player) { return fail(player, "请先走到对应展亭的居民面前。"); }

    @FunctionalInterface
    private interface PlayerAction { int run(ServerPlayer player, TownLabScene scene, Path directory) throws IOException; }

    private static int playerAction(ServerPlayer player, PlayerAction action) {
        if (!enabled(player.level())) return 0;
        Path dir = directory(player.level());
        try {
            var scene = loadScene(player.level(), dir);
            return scene == null ? fail(player, "展亭还没有安装。请从独立服务器控制台运行 town910lab build。")
                    : action.run(player, scene, dir);
        } catch (IOException error) {
            TownMarketMod.LOGGER.error("Could not read or save disposable 910 lab state", error);
            return fail(player, "实验数据无法读写，请查看服务器日志。未继续交易。");
        }
    }
}
