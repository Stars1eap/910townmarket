package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelData;

final class MarketOutpostDecorations {
    private static final Map<MinecraftServer, Queue<MarketCanopyCleanup>> MARKET_CLEANUPS = new ConcurrentHashMap<>();

    private record MarketCanopyCleanup(ServerLevel level, ChunkPos chunk, MarketTownHeightGrid terrain) {
    }

    private MarketOutpostDecorations() {
    }

    static void queueMarketCanopyCleanup(ServerLevel level, ChunkPos chunk, MarketTownHeightGrid terrain) {
        BlockPos origin = terrain.origin();
        if (!terrain.expanded()) return;
        if (!terrain.landscaped() && (chunk.getMaxBlockX() < origin.getX() - 32
                || chunk.getMinBlockX() > origin.getX() + 32 || chunk.getMaxBlockZ() < origin.getZ() + 32
                || chunk.getMinBlockZ() > origin.getZ() + 77)) return;
        MARKET_CLEANUPS.computeIfAbsent(level.getServer(), ignored -> new ConcurrentLinkedQueue<>())
                .add(new MarketCanopyCleanup(level, chunk, terrain));
    }

    static void cleanMarketCanopies(MinecraftServer server) {
        var pending = MARKET_CLEANUPS.get(server);
        if (pending == null) return;
        for (int remaining = Math.min(16, pending.size()); remaining > 0; remaining--) {
            var task = pending.poll();
            if (task == null) return;
            var level = task.level();
            var pos = task.chunk();
            var chunk = level.getChunkSource().getChunkNow(pos.x(), pos.z());
            if (chunk == null) {
                pending.add(task);
                continue;
            }
            if (task.terrain().landscaped()) {
                TownGenerationPlan.get(level.getStructureTemplateManager(), level.getSeed(), task.terrain())
                        .clearLateCanopy(level, pos);
                continue;
            }
            BlockPos origin = task.terrain().origin();
            int floor = TownMarketTownBuilder.marketSquareFloor(task.terrain());
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
                for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                    if (!TownMarketTownBuilder.isMarketSquareColumn(x - origin.getX(), z - origin.getZ())) continue;
                    int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                    for (int y = floor + 1; y < top; y++) {
                        var state = chunk.getBlockState(cursor.set(x, y, z));
                        // Neighboring tree features can reach into the square after its structure callback.
                        if (state.is(BlockTags.LEAVES) && !state.getValue(BlockStateProperties.PERSISTENT)
                                || y > floor + 12 && state.is(BlockTags.LOGS)) {
                            level.setBlock(cursor, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
        }
    }

    static void discardCanopyCleanups(MinecraftServer server) {
        MARKET_CLEANUPS.remove(server);
    }

    static BlockPos townArrival(ServerLevel level, BlockPos origin) {
        return origin.offset(0, 0, northGate(level) + 18);
    }

    static BlockPos northApproach(ServerLevel level, BlockPos origin) {
        MarketTownHeightGrid terrain = MarketOutpostWorldgen.compactTerrain(level);
        if (terrain != null && terrain.landscaped()) return TownMarketTownBuilder.northRoadEnd(terrain);
        return origin.offset(0, 0, northGate(level) - (MarketOutpostWorldgen.isCompact(level) ? 21 : 42));
    }

    private static int northGate(ServerLevel level) {
        MarketTownHeightGrid terrain = MarketOutpostWorldgen.compactTerrain(level);
        if (terrain == null) return TownMarketTownBuilder.northGateZ();
        return terrain.landscaped() ? TownMarketTownBuilder.landscapeGate(terrain, true)
                : TownMarketTownBuilder.townGateZ(terrain.expanded(), true);
    }

    static BlockPos completionMarker(BlockPos origin, int minY) {
        return origin.atY(Math.max(minY + 8, origin.getY() - 56));
    }

    static boolean isMaterialized(ServerLevel level, BlockPos origin) {
        ChunkPos center = ChunkPos.containing(origin);
        var chunk = level.getChunkSource().getChunkNow(center.x(), center.z());
        return chunk != null && chunk.getBlockState(completionMarker(origin, level.getMinY()))
                .is(Blocks.BEDROCK);
    }

    static void setTownSpawn(ServerLevel level, BlockPos origin) {
        BlockPos approach = northApproach(level, origin);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, approach.getX(), approach.getZ());
        BlockPos spawn = TownMarketTownBuilder.findSpawnNear(level, approach.atY(y), 8);
        if (spawn == null) {
            return;
        }
        LevelData.RespawnData data = LevelData.RespawnData.of(level.dimension(), spawn, 0.0F, 0.0F);
        level.setRespawnData(data);
        if (level.getLevelData() instanceof net.minecraft.world.level.storage.WritableLevelData writable) {
            writable.setSpawn(data);
        }
        TownMarketMod.LOGGER.info("Using the north approach outside the 910 city as the world spawn: {}", spawn);
    }

    static void repair(ServerLevel level, BlockPos origin) {
        MarketTownHeightGrid terrain = MarketOutpostWorldgen.compactTerrain(level);
        int extent = terrain == null ? MarketTownHeightGrid.LEGACY_EXTENT : terrain.extent();
        for (int x = (origin.getX() - extent) >> 4; x <= (origin.getX() + extent) >> 4; x++) {
            for (int z = (origin.getZ() - extent) >> 4; z <= (origin.getZ() + extent) >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (var entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof MarketBannerBlockEntity banner) {
                        MarketBanners.decorate(level, banner.getBlockPos());
                    } else if (entity instanceof MarketStockChestBlockEntity chest) {
                        nameStockChest(chest, origin.getX());
                    }
                }
            }
        }
        TownNpcLoader.register(level, origin);
    }

    static void nameStockChest(MarketStockChestBlockEntity chest, int townX) {
        if (chest.hasCustomName()) {
            return;
        }
        boolean west = chest.getBlockPos().getX() < townX;
        chest.setComponents(net.minecraft.core.component.DataComponentMap.builder()
                .set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                        net.minecraft.network.chat.Component.literal(west ? "910 商队库存 · 甲" : "910 商队库存 · 乙"))
                .build());
        chest.setChanged();
    }
}
