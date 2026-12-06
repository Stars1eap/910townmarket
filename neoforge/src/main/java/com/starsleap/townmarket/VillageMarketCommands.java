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
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class VillageMarketCommands {
    private static final int TELEPORT_LOAD_RADIUS = 1;
    private static final int REFRESH_LOAD_RADIUS = 6;
    private static final int NORTH_APPROACH_OFFSET = -120;
    private static final int LOCATE_RING_RADIUS = 8;
    private static final Map<UUID, Long> LAST_EMPTY_FEEDBACK = new HashMap<>();
    private static final TagKey<Structure> MARKET_OUTPOST_TAG = TagKey.create(
            net.minecraft.core.registries.Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "market_towns")
    );

    private VillageMarketCommands() {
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
                .then(Commands.literal("rebuild").executes(context -> rebuildStructure(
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
                    "尚未记录 910菜市场城镇。新世界会随地形自然生成，接近后会自动登记。"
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
                        "当前维度还没有已标记的 910菜市场城镇。"
                                + "新世界会随地形自然生成；请确认使用了当前版本创建新世界。"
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
                    "已登记城镇：" + directionTo(player, destination)
                            + " · 北门外集合点 " + destination.getX() + ", "
                            + destination.getZ()
            ).withStyle(ChatFormatting.GREEN));
            if (teleport) {
                queueTeleport(player, level, destination, "北门外集合点");
            }
            return 1;
        }
        if (StarterTownGenerator.isPreparing(level)) {
            if (!teleport) {
                player.sendSystemMessage(Component.literal(
                        "新世界的 910 城镇正在自动生成，完成后即可查询坐标。"
                ).withStyle(ChatFormatting.AQUA));
                return 1;
            }
            UUID playerId = player.getUUID();
            player.sendSystemMessage(Component.literal(
                    "新世界的 910 城镇正在自动生成；完成后会自动传送到北门外集合点。"
            ).withStyle(ChatFormatting.AQUA));
            StarterTownGenerator.whenReady(level, site -> {
                ServerPlayer current = level.getServer()
                        .getPlayerList()
                        .getPlayer(playerId);
                if (current == null || current.isRemoved()) {
                    return;
                }
                if (site == null) {
                    current.sendSystemMessage(Component.literal(
                            "自动生成 910 城镇失败，请查看 latest.log。"
                    ).withStyle(ChatFormatting.RED));
                    return;
                }
                queueTeleport(
                        current,
                        level,
                        northApproach(site),
                        "自动生成城镇北门外集合点"
                );
            });
            return 1;
        }
        player.sendSystemMessage(Component.literal(
                "正在通过世界生成结构查找最近的 910 城镇；不会临时创建建筑。"
        ).withStyle(ChatFormatting.AQUA));
        level.getServer().execute(() -> {
            if (!player.isAlive() || player.level() != level) {
                return;
            }
            BlockPos found = level.findNearestMapStructure(
                    MARKET_OUTPOST_TAG,
                    player.blockPosition(),
                    LOCATE_RING_RADIUS,
                    false
            );
            if (found == null) {
                player.sendSystemMessage(Component.literal(
                        "附近没有找到自然生成的 910 城镇，"
                                + "请确认新世界使用当前版本创建。"
                ).withStyle(ChatFormatting.YELLOW));
                return;
            }
            BlockPos destination = northApproach(found);
            double distance = Math.sqrt(player.distanceToSqr(
                    destination.getX() + 0.5,
                    destination.getY() + 1,
                    destination.getZ() + 0.5
            ));
            player.sendSystemMessage(Component.literal(
                    "最近 910城镇：" + directionTo(player, destination)
                            + " · 北门外集合点 " + destination.getX() + ", "
                            + destination.getZ() + " · 约 " + (int) distance + " 格"
            ).withStyle(ChatFormatting.GREEN));
            if (teleport) {
                queueTeleport(player, level, destination, "北门外集合点");
            }
        });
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
                    "当前维度没有已登记且已生成的 910菜市场城镇。"
            ).withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        player.sendSystemMessage(Component.literal(
                "正在重载已生成结构的旗帜、库存和 NPC；不会新增建筑。"
        ).withStyle(ChatFormatting.AQUA));
        BlockPos origin = recorded.pos;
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
            MarketOutpostDecorations.repair(level, origin);
            player.sendSystemMessage(Component.literal(
                    "结构刷新完成：已恢复旗帜、库存箱和 NPC，没有生成新建筑。"
            ).withStyle(ChatFormatting.GREEN));
        }));
        return 1;
    }

    private static int rebuildStructure(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return 0;
        }
        StallLocation recorded = nearestLocation(player);
        if (recorded == null || !recorded.dimension.equals(
                level.dimension().identifier().toString())) {
            player.sendSystemMessage(Component.literal(
                    "当前维度没有可重建的 910菜市场城镇。"
            ).withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        BlockPos origin = recorded.pos;
        if (player.blockPosition().distSqr(origin) < 100.0 * 100.0) {
            player.sendSystemMessage(Component.literal(
                    "请先执行 /910 admin stall tp-structure 退到北门外，再重建城镇。"
            ).withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        player.sendSystemMessage(Component.literal(
                "正在重建城镇建筑；中心 120×120 区域会被城镇方块覆盖。"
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
                        "城镇区块加载失败，未执行重建。"
                ).withStyle(ChatFormatting.RED));
                return;
            }
            try {
                TownMarketTownBuilder.build(
                        origin,
                        RandomSource.create(origin.asLong()),
                        (pos, state) -> level.setBlock(pos, state, 2),
                        new net.minecraft.world.level.levelgen.structure.BoundingBox(
                                origin.getX() - 94,
                                origin.getY() - 22,
                                origin.getZ() - 94,
                                origin.getX() + 94,
                                origin.getY() + 40,
                                origin.getZ() + 94
                        ),
                        (x, z) -> level.getHeight(
                                Heightmap.Types.WORLD_SURFACE,
                                x,
                                z
                        ) - 1,
                        TownMarketTownBuilder.templatePlacer(level)
                );
                MarketOutpostDecorations.repair(level, origin);
                player.sendSystemMessage(Component.literal(
                        "城镇建筑重建完成，已恢复旗帜、库存和 NPC。"
                ).withStyle(ChatFormatting.GREEN));
            } catch (RuntimeException exception) {
                TownMarketMod.LOGGER.error(
                        "Failed to rebuild 910 outpost at {}",
                        origin,
                        exception
                );
                player.sendSystemMessage(Component.literal(
                        "城镇建筑重建失败，请查看 latest.log。"
                ).withStyle(ChatFormatting.RED));
            }
        }));
        return 1;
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
        queueTeleport(player, level, northApproach(stall), "北门外集合点");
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
            String destinationName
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
                    BlockPos target = findSafeLanding(level, center);
                    if (target == null) {
                        readyPlayer.sendSystemMessage(Component.literal(
                                "目标附近没有可站立的安全位置，传送已取消。"
                        ).withStyle(ChatFormatting.RED));
                        return;
                    }
                    readyPlayer.teleportTo(
                            level,
                            target.getX() + 0.5,
                            target.getY(),
                            target.getZ() + 0.5,
                            Set.of(),
                            0.0F,
                            0.0F,
                            true
                    );
                    readyPlayer.sendSystemMessage(Component.literal(
                            "已抵达 910菜市场城镇：" + target.getX() + ", " + target.getZ()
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
