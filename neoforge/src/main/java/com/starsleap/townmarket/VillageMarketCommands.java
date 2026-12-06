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
import net.minecraft.server.level.TicketType;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class VillageMarketCommands {
    private static final int TELEPORT_LOAD_RADIUS = 8;
    private static final int REFRESH_LOAD_RADIUS = 6;
    private static final int NORTH_APPROACH_OFFSET = -120;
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
            BlockPos destination = northApproach(stall);
            player.sendSystemMessage(Component.literal(
                    "[" + (index + 1) + "] " + shortDimension(stall.dimension)
                            + " · " + directionTo(player, destination)
                            + " · 北门外集合点 " + destination.getX() + ", " + destination.getZ()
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
        BlockPos destination = northApproach(stall);
        double distance = Math.sqrt(player.distanceToSqr(
                destination.getX() + 0.5,
                destination.getY() + 1,
                destination.getZ() + 0.5
        ));
        player.sendSystemMessage(Component.literal(
                "最近城镇：" + shortDimension(stall.dimension)
                        + " · " + directionTo(player, destination)
                        + " · 北门外集合点 " + destination.getX() + ", " + destination.getZ()
                        + " · 距离 " + (int) distance + " 格"
        ).withStyle(ChatFormatting.GREEN));
        return 1;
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
            BlockPos destination = northApproach(recorded);
            player.sendSystemMessage(Component.literal(
                    "世界生成城镇：" + directionTo(player, destination)
                            + " · 北门外集合点 " + destination.getX() + ", "
                            + destination.getZ()
            ).withStyle(ChatFormatting.GREEN));
            if (teleport) {
                beginTownArrival(player, level, recorded.pos);
            }
            return 1;
        }
        BlockPos pendingOrigin =
                MarketOutpostDecorations.findPendingBuildNear(
                        level,
                        player.blockPosition(),
                        1536.0 * 1536.0
                );
        if (pendingOrigin != null) {
            if (teleport) {
                beginTownArrival(player, level, pendingOrigin);
            } else {
                player.sendSystemMessage(Component.literal(
                        "世界生成城镇正在构建：中心 "
                                + pendingOrigin.getX() + ", " + pendingOrigin.getZ()
                                + "；完成后可定位并传送。"
                ).withStyle(ChatFormatting.YELLOW));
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
            BlockPos destination = northApproach(found);
            double distance = Math.sqrt(current.distanceToSqr(
                    destination.getX() + 0.5,
                    destination.getY() + 1,
                    destination.getZ() + 0.5
            ));
            current.sendSystemMessage(Component.literal(
                    "世界生成城镇：中心 " + found.getX() + ", " + found.getZ()
                            + " · 北门外集合点 " + destination.getX() + ", "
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

    private static void beginTownArrival(
            ServerPlayer player,
            ServerLevel level,
            BlockPos origin
    ) {
        BlockPos pending = MarketOutpostDecorations.findPendingBuildNear(
                level,
                origin,
                1.0
        );
        if (pending == null) {
            queueTeleport(
                    player,
                    level,
                    northApproach(origin),
                    "北门外集合点",
                    origin
            );
            return;
        }

        UUID playerId = player.getUUID();
        player.sendSystemMessage(Component.literal(
                "[910] 城镇构建中，请稍候..."
        ).withStyle(ChatFormatting.YELLOW));
        MarketOutpostDecorations.whenMaterialized(
                level,
                pending,
                readyOrigin -> {
                    ServerPlayer current = level.getServer()
                            .getPlayerList()
                            .getPlayer(playerId);
                    if (current == null || current.isRemoved()) {
                        return;
                    }
                    if (readyOrigin == null) {
                        current.sendSystemMessage(Component.literal(
                                "[910] 城镇构建失败，请查看 latest.log。"
                        ).withStyle(ChatFormatting.RED));
                        return;
                    }
                    queueTeleport(
                            current,
                            level,
                            northApproach(readyOrigin),
                            "北门外集合点",
                            readyOrigin
                    );
                }
        );
    }

    private static void beginTownRefresh(
            ServerPlayer player,
            ServerLevel level,
            BlockPos origin
    ) {
        BlockPos pending = MarketOutpostDecorations.findPendingBuildNear(
                level,
                origin,
                1.0
        );
        if (pending != null) {
            UUID playerId = player.getUUID();
            player.sendSystemMessage(Component.literal(
                    "[910] 城镇构建中，请稍候..."
            ).withStyle(ChatFormatting.YELLOW));
            MarketOutpostDecorations.whenMaterialized(
                    level,
                    pending,
                    readyOrigin -> {
                        ServerPlayer current = level.getServer()
                                .getPlayerList()
                                .getPlayer(playerId);
                        if (current == null || current.isRemoved()) {
                            return;
                        }
                        if (readyOrigin == null) {
                            current.sendSystemMessage(Component.literal(
                                    "[910] 城镇构建失败，请查看 latest.log。"
                            ).withStyle(ChatFormatting.RED));
                            return;
                        }
                        refreshKnownTown(current, level, readyOrigin);
                    }
            );
            return;
        }
        if (!MarketOutpostDecorations.isMaterialized(level, origin)) {
            player.sendSystemMessage(Component.literal(
                    "该 910 城镇还没有完成世界生成。请先定位并靠近，或重新打开城镇后传送。"
            ).withStyle(ChatFormatting.YELLOW));
            return;
        }
        refreshKnownTown(player, level, origin);
    }

    private static void refreshKnownTown(
            ServerPlayer player,
            ServerLevel level,
            BlockPos origin
    ) {
        player.sendSystemMessage(Component.literal(
                "正在重载已生成结构的旗帜、库存和 NPC；不会新增建筑。"
        ).withStyle(ChatFormatting.AQUA));
        ChunkPos chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
        level.getChunkSource().addTicketAndLoadWithRadius(
                TicketType.PLAYER_LOADING,
                chunk,
                REFRESH_LOAD_RADIUS
        ).whenComplete((ignored, error) -> level.getServer().execute(() -> {
            level.getChunkSource().removeTicketWithRadius(
                    TicketType.PLAYER_LOADING,
                    chunk,
                    REFRESH_LOAD_RADIUS
            );
            if (error != null) {
                player.sendSystemMessage(Component.literal(
                        "结构区块重载失败。"
                ).withStyle(ChatFormatting.RED));
                return;
            }
            TownNpcLoader.register(level, origin);
            VillageMarketStall.rememberPlacement(level, origin);
            MarketOutpostDecorations.repair(level, origin);
            player.sendSystemMessage(Component.literal(
                    "结构刷新完成：已恢复旗帜、库存箱和 NPC，没有生成新建筑。"
            ).withStyle(ChatFormatting.GREEN));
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
        player.sendSystemMessage(Component.literal(
                "正在准备通往" + destinationName + "的安全落点…"
        ).withStyle(ChatFormatting.AQUA));
        server.execute(() -> {
            ServerPlayer current = server.getPlayerList().getPlayer(playerId);
            if (current == null || current.isRemoved()) {
                return;
            }
            ChunkPos chunk = new ChunkPos(center.getX() >> 4, center.getZ() >> 4);
            CompletableFuture<?> load;
            try {
                load = level.getChunkSource().addTicketAndLoadWithRadius(
                        TicketType.PLAYER_LOADING,
                        chunk,
                        TELEPORT_LOAD_RADIUS
                );
            } catch (RuntimeException exception) {
                TownMarketMod.LOGGER.error(
                        "Failed to queue 910 teleport chunk for {} at {}",
                        player.getGameProfile().name(),
                        center,
                        exception
                );
                current.sendSystemMessage(Component.literal(
                        "无法准备目标区域，本次传送已取消。"
                ).withStyle(ChatFormatting.RED));
                return;
            }
            load.whenComplete((ignored, error) -> server.execute(() -> {
                try {
                    level.getChunkSource().removeTicketWithRadius(
                            TicketType.PLAYER_LOADING,
                            chunk,
                            TELEPORT_LOAD_RADIUS
                    );
                    ServerPlayer readyPlayer = server.getPlayerList().getPlayer(playerId);
                    if (readyPlayer == null || readyPlayer.isRemoved()) {
                        return;
                    }
                    if (error != null) {
                        TownMarketMod.LOGGER.error(
                                "Failed to load 910 teleport destination for {} at {}",
                                readyPlayer.getGameProfile().name(),
                                center,
                                error
                        );
                        readyPlayer.sendSystemMessage(Component.literal(
                                "目标区域加载失败，传送已取消，请稍后重试。"
                        ).withStyle(ChatFormatting.RED));
                        return;
                    }
                    BlockPos pendingOrigin = MarketOutpostDecorations.findPendingBuildNear(
                            level,
                            townOrigin,
                            1.0
                    );
                    if (pendingOrigin != null) {
                        beginTownArrival(readyPlayer, level, townOrigin);
                        return;
                    }
                    if (!MarketOutpostDecorations.isMaterialized(level, townOrigin)) {
                        readyPlayer.sendSystemMessage(Component.literal(
                                "城镇区块已加载，但建筑还没有完成世界生成，请稍后重试。"
                        ).withStyle(ChatFormatting.YELLOW));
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
        });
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

    private static BlockPos northApproach(StallLocation stall) {
        return northApproach(stall.pos);
    }

    private static BlockPos northApproach(BlockPos center) {
        return center.offset(0, 0, NORTH_APPROACH_OFFSET);
    }

    private static StallLocation nearestLocation(ServerPlayer player) {
        return stalls(player).stream()
                .filter(stall -> stall.dimension.equals(
                        player.level().dimension().identifier().toString()
                ))
                .min(Comparator.comparingDouble(stall -> {
                    BlockPos gate = northApproach(stall);
                    return player.distanceToSqr(
                            gate.getX() + 0.5,
                            gate.getY() + 1,
                            gate.getZ() + 0.5
                    );
                }))
                .orElse(null);
    }

    private static List<StallLocation> stalls(ServerPlayer player) {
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
            BlockPos gate = northApproach(stall);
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

    private record StallLocation(String dimension, BlockPos pos) {
    }


    record StallSummary(int index, String dimension, BlockPos pos, double distance) {
    }
}
