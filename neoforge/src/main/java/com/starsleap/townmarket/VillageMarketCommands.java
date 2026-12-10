package com.starsleap.townmarket;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Set;
import java.util.function.BiConsumer;

public final class VillageMarketCommands {
    private static final int LANDING_RADIUS = 8;

    private VillageMarketCommands() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var admin = dispatcher.getRoot().getChild("910").getChild("admin");
        var root = dispatcher.getRoot().getChild("910");
        root.addChild(Commands.literal("town-trail").executes(context -> {
            var player = context.getSource().getPlayerOrException();
            player.sendSystemMessage(Component.literal(travelRumor(player)).withStyle(ChatFormatting.GOLD));
            return 1;
        }).build());
        var migration = Commands.literal("terrain").requires(VillageMarketCommands::isAdmin);
        for (String action : new String[]{"preview", "apply", "rollback"}) {
            var z = Commands.argument("chunkZ", com.mojang.brigadier.arguments.IntegerArgumentType.integer(-1875000, 1875000));
            if (action.equals("preview")) z.executes(context -> terrainCommand(context, action, ""));
            else z.then(Commands.argument("confirmation", com.mojang.brigadier.arguments.StringArgumentType.word())
                    .executes(context -> terrainCommand(context, action,
                            com.mojang.brigadier.arguments.StringArgumentType.getString(context, "confirmation"))));
            migration.then(Commands.literal(action).then(Commands.argument("chunkX",
                    com.mojang.brigadier.arguments.IntegerArgumentType.integer(-1875000, 1875000)).then(z)));
        }
        admin.addChild(migration.build());
        var works = Commands.literal("works-retry").requires(VillageMarketCommands::isAdmin);
        for (var project : TownChapterRules.Project.values()) {
            works.then(Commands.literal(project.name().toLowerCase(java.util.Locale.ROOT)).executes(context -> {
                var source = context.getSource();
                String result = TownChapter.retry(source.getServer().overworld(), project);
                source.sendSuccess(() -> Component.literal(result), false);
                return 1;
            }));
        }
        admin.addChild(works.build());
        admin.addChild(Commands.literal("stall")
                .requires(VillageMarketCommands::isAdmin)
                .then(Commands.literal("locate").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    probeWorldTown(player, (town, failure) -> player.sendSystemMessage(town == null
                            ? Component.literal(failure).withStyle(ChatFormatting.YELLOW)
                            : Component.literal(town.navigationFrom(player)).withStyle(ChatFormatting.GOLD)));
                    return 1;
                }))
                .then(Commands.literal("tp-structure").executes(context -> {
                    forceTeleportWorldTown(context.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("refresh").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    probeWorldTown(player, (town, failure) -> {
                        if (town == null) {
                            player.sendSystemMessage(Component.literal(failure).withStyle(ChatFormatting.YELLOW));
                            return;
                        }
                        MarketOutpostDecorations.repair(town.level(), town.origin());
                        player.sendSystemMessage(Component.literal("已刷新当前加载区块中的城镇旗帜、库存箱和 NPC 登记。")
                                .withStyle(ChatFormatting.GREEN));
                    });
                    return 1;
                }))
                .build());
    }

    private static int terrainCommand(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context,
                                      String action, String token) {
        var source = context.getSource();
        try {
            var chunk = new ChunkPos(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "chunkX"),
                    com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "chunkZ"));
            var message = TownTerrainMaintenance.run(source.getServer().overworld(), chunk, action, token);
            source.sendSuccess(() -> Component.literal(message), !action.equals("preview"));
            return 1;
        } catch (java.io.IOException error) {
            TownMarketMod.LOGGER.error("Could not read or write the 910 terrain snapshot", error);
            source.sendFailure(Component.literal("无法安全读写地表快照；请检查服务器日志。"));
            return 0;
        }
    }

    static String travelRumor(ServerPlayer player) {
        var level = player.level().getServer().overworld();
        if (player.level() != level) return "回到主世界后，再向旅人打听 910 的方向。";
        var layout = MarketTownPlacement.activeLayout(level);
        var center = MarketOutpostWorldgen.resolvedOrigin(level);
        if (center == null && layout != null) center = layout.site();
        if (center == null) return "本存档暂无可靠的 910 菜市场消息。";
        double dx = (double) center.getX() - player.getBlockX(), dz = (double) center.getZ() - player.getBlockZ();
        if (Math.hypot(dx, dz) < 450) return "你已经到了 910 附近。沿城外主路前行，"
                + MarketTownPlacement.registrationAdvice(level) + "。";
        return travelRumor(dx, dz);
    }

    static String travelRumor(double dx, double dz) {
        double distance = Math.hypot(dx, dz);
        if (distance < 450) return "你已经到了 910 附近。沿城外主路找南门或北门，到边境站登记。";
        String[] direction = {"北", "东北", "东", "东南", "南", "西南", "西", "西北"};
        int bearing = Math.floorMod((int) Math.round(Math.atan2(dx, -dz) / (Math.PI / 4)), 8);
        String range = distance > 3000 ? "还有几千格" : distance > 1200 ? "还有一段长路" : "已经不远了";
        return "旅人说：910 在你的" + direction[bearing] + "面，" + range + "。接近后留意田带和城外哨塔。";
    }

    private static boolean isAdmin(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    static void probeWorldTown(ServerPlayer player, BiConsumer<WorldTown, String> result) {
        ServerLevel level = player.level().getServer().overworld();
        if (!isAdmin(player.createCommandSourceStack())) {
            return;
        }
        MarketOutpostWorldgen.locate(level).whenComplete((location, error) -> level.getServer().execute(() -> {
            if (!isActivePlayer(player, level)) {
                return;
            }
            if (!isAdmin(player.createCommandSourceStack())) {
                result.accept(null, "管理员权限已失效，操作已取消。");
            } else if (error != null) {
                TownMarketMod.LOGGER.error("Failed to read the overworld 910 town", error);
                result.accept(null, "读取主世界城镇失败，请稍后重试。");
            } else if (location.status() != MarketOutpostWorldgen.LocationStatus.FOUND) {
                result.accept(null, switch (location.status()) {
                    case STRUCTURES_DISABLED -> "该存档关闭了结构生成，未发现可定位的 910 菜市场。";
                    case NO_LAYOUT -> "该存档没有 910 菜市场的生成记录；传送不会在已有区块补建城镇。";
                    case NO_SITE -> "该存档的首次选址没有找到适合 910 菜市场的地形；传送不会覆盖旧区块重新选址。";
                    case MISSING_START -> "有 910 菜市场的布局记录，但未找到城镇结构。请备份存档，并核对服务端日志。";
                    case NOT_MATERIALIZED -> "找到了 910 菜市场结构，但中心区块没有生成完成标记，暂不传送。请查看服务端日志。";
                    case FOUND -> throw new IllegalStateException("Found town reported as unavailable");
                });
            } else {
                BlockPos origin = location.origin();
                result.accept(new WorldTown(level, origin, MarketOutpostDecorations.northApproach(level, origin)), null);
            }
        }));
    }

    static void forceTeleportWorldTown(ServerPlayer player) {
        if (!isAdmin(player.createCommandSourceStack())) return;
        player.closeContainer();
        player.sendSystemMessage(Component.literal("正在定位 910 菜市场…")
                .withStyle(ChatFormatting.AQUA));
        probeWorldTown(player, (town, failure) -> {
            if (town == null) {
                player.sendSystemMessage(Component.literal(failure).withStyle(ChatFormatting.YELLOW));
                return;
            }
            player.sendSystemMessage(Component.literal("已定位城镇，正在准备北门外道路的落脚点…")
                    .withStyle(ChatFormatting.AQUA));
            ServerLevel level = town.level();
            // loadChunks completes on the server thread while its temporary ticket is still held.
            // Deferring the landing search would allow the destination chunks to unload first.
            MarketOutpostWorldgen.loadChunks(level, ChunkPos.containing(town.approach()), 1)
                    .whenComplete((ignored, error) -> finishWorldTownTeleport(player, town, error));
        });
    }

    private static void finishWorldTownTeleport(ServerPlayer player, WorldTown town, Throwable error) {
        ServerLevel level = town.level();
        if (!isActivePlayer(player, level)) return;
        if (!isAdmin(player.createCommandSourceStack())) {
            player.sendSystemMessage(Component.literal("管理员权限已失效，传送已取消。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (error != null) {
            TownMarketMod.LOGGER.error("Failed to load the 910 town north approach at {}", town.approach(), error);
            player.sendSystemMessage(Component.literal("北门外道路加载失败，请稍后重试。").withStyle(ChatFormatting.RED));
            return;
        }
        Vec3 target = findLanding(player, town);
        boolean airborne = target == null && (player.isCreative() || player.isSpectator());
        if (airborne) target = findAirLanding(player, town);
        if (target == null) {
            player.sendSystemMessage(Component.literal("北门外道路附近没有可用落点，传送已取消。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (!player.teleportTo(level, target.x, target.y, target.z, Set.of(), Direction.SOUTH.toYRot(), 0.0F, true)) {
            player.sendSystemMessage(Component.literal("传送未完成，请稍后重试。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (airborne && player.isCreative()) {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        BlockPos arrived = BlockPos.containing(target);
        player.sendSystemMessage(Component.literal((airborne ? "已抵达 910 菜市场北门外道路上空（" : "已抵达 910 菜市场北门外道路附近（")
                + arrived.getX() + ", " + arrived.getZ() + "）。沿道路向南走，到北门方向办理访客登记，再进城。")
                .withStyle(ChatFormatting.GREEN));
    }

    private static boolean isActivePlayer(ServerPlayer player, ServerLevel level) {
        return !MarketOutpostWorldgen.isStopping(level.getServer()) && player.isAlive()
                && level.getServer().getPlayerList().getPlayer(player.getUUID()) == player;
    }

    private static Vec3 findLanding(ServerPlayer player, WorldTown town) {
        ServerLevel level = town.level();
        BlockPos road = town.approach();
        var terrain = MarketOutpostWorldgen.compactTerrain(level);
        boolean landscaped = terrain != null && terrain.landscaped();
        Vec3 otherGround = null;
        for (int radius = 0; radius <= LANDING_RADIUS; radius++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    BlockPos column = road.offset(dx, 0, dz);
                    if (!loaded(level, column)) continue;
                    int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) - 1;
                    int expected = landscaped ? column.getY() - 1 : surface;
                    int bottom = Math.max(level.getMinY(), expected - 16);
                    int top = Math.min(level.getMaxY() - 3, expected + 16);
                    // Work outwards from the graded road height, not from the highest tree or roof.
                    for (int offset = 0; offset <= 32; offset++) {
                        int y = expected + (offset % 2 == 0 ? -offset / 2 : (offset + 1) / 2);
                        if (y < bottom || y > top) continue;
                        BlockPos floor = column.atY(y);
                        BlockState state = level.getBlockState(floor);
                        if (hazard(state)) continue;
                        double height = state.getCollisionShape(level, floor).max(Direction.Axis.Y);
                        if (height <= 0.0 || height > 1.0) continue;
                        Vec3 target = Vec3.atBottomCenterOf(floor).add(0.0, height, 0.0);
                        var box = EntityTypes.PLAYER.getDimensions().makeBoundingBox(target);
                        if (!safeSpace(player, level, target) || level.noBlockCollision(player, box.move(0.0, -0.001, 0.0))) continue;
                        if (isRoad(state)) return target;
                        if (otherGround == null) otherGround = target;
                    }
                }
            }
        }
        return otherGround;
    }

    private static Vec3 findAirLanding(ServerPlayer player, WorldTown town) {
        ServerLevel level = town.level();
        BlockPos route = town.approach();
        if (!loaded(level, route)) return null;
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, route.getX(), route.getZ());
        for (int rise = 2; rise <= 8; rise++) {
            Vec3 target = Vec3.atBottomCenterOf(route.atY(surface + rise));
            if (safeSpace(player, level, target)) return target;
        }
        return null;
    }

    private static boolean loaded(ServerLevel level, BlockPos pos) {
        ChunkPos chunk = ChunkPos.containing(pos);
        return level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) != null;
    }

    private static boolean safeSpace(ServerPlayer player, ServerLevel level, Vec3 target) {
        var box = EntityTypes.PLAYER.getDimensions().makeBoundingBox(target);
        if (!level.getWorldBorder().isWithinBounds(box) || !level.noCollision(player, box)) return false;
        BlockPos feet = BlockPos.containing(target);
        for (int y = feet.getY(); y < box.maxY; y++) {
            BlockPos body = feet.atY(y);
            if (level.isOutsideBuildHeight(body) || hazard(level.getBlockState(body))) return false;
        }
        return true;
    }

    private static boolean hazard(BlockState state) {
        return !state.getFluidState().isEmpty() || EntityTypes.PLAYER.isBlockDangerous(state);
    }

    private static boolean isRoad(BlockState state) {
        return state.is(Blocks.STONE_BRICK_SLAB) || state.is(Blocks.SPRUCE_SLAB)
                || state.is(Blocks.STONE_BRICK_STAIRS) || state.is(Blocks.SPRUCE_STAIRS)
                || state.is(Blocks.STONE_BRICKS) || state.is(Blocks.POLISHED_ANDESITE)
                || state.is(Blocks.SPRUCE_PLANKS) || state.is(Blocks.DIRT_PATH)
                || state.is(Blocks.CHISELED_STONE_BRICKS) || state.is(Blocks.SMOOTH_STONE)
                || state.is(Blocks.POLISHED_DEEPSLATE);
    }

    private static String directionTo(ServerPlayer player, BlockPos target) {
        double x = target.getX() + 0.5 - player.getX();
        double z = target.getZ() + 0.5 - player.getZ();
        double angle = Math.toDegrees(Math.atan2(-z, x));
        if (angle >= -22.5 && angle < 22.5) {
            return "东";
        }
        if (angle >= 22.5 && angle < 67.5) {
            return "东北";
        }
        if (angle >= 67.5 && angle < 112.5) {
            return "北";
        }
        if (angle >= 112.5 && angle < 157.5) {
            return "西北";
        }
        if (angle >= 157.5 || angle < -157.5) {
            return "西";
        }
        if (angle >= -157.5 && angle < -112.5) {
            return "西南";
        }
        if (angle >= -112.5 && angle < -67.5) {
            return "南";
        }
        return "东南";
    }

    record WorldTown(ServerLevel level, BlockPos origin, BlockPos approach) {
        String navigationFrom(ServerPlayer player) {
            String coordinates = "主世界 · 城镇中心（" + origin.getX() + ", " + origin.getY() + ", " + origin.getZ()
                    + "）· 北门外道路（" + approach.getX() + ", " + approach.getZ() + "）";
            if (player.level() != level) {
                return coordinates + "。请返回主世界按坐标前往，或使用 /910 admin stall tp-structure。";
            }
            double distance = Math.hypot(approach.getX() + 0.5 - player.getX(),
                    approach.getZ() + 0.5 - player.getZ());
            if (distance < 1.0) {
                return coordinates + "。距道路落点的水平距离不足 1 格。";
            }
            return coordinates + "。向" + directionTo(player, approach) + "约 " + Math.round(distance)
                    + " 格可到达道路落点（水平距离）。";
        }
    }

}
