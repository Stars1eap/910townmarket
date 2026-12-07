package com.starsleap.townmarket;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

public final class VillageMarketCommands {
    private static final int TELEPORT_LOAD_RADIUS = 2;
    private static final Map<UUID, Long> LAST_EMPTY_FEEDBACK = new HashMap<>();

    private VillageMarketCommands() {
    }

    static void resetRuntimeState() {
        LAST_EMPTY_FEEDBACK.clear();
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        CommandNode<CommandSourceStack> admin = dispatcher.getRoot()
                .getChild("910")
                .getChild("admin");
        if (admin == null) {
            return;
        }
        admin.addChild(Commands.literal("stall")
                .requires(VillageMarketCommands::isAdmin)
                .then(Commands.literal("list").executes(context -> list(
                        context.getSource().getPlayerOrException()
                )))
                .then(Commands.literal("nearest").executes(context -> locateNearest(
                        context.getSource().getPlayerOrException()
                )))
                .then(Commands.literal("locate").executes(context -> locateStructure(
                        context.getSource().getPlayerOrException(),
                        false
                )))
                .then(Commands.literal("tp-structure").executes(context -> locateStructure(
                        context.getSource().getPlayerOrException(),
                        true
                )))
                .then(Commands.literal("tp-nearest").executes(context -> teleportNearest(
                        context.getSource().getPlayerOrException()
                )))
                .then(Commands.literal("tp")
                        .then(Commands.argument("index", IntegerArgumentType.integer(1, 999))
                                .executes(context -> teleport(
                                        context.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(context, "index")
                                ))))
                .then(Commands.literal("refresh").executes(context -> refreshStructure(
                        context.getSource().getPlayerOrException()
                )))
                .build());
    }

    private static boolean isAdmin(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    private static int list(ServerPlayer player) {
        List<StallLocation> stalls = stalls(player);
        if (stalls.isEmpty()) {
            player.sendSystemMessage(Component.literal(
                    "尚未登记 910 城镇。"
                            + "请先在管理员界面读取当前世界生成城镇的结构坐标。"
            ).withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        player.sendSystemMessage(Component.literal("已记录的 910菜市场城镇：")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (int index = 0; index < stalls.size(); index++) {
            StallLocation stall = stalls.get(index);
            BlockPos destination = northApproach(player, stall);
            player.sendSystemMessage(Component.literal(
                    "[" + (index + 1) + "] " + shortDimension(stall.dimension)
                            + " · " + directionTo(player, destination)
                            + " · 北门内主街 " + destination.getX() + ", " + destination.getZ()
                            + " · " + (int) Math.sqrt(player.distanceToSqr(
                            destination.getX() + 0.5,
                            destination.getY() + 1,
                            destination.getZ() + 0.5
                    )) + " 格"
            ).withStyle(ChatFormatting.GRAY));
        }
        player.sendSystemMessage(Component.literal(
                "传送：/910 admin stall tp <编号> 或 /910 admin stall tp-nearest"
        ).withStyle(ChatFormatting.AQUA));
        return stalls.size();
    }

    static int locateNearest(ServerPlayer player) {
        if (!player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            player.sendSystemMessage(Component.literal(
                    "910菜市场城镇是隐蔽探索目标，仅管理员可以查询坐标。"
            ).withStyle(ChatFormatting.RED));
            return 0;
        }
        StallLocation stall = nearestLocation(player);
        if (stall == null) {
            long now = System.currentTimeMillis();
            long previous = LAST_EMPTY_FEEDBACK.getOrDefault(player.getUUID(), 0L);
            if (now - previous >= 15000L) {
                LAST_EMPTY_FEEDBACK.put(player.getUUID(), now);
                player.sendSystemMessage(Component.literal(
                        "当前维度还没有已登记城镇。"
                                + "可在“910菜市场城镇”中使用世界生成城镇定位。"
                ).withStyle(ChatFormatting.YELLOW));
            }
            return 0;
        }
        BlockPos destination = northApproach(player, stall);
        double distance = Math.sqrt(player.distanceToSqr(
                destination.getX() + 0.5,
                destination.getY() + 1,
                destination.getZ() + 0.5
        ));
        player.sendSystemMessage(Component.literal(
                "最近城镇：" + shortDimension(stall.dimension)
                        + " · " + directionTo(player, destination)
                        + " · 北门内主街 " + destination.getX() + ", " + destination.getZ()
                        + " · 距离 " + (int) distance + " 格"
        ).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    static void probeWorldTown(ServerPlayer player, BiConsumer<WorldTown, String> result) {
        ServerLevel level = player.level().getServer().overworld();
        if (!isAdmin(player.createCommandSourceStack())) {
            return;
        }
        MarketOutpostWorldgen.locate(level).whenComplete((origin, error) -> level.getServer().execute(() -> {
            if (!isActivePlayer(player, level)) {
                return;
            }
            if (!isAdmin(player.createCommandSourceStack())) {
                result.accept(null, "管理员权限已失效，操作已取消。");
            } else if (error != null) {
                TownMarketMod.LOGGER.error("Failed to read the overworld 910 town", error);
                result.accept(null, "读取主世界城镇失败，请稍后重试。");
            } else if (origin == null) {
                result.accept(null, "当前存档没有可定位的 910 城镇。建筑生成关闭或缺少合适地形时，城镇不会生成。");
            } else {
                result.accept(new WorldTown(level, origin, MarketOutpostDecorations.northApproach(level, origin)), null);
            }
        }));
    }

    static void forceTeleportWorldTown(ServerPlayer player) {
        if (!isAdmin(player.createCommandSourceStack())) {
            return;
        }
        player.closeContainer();
        player.sendSystemMessage(Component.literal("正在准备 910 城镇北门外道路的固定落脚点…")
                .withStyle(ChatFormatting.AQUA));
        probeWorldTown(player, (town, failure) -> {
            if (town == null) {
                player.sendSystemMessage(Component.literal(failure).withStyle(ChatFormatting.YELLOW));
                return;
            }
            ServerLevel level = town.level();
            BlockPos road = town.approach();
            MarketOutpostWorldgen.loadChunks(level, ChunkPos.containing(road), 1).whenComplete((ignored, error) ->
                    level.getServer().execute(() -> finishWorldTownTeleport(player, town, error)));
        });
    }

    private static void finishWorldTownTeleport(ServerPlayer player, WorldTown town, Throwable error) {
        ServerLevel level = town.level();
        if (!isActivePlayer(player, level)) {
            return;
        }
        if (!isAdmin(player.createCommandSourceStack())) {
            player.sendSystemMessage(Component.literal("管理员权限已失效，传送已取消。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (error != null) {
            TownMarketMod.LOGGER.error("Failed to load the 910 town north approach at {}", town.approach(), error);
            player.sendSystemMessage(Component.literal("北门外道路加载失败，请稍后重试。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        Vec3 target = findNorthRoadLanding(player, town);
        if (target == null) {
            player.sendSystemMessage(Component.literal("北门外道路的固定落脚点无法安全站立，传送已取消。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        boolean arrived = player.teleportTo(level, target.x, target.y, target.z, Set.of(),
                Direction.SOUTH.toYRot(), 0.0F, true);
        if (!arrived) {
            player.sendSystemMessage(Component.literal("传送未完成，请稍后重试。")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        player.sendSystemMessage(Component.literal(
                "已抵达主世界的 910 城镇北门外道路（" + town.approach().getX() + ", "
                        + town.approach().getZ() + "）。沿路向南走即可到达北门。"
        ).withStyle(ChatFormatting.GREEN));
    }

    private static boolean isActivePlayer(ServerPlayer player, ServerLevel level) {
        return player.isAlive() && level.getServer().getPlayerList().getPlayer(player.getUUID()) == player;
    }

    private static Vec3 findNorthRoadLanding(ServerPlayer player, WorldTown town) {
        ServerLevel level = town.level();
        BlockPos road = town.approach();
        ChunkPos chunk = ChunkPos.containing(road);
        if (level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) == null) {
            return null;
        }
        MarketTownHeightGrid terrain = MarketOutpostWorldgen.compactTerrain(level);
        BlockPos feet = terrain != null && terrain.landscaped()
                ? road
                : road.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, road.getX(), road.getZ()));
        BlockPos floor = feet.below();
        if (level.isOutsideBuildHeight(floor) || level.isOutsideBuildHeight(feet.above())) {
            return null;
        }
        for (BlockPos pos : List.of(floor, feet, feet.above())) {
            BlockState state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty() || EntityTypes.PLAYER.isBlockDangerous(state)) {
                return null;
            }
        }
        double surfaceHeight = level.getBlockState(floor).getCollisionShape(level, floor).max(Direction.Axis.Y);
        if (surfaceHeight <= 0.0 || surfaceHeight > 1.0) {
            return null;
        }
        // Dirt paths and stairs can have partial collision shapes at the fixed landing column.
        Vec3 target = Vec3.atBottomCenterOf(floor).add(0.0, surfaceHeight, 0.0);
        var standingBox = EntityTypes.PLAYER.getDimensions().makeBoundingBox(target);
        return level.getWorldBorder().isWithinBounds(standingBox)
                && level.noCollision(player, standingBox)
                && !level.noBlockCollision(player, standingBox.move(0.0, -1.0E-3, 0.0))
                ? target : null;
    }

    private static int locateStructure(ServerPlayer player, boolean teleport) {
        if (!(player.level() instanceof ServerLevel level)) {
            return 0;
        }
        if (!player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            player.sendSystemMessage(Component.literal(
                    "910菜市场城镇定位仅限管理员使用。"
            ).withStyle(ChatFormatting.RED));
            return 0;
        }
        StallLocation recorded = nearestLocation(player);
        if (recorded != null && recorded.dimension.equals(
                level.dimension().identifier().toString())) {
            BlockPos destination = northApproach(level, recorded.pos);
            player.sendSystemMessage(Component.literal(
                    "世界生成城镇：" + directionTo(player, destination)
                            + " · 北门内主街 " + destination.getX() + ", "
                            + destination.getZ()
            ).withStyle(ChatFormatting.GREEN));
            if (teleport) {
                beginTownArrival(player, level, recorded.pos);
            }
            return 1;
        }
        player.sendSystemMessage(Component.literal(
                "正在读取维度原点的 910 城镇世界生成结构；不会临时创建建筑。"
        ).withStyle(ChatFormatting.AQUA));
        UUID playerId = player.getUUID();
        MarketOutpostWorldgen.locate(level).whenComplete((found, error) ->
                level.getServer().execute(() -> {
            ServerPlayer current = level.getServer()
                    .getPlayerList()
                    .getPlayer(playerId);
            if (current == null || current.isRemoved() || current.level() != level) {
                return;
            }
            if (error != null) {
                TownMarketMod.LOGGER.error(
                        "Failed to read the worldgen 910 town source chunk",
                        error
                );
                current.sendSystemMessage(Component.literal(
                        "读取世界生成城镇失败，请查看 latest.log。"
                ).withStyle(ChatFormatting.RED));
                return;
            }
            if (found == null) {
                current.sendSystemMessage(Component.literal(
                        "当前存档没有 910 城镇世界生成结构。"
                                + "请确认开启了“生成建筑”，并使用当前版本创建新世界；"
                                + "旧存档不会补生成城镇。"
                ).withStyle(ChatFormatting.YELLOW));
                return;
            }
            BlockPos destination = northApproach(level, found);
            double distance = Math.sqrt(current.distanceToSqr(
                    destination.getX() + 0.5,
                    destination.getY() + 1,
                    destination.getZ() + 0.5
            ));
            current.sendSystemMessage(Component.literal(
                    "世界生成城镇：中心 " + found.getX() + ", " + found.getZ()
                            + " · 北门内主街 " + destination.getX() + ", "
                            + destination.getZ() + " · 约 " + (int) distance + " 格"
            ).withStyle(ChatFormatting.GREEN));
            if (teleport) {
                beginTownArrival(current, level, found);
            }
        }));
        return 1;
    }

    private static int refreshStructure(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return 0;
        }
        StallLocation recorded = nearestLocation(player);
        if (recorded == null || !recorded.dimension.equals(
                level.dimension().identifier().toString())) {
            player.sendSystemMessage(Component.literal(
                    "正在读取世界生成城镇结构并准备刷新；不会新增建筑。"
            ).withStyle(ChatFormatting.AQUA));
            UUID playerId = player.getUUID();
            MarketOutpostWorldgen.locate(level).whenComplete((found, error) ->
                    level.getServer().execute(() -> {
                ServerPlayer current = level.getServer()
                        .getPlayerList()
                        .getPlayer(playerId);
                if (current == null || current.isRemoved() || current.level() != level) {
                    return;
                }
                if (error != null || found == null) {
                    current.sendSystemMessage(Component.literal(
                            "当前存档没有可刷新的 910 城镇世界生成结构。"
                                    + "旧存档不会补生成城镇。"
                    ).withStyle(ChatFormatting.YELLOW));
                    return;
                }
                beginTownRefresh(current, level, found);
            }));
            return 1;
        }
        beginTownRefresh(player, level, recorded.pos);
        return 1;
    }

    private static void beginTownArrival(ServerPlayer player, ServerLevel level, BlockPos origin) {
        queueTeleport(player, level, MarketOutpostDecorations.townArrival(level, origin), "北门内主街", origin);
    }

    private static void beginTownRefresh(ServerPlayer player, ServerLevel level, BlockPos origin) {
        MarketOutpostWorldgen.locate(level).whenComplete((found, error) -> level.getServer().execute(() -> {
            if (player.isRemoved()) {
                return;
            }
            if (error != null || !origin.equals(found)) {
                player.sendSystemMessage(Component.literal("当前存档没有可刷新的 910 城镇。")
                        .withStyle(ChatFormatting.YELLOW));
                return;
            }
            MarketOutpostDecorations.repair(level, origin);
            player.sendSystemMessage(Component.literal("已刷新当前加载区块中的城镇旗帜、库存箱和 NPC 登记。")
                    .withStyle(ChatFormatting.GREEN));
        }));
    }

    private static int teleportNearest(ServerPlayer player) {
        StallLocation stall = nearestLocation(player);
        if (stall == null) {
            return locateStructure(player, true);
        }
        return doTeleport(player, stall);
    }

    private static int teleport(ServerPlayer player, int index) {
        List<StallLocation> stalls = stalls(player);
        if (index < 1 || index > stalls.size()) {
            player.sendSystemMessage(Component.literal("城镇编号不存在。")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        return doTeleport(player, stalls.get(index - 1));
    }

    private static int doTeleport(ServerPlayer player, StallLocation stall) {
        Identifier dimensionId = Identifier.tryParse(stall.dimension);
        ServerLevel level = dimensionId == null
                ? null
                : player.level().getServer().getLevel(
                net.minecraft.resources.ResourceKey.create(
                        net.minecraft.core.registries.Registries.DIMENSION,
                        dimensionId
                )
        );
        if (level == null) {
            player.sendSystemMessage(Component.literal("城镇所在维度当前不可用。")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        beginTownArrival(player, level, stall.pos);
        return 1;
    }

    /**
     * Never call ServerLevel#getChunk directly while a container button packet is
     * being handled. The nested chunk wait deadlocks the integrated server.
     * Queue the work, load a small chunk ticket asynchronously, then teleport only
     * after the destination is fully available.
     */
    private static void queueTeleport(
            ServerPlayer player,
            ServerLevel level,
            BlockPos center,
            String destinationName,
            BlockPos townOrigin
    ) {
        player.closeContainer();
        var server = level.getServer();
        UUID playerId = player.getUUID();
        player.sendSystemMessage(Component.literal("正在准备通往" + destinationName + "的安全落点…")
                .withStyle(ChatFormatting.AQUA));
        MarketOutpostWorldgen.locate(level).whenComplete((found, locateError) -> server.execute(() -> {
            ServerPlayer current = server.getPlayerList().getPlayer(playerId);
            if (current == null || current.isRemoved()) {
                return;
            }
            if (locateError != null || !townOrigin.equals(found)) {
                current.sendSystemMessage(Component.literal("当前存档没有可传送的 910 城镇。")
                        .withStyle(ChatFormatting.YELLOW));
                return;
            }
            ChunkPos chunk = new ChunkPos(center.getX() >> 4, center.getZ() >> 4);
            MarketOutpostWorldgen.loadChunks(level, chunk, TELEPORT_LOAD_RADIUS).whenComplete((ignored, error) ->
                    server.execute(() -> {
                try {
                    ServerPlayer readyPlayer = server.getPlayerList().getPlayer(playerId);
                    if (readyPlayer == null || readyPlayer.isRemoved()) {
                        return;
                    }
                    if (error != null) {
                        TownMarketMod.LOGGER.error("Failed to load 910 teleport destination at {}", center, error);
                        readyPlayer.sendSystemMessage(Component.literal("目标区域加载失败，传送已取消，请稍后重试。")
                                .withStyle(ChatFormatting.RED));
                        return;
                    }
                    TownNpcLoader.register(level, townOrigin);
                    VillageMarketStall.rememberPlacement(level, townOrigin);
                    BlockPos target = findSafeLanding(level, center);
                    if (target == null) {
                        readyPlayer.sendSystemMessage(Component.literal(
                                "目标附近没有可站立的安全位置，传送已取消。"
                        ).withStyle(ChatFormatting.RED));
                        return;
                    }
                    int activated = TownNpcLoader.activateForVisitor(
                            level,
                            townOrigin,
                            target,
                            26
                    );
                    double dx = townOrigin.getX() + 0.5 - (target.getX() + 0.5);
                    double dz = townOrigin.getZ() + 0.5 - (target.getZ() + 0.5);
                    double dy = townOrigin.getY() + 1.5 - (target.getY() + 1.62);
                    float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                    float pitch = (float) -Math.toDegrees(Math.atan2(
                            dy,
                            Math.max(0.001, Math.sqrt(dx * dx + dz * dz))
                    ));
                    readyPlayer.teleportTo(
                            level,
                            target.getX() + 0.5,
                            target.getY(),
                            target.getZ() + 0.5,
                            Set.of(),
                            yaw,
                            pitch,
                            true
                    );
                    readyPlayer.setYRot(yaw);
                    readyPlayer.setYHeadRot(yaw);
                    readyPlayer.setYBodyRot(yaw);
                    readyPlayer.setXRot(pitch);
                    readyPlayer.sendSystemMessage(Component.literal(
                            "已抵达 910菜市场城镇 "
                                    + target.getX() + ", " + target.getZ()
                                    + "；附近已激活 " + activated + " 名 NPC"
                    ).withStyle(ChatFormatting.GREEN));
                } catch (RuntimeException exception) {
                    TownMarketMod.LOGGER.error(
                            "Failed to complete 910 teleport for {} at {}",
                            player.getGameProfile().name(),
                            center,
                            exception
                    );
                    ServerPlayer failedPlayer = server.getPlayerList().getPlayer(playerId);
                    if (failedPlayer != null) {
                        failedPlayer.sendSystemMessage(Component.literal(
                                "传送没有完成，目标区域未处于可安全到达状态。"
                        ).withStyle(ChatFormatting.RED));
                    }
                }
            }));
        }));
    }

    private static BlockPos findSafeLanding(ServerLevel level, BlockPos center) {
        int[][] offsets = {
                {0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2},
                {3, 3}, {-3, 3}, {3, -3}, {-3, -3},
                {6, 0}, {-6, 0}, {0, 6}, {0, -6}
        };
        for (int[] offset : offsets) {
            BlockPos candidate = center.offset(offset[0], 0, offset[1]);
            int surface = level.getHeight(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    candidate.getX(),
                    candidate.getZ()
            );
            if (surface <= level.getMinY() + 2) {
                continue;
            }
            for (int y = surface + 1; y >= surface - 3; y--) {
                BlockPos feet = new BlockPos(candidate.getX(), y, candidate.getZ());
                if (isSafeStanding(level, feet)) {
                    return feet.immutable();
                }
            }
        }
        return null;
    }

    private static boolean isSafeStanding(ServerLevel level, BlockPos feet) {
        BlockPos floor = feet.below();
        BlockState floorState = level.getBlockState(floor);
        BlockState feetState = level.getBlockState(feet);
        BlockState headState = level.getBlockState(feet.above());
        return feetState.getFluidState().isEmpty()
                && headState.getFluidState().isEmpty()
                && feetState.canBeReplaced()
                && headState.canBeReplaced()
                && floorState.isFaceSturdy(level, floor, Direction.UP);
    }

    private static BlockPos northApproach(ServerPlayer player, StallLocation stall) {
        Identifier id = Identifier.tryParse(stall.dimension);
        ServerLevel level = id == null ? player.level() : player.level().getServer().getLevel(
                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id));
        return northApproach(level == null ? player.level() : level, stall.pos);
    }

    private static BlockPos northApproach(ServerLevel level, BlockPos center) {
        return MarketOutpostDecorations.townArrival(level, center);
    }

    private static StallLocation nearestLocation(ServerPlayer player) {
        return stalls(player).stream()
                .filter(stall -> stall.dimension.equals(
                        player.level().dimension().identifier().toString()
                ))
                .min(Comparator.comparingDouble(stall -> {
                    BlockPos gate = northApproach(player, stall);
                    return player.distanceToSqr(
                            gate.getX() + 0.5,
                            gate.getY() + 1,
                            gate.getZ() + 0.5
                    );
                }))
                .orElse(null);
    }

    private static List<StallLocation> stalls(ServerPlayer player) {
        ServerLevel overworld = player.level().getServer().overworld();
        BlockPos resolved = MarketOutpostWorldgen.resolvedOrigin(overworld);
        if (resolved != null && VillageMarketStall.isRecorded(overworld, resolved)) {
            return List.of(new StallLocation(overworld.dimension().identifier().toString(), resolved));
        }
        return TownMarketMod.teamStore().marketStalls.stream()
                .map(VillageMarketCommands::parse)
                .filter(java.util.Objects::nonNull)
                .sorted(Comparator
                        .comparing((StallLocation stall) -> stall.dimension)
                        .thenComparingInt(stall -> stall.pos.getX())
                        .thenComparingInt(stall -> stall.pos.getZ()))
                .toList();
    }

    static List<StallSummary> summaries(ServerPlayer player) {
        List<StallLocation> stalls = stalls(player);
        List<StallSummary> result = new ArrayList<>();
        for (int index = 0; index < stalls.size(); index++) {
            StallLocation stall = stalls.get(index);
            BlockPos gate = northApproach(player, stall);
            double distance = Math.sqrt(player.distanceToSqr(
                    gate.getX() + 0.5,
                    gate.getY() + 1,
                    gate.getZ() + 0.5
            ));
            result.add(new StallSummary(
                    index + 1,
                    shortDimension(stall.dimension),
                    gate,
                    distance
            ));
        }
        return result;
    }

    private static StallLocation parse(String value) {
        String[] parts = value.split("\\|");
        if (parts.length != 4) {
            return null;
        }
        try {
            return new StallLocation(
                    parts[0],
                    new BlockPos(
                            Integer.parseInt(parts[1]),
                            Integer.parseInt(parts[2]),
                            Integer.parseInt(parts[3])
                    )
            );
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static String shortDimension(String dimension) {
        return dimension.contains(":")
                ? dimension.substring(dimension.indexOf(':') + 1)
                : dimension;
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
                return coordinates + "。请返回主世界按坐标前往，或使用强制传送。";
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

    private record StallLocation(String dimension, BlockPos pos) {
    }


    record StallSummary(int index, String dimension, BlockPos pos, double distance) {
    }
}
