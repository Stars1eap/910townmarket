package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;

/** Deliberately limited to already loaded chunks and verified central surface columns. */
final class TownTerrainMaintenance {
    private static final int LIMIT = 256 * 9;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private TownTerrainMaintenance() {}

    static String run(ServerLevel level, ChunkPos chunk, String action, String token) throws IOException {
        var terrain = MarketOutpostWorldgen.compactTerrain(level);
        if (terrain == null || !terrain.contouredLayout()) return "没有可迁移的已登记城镇（只支持具备中央等高规划的旧城）。";
        if (terrain.civicTerrain()) return "这座城已经使用新版中央地表，无旧城迁移可执行。";
        var origin = terrain.origin();
        if (Math.abs((long) chunk.x() - (origin.getX() >> 4)) > 9
                || Math.abs((long) chunk.z() - (origin.getZ() >> 4)) > 9) return "该区块不在中央地表迁移区。";
        var source = level.getChunkSource();
        if (source.getChunkNow(chunk.x(), chunk.z()) == null) return "区块未加载；请先在服务器加载该区块。本命令不生成区块。";
        var file = journalFile(level.getServer().getWorldPath(LevelResource.ROOT), origin, chunk);
        List<CivicSurfacePatch.Edit> edits;
        int skipped = 0;
        boolean saved = Files.exists(file);
        if (saved) {
            edits = read(file, level.getSeed(), origin, chunk, level.getMinY(), level.getMaxY());
        } else {
            if (action.equals("rollback")) return "没有这个区块的升级前快照。";
            var plan = TownGenerationPlan.get(level.getStructureTemplateManager(), level.getSeed(), terrain);
            var proposed = new ArrayList<CivicSurfacePatch.Edit>();
            for (var column : plan.civicColumns(chunk)) {
                var columnEdits = CivicSurfacePatch.plan(column, level::getBlockState);
                if (columnEdits.isEmpty()) skipped++;
                else proposed.addAll(columnEdits);
            }
            edits = proposed;
        }
        if (edits.isEmpty()) return "该区块无可安全迁移的地表；跳过 " + skipped + " 列，不会改任何方块。";
        if (saved) {
            var plan = TownGenerationPlan.get(level.getStructureTemplateManager(), level.getSeed(), terrain);
            if (!matchesPlan(edits, plan.civicColumns(chunk), level::getBlockState)) {
                return "快照周围的支撑或净空已变更，或不符合旧城规划；该区块未写入。";
            }
        }
        var digest = token(level.getSeed(), origin, edits);
        int before = 0, after = 0;
        for (var edit : edits) {
            var actual = level.getBlockState(edit.pos());
            if (level.getBlockEntity(edit.pos()) != null || actual != edit.before() && actual != edit.after()) {
                return "检测到冲突 " + edit.pos().toShortString() + "；该区块未写入。";
            }
            if (actual == edit.before()) before++;
            else after++;
        }
        if (action.equals("preview")) return "区块 " + chunk.x() + " " + chunk.z() + "：可迁移 " + edits.size()
                + " 个方块，未升级 " + before + "，已升级 " + after + "，跳过 " + skipped
                + " 列。" + (saved ? "已有可用快照。" : "未写入存档。") + " 确认码：" + digest;
        if (!digest.equals(token)) return "确认码不匹配，请重新预览。";
        if (action.equals("apply") && before == 0 || action.equals("rollback") && after == 0) return "该区块已处于目标状态。";
        if (!neighborhoodLoaded(level, chunk)) return "需要目标区块及周围 1 圈已加载，以检查实体和边界。";
        for (var edit : edits) {
            if (!level.getEntities((net.minecraft.world.entity.Entity) null, new AABB(edit.pos()).inflate(1.0), entity -> !entity.isSpectator()).isEmpty()) {
                return "施工范围内有实体，请清空现场；未写入。";
            }
        }
        if (!saved) write(file, level.getSeed(), origin, edits);
        boolean rollback = action.equals("rollback");
        // The same journal is replayable after a process crash; a third state always aborts.
        var ordered = edits.stream().sorted(Comparator.comparingInt(e -> e.pos().getY())).toList();
        for (var edit : ordered) {
            var goal = rollback ? edit.before() : edit.after();
            if (level.getBlockState(edit.pos()) != goal && !level.setBlock(edit.pos(), goal, FLAGS)) {
                return "区块写入中断，快照已保留。停止施工后用原确认码恢复。";
            }
        }
        if (edits.stream().anyMatch(e -> level.getBlockState(e.pos()) != (rollback ? e.before() : e.after()))) {
            return "区块写入核验失败，快照已保留，请先停服检查。";
        }
        return (rollback ? "已撤销该区块迁移。" : "该区块地表已迁移。") + " 快照保留于本存档。";
    }

    static boolean matchesPlan(List<CivicSurfacePatch.Edit> edits, List<TownGenerationPlan.CivicColumn> columns,
                               java.util.function.Function<BlockPos, BlockState> live) {
        var before = new java.util.HashMap<BlockPos, BlockState>();
        var touched = new HashSet<Long>();
        for (var edit : edits) {
            before.put(edit.pos(), edit.before());
            touched.add(ChunkPos.pack(edit.pos().getX(), edit.pos().getZ()));
        }
        var reconstructed = new HashSet<CivicSurfacePatch.Edit>();
        for (var column : columns) {
            if (!touched.contains(ChunkPos.pack(column.x(), column.z()))) continue;
            reconstructed.addAll(CivicSurfacePatch.plan(column, pos -> before.getOrDefault(pos, live.apply(pos))));
        }
        return reconstructed.equals(new HashSet<>(edits));
    }

    private static boolean neighborhoodLoaded(ServerLevel level, ChunkPos chunk) {
        for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++) {
            if (level.getChunkSource().getChunkNow(chunk.x() + x, chunk.z() + z) == null) return false;
        }
        return true;
    }

    static Path journalFile(Path world, BlockPos origin, ChunkPos chunk) {
        return world.resolve("data/townmarket910/terrain-migrations/civic-v1")
                .resolve(origin.getX() + "_" + origin.getZ()).resolve(chunk.x() + "_" + chunk.z() + ".nbt");
    }

    static void write(Path file, long seed, BlockPos origin, List<CivicSurfacePatch.Edit> edits) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = Files.createTempFile(file.getParent(), "terrain-", ".tmp");
        try {
            NbtIo.writeCompressed(encode(seed, origin, edits), tmp);
            try (var channel = java.nio.channels.FileChannel.open(tmp, java.nio.file.StandardOpenOption.WRITE)) { channel.force(true); }
            if (Files.exists(file)) throw new IOException("Existing terrain journal");
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static CompoundTag encode(long seed, BlockPos origin, List<CivicSurfacePatch.Edit> edits) {
        var root = new CompoundTag();
        root.putInt("format", 1);
        root.putLong("seed", seed);
        root.putLong("origin", origin.asLong());
        var list = new ListTag();
        for (var edit : edits) {
            var row = new CompoundTag();
            row.putLong("pos", edit.pos().asLong());
            row.put("before", NbtUtils.writeBlockState(edit.before()));
            row.put("after", NbtUtils.writeBlockState(edit.after()));
            list.add(row);
        }
        root.put("edits", list);
        return root;
    }

    static List<CivicSurfacePatch.Edit> read(Path file, long seed, BlockPos origin, ChunkPos chunk, int minY, int maxY) throws IOException {
        var root = NbtIo.readCompressed(file, NbtAccounter.create(4 * 1024 * 1024));
        if (root.getIntOr("format", 0) != 1 || root.getLong("seed").orElse(~seed) != seed
                || root.getLong("origin").orElse(~origin.asLong()) != origin.asLong()) throw new IOException("Wrong world or journal version");
        var rows = root.getListOrEmpty("edits");
        if (rows.isEmpty() || rows.size() > LIMIT) throw new IOException("Invalid terrain journal length");
        var seen = new HashSet<BlockPos>();
        var result = new ArrayList<CivicSurfacePatch.Edit>();
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.getCompoundOrEmpty(i);
            var packed = row.getLong("pos");
            if (packed.isEmpty()) throw new IOException("Invalid terrain journal position");
            var pos = BlockPos.of(packed.get());
            if (!ChunkPos.containing(pos).equals(chunk) || pos.getY() < minY || pos.getY() >= maxY || !seen.add(pos)) {
                throw new IOException("Terrain journal position out of range or duplicated");
            }
            var before = readState(row.getCompoundOrEmpty("before"));
            var after = readState(row.getCompoundOrEmpty("after"));
            if (before == after) throw new IOException("Invalid unchanged terrain entry");
            result.add(new CivicSurfacePatch.Edit(pos, before, after));
        }
        return List.copyOf(result);
    }

    private static BlockState readState(CompoundTag tag) throws IOException {
        var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, tag);
        if (!(state.isAir() || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.STONE))
                || !NbtUtils.writeBlockState(state).equals(tag)) throw new IOException("Invalid terrain journal block state");
        return state;
    }

    static String token(long seed, BlockPos origin, List<CivicSurfacePatch.Edit> edits) {
        try {
            var md = MessageDigest.getInstance("SHA-256");
            md.update(encode(seed, origin, edits).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(md.digest(), 0, 12);
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
