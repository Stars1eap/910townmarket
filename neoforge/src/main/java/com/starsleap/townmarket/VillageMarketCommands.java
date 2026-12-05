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
    private static final int REFRESH_LOAD_RADIUS = 4;
    private static final int LOCATE_CHUNK_RADIUS = 512;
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
                .build());
    }

    private static boolean isAdmin(CommandSourceStack source) {
        return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    private static int list(ServerPlayer player) {
        List<StallLocation> stalls = stalls(player);
        if (stalls.isEmpty()) {
            player.sendSystemMessage(Component.literal(
                    "尚未记录 910菜市场城镇。新世界会随村庄生成，接近后会自动登记。"
            ).withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        player.sendSystemMessage(Component.literal("已记录的 910菜市场城镇：")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (int index = 0; index < stalls.size(); index++) {
            StallLocation stall = stalls.get(index);
            player.sendSystemMessage(Component.literal(
                    "[" + (index + 1) + "] " + shortDimension(stall.dimension)
                            + " · " + directionTo(player, stall.pos)
                            + " · 坐标 " + stall.pos.getX() + ", " + stall.pos.getZ()
                            + " · " + (int) Math.sqrt(player.distanceToSqr(
                            stall.pos.getX() + 0.5,
                            stall.pos.getY(),
                            stall.pos.getZ() + 0.5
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
                                + "新世界会在部分村庄中生成；旧存档不会自动补建。"
                ).withStyle(ChatFormatting.YELLOW));
            }
            return 0;
        }
        double distance = Math.sqrt(player.distanceToSqr(
                stall.pos.getX() + 0.5,
                stall.pos.getY(),
                stall.pos.getZ() + 0.5
        ));
        player.sendSystemMessage(Component.literal(
                "最近城镇：" + shortDimension(stall.dimension)
                        + " · " + directionTo(player, stall.pos)
                        + " · 地表坐标 " + stall.pos.getX() + ", " + stall.pos.getZ()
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
                    "910菜市场城镇是隐蔽探索目标，仅管理员可以查询坐标。"
            ).withStyle(ChatFormatting.RED));
            return 0;
        }
        var server = level.getServer();
        server.execute(() -> locateStructureNow(player, level, teleport));
        return 1;
    }

    private static void locateStructureNow(
            ServerPlayer player,
            ServerLevel level,
            boolean teleport
    ) {
        if (!player.isAlive() || player.level() != level) {
            return;
        }
        BlockPos found = level.findNearestMapStructure(
                MARKET_OUTPOST_TAG,
                player.blockPosition(),
                LOCATE_CHUNK_RADIUS,
                false
        );
        if (found == null) {
            player.sendSystemMessage(Component.literal(
                    "当前维度约 8192 格内没有找到 910菜市场结构。"
                            + "请确认世界是在安装本版本后新建的。"
            ).withStyle(ChatFormatting.YELLOW));
            return;
        }
        double distance = Math.sqrt(player.distanceToSqr(
                found.getX() + 0.5,
                player.getY(),
                found.getZ() + 0.5
        ));
        player.sendSystemMessage(Component.literal(
                "最近的 910菜市场城镇：" + directionTo(player, found)
                        + " · 地表坐标 " + found.getX() + ", " + found.getZ()
                        + " · 约 " + (int) distance + " 格"
        ).withStyle(ChatFormatting.GREEN));
        if (!teleport) {
            return;
        }
        queueTeleport(player, level, found, "未探索城镇");
    }

    private static int refreshStructure(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return 0;
        }
        BlockPos found = level.findNearestMapStructure(
                MARKET_OUTPOST_TAG,
                player.blockPosition(),
                LOCATE_CHUNK_RADIUS,
                false
        );
        if (found == null) {
            player.sendSystemMessage(Component.literal(
                    "附近没有已生成的 910 菜市场结构。此操作不会创建新建筑。"
            ).withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        player.sendSystemMessage(Component.literal(
                "正在重载已生成结构的旗帜、库存和 NPC；不会新增建筑。"
        ).withStyle(ChatFormatting.AQUA));
        ChunkPos chunk = new ChunkPos(found.getX() >> 4, found.getZ() >> 4);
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
            BlockPos origin = findGeneratedOutpostOrigin(level, found);
            if (origin == null) {
                player.sendSystemMessage(Component.literal(
                        "区块中未找到已生成的 910 结构，未做任何修改。"
                ).withStyle(ChatFormatting.YELLOW));
                return;
            }
            MarketOutpostDecorations.repair(level, origin);
            player.sendSystemMessage(Component.literal(
                    "结构刷新完成：已恢复旗帜、库存箱和 NPC，没有生成新建筑。"
            ).withStyle(ChatFormatting.GREEN));
        }));
        return 1;
    }

    private static BlockPos findGeneratedOutpostOrigin(ServerLevel level, BlockPos guess) {
        int minY = level.getMinY();
        int maxY = Math.min(
                level.getMaxY(),
                level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        guess.getX(),
                        guess.getZ()
                ) + 12
        );
        for (int radius = 0; radius <= 24; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    for (int y = maxY; y >= minY; y--) {
                        BlockPos pos = new BlockPos(
                                guess.getX() + dx,
                                y,
                                guess.getZ() + dz
                        );
                        if (level.getBlockState(pos).is(ModBlocks.MARKET_PEDESTAL.get())) {
                            return pos.offset(0, 0, -3);
                        }
                    }
                }
            }
        }
        return null;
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
        queueTeleport(player, level, stall.pos, "已记录城镇");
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
                            readyPlayer.getYRot(),
                            readyPlayer.getXRot(),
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
                {0, 44}, {0, -44}, {44, 0}, {-44, 0},
                {0, 40}, {40, 0}, {0, -40}, {-40, 0},
                {0, 70}, {70, 0}, {-70, 0}, {0, -70},
                {70, 70}, {-70, 70}, {70, -70}, {-70, -70},
                {0, 82}, {82, 0}, {-82, 0}, {0, -82},
                {0, 0}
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
                BlockPos floor = feet.below();
                BlockState floorState = level.getBlockState(floor);
                BlockState feetState = level.getBlockState(feet);
                BlockState headState = level.getBlockState(feet.above());
                if (!feetState.getFluidState().isEmpty()
                        || !headState.getFluidState().isEmpty()
                        || !feetState.canBeReplaced()
                        || !headState.canBeReplaced()
                        || !floorState.isFaceSturdy(level, floor, Direction.UP)) {
                    continue;
                }
                return feet.immutable();
            }
        }
        return null;
    }

    private static StallLocation nearestLocation(ServerPlayer player) {
        return stalls(player).stream()
                .filter(stall -> stall.dimension.equals(
                        player.level().dimension().identifier().toString()
                ))
                .min(Comparator.comparingDouble(stall -> player.distanceToSqr(
                        stall.pos.getX() + 0.5,
                        stall.pos.getY(),
                        stall.pos.getZ() + 0.5
                )))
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
            double distance = Math.sqrt(player.distanceToSqr(
                    stall.pos.getX() + 0.5,
                    stall.pos.getY(),
                    stall.pos.getZ() + 0.5
            ));
            result.add(new StallSummary(
                    index + 1,
                    shortDimension(stall.dimension),
                    stall.pos,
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
