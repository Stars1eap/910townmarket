package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.util.ProblemReporter;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

final class TownGenerationPlan implements TownMarketTownBuilder.Setter, TownMarketTownBuilder.TemplatePlacer {
    private static final Map<StructureTemplateManager, Map<Key, TownGenerationPlan>> PLANS = new WeakHashMap<>();

    private final Map<Long, List<Placement>> chunks = new HashMap<>();
    private final Map<Long, Map<Long, Long>> clearWalkways = new HashMap<>();
    private final Map<Long, Map<Long, Integer>> clearColumns = new HashMap<>();
    private final Map<Long, Map<Long, FoundationColumn>> townFoundations = new HashMap<>();
    private final Map<String, BlockPos> npcPosts = new HashMap<>();
    private final Map<String, List<BlockPos>> npcRoutes = new HashMap<>();
    private final Map<Identifier, List<BlockPos>> foundations = new HashMap<>();
    private final Map<Identifier, List<BlockPos>> occupiedColumns = new HashMap<>();
    private final Map<Identifier, StructureTemplate> fittedTemplates = new HashMap<>();
    private final Map<Identifier, Vec3i> sizes = new HashMap<>();
    private BlockPos northTrailhead;

    @Override
    public void northTrailhead(BlockPos pos) {
        northTrailhead = pos.immutable();
    }

    BlockPos northTrailhead() {
        return northTrailhead;
    }

    private final int townX;
    private final boolean finishedRoads;
    private final boolean adaptiveLayout;
    private static final String STOCK_CHEST = "townmarket910:market_stock_chest";

    private TownGenerationPlan(StructureTemplateManager templates, long seed,
                               MarketTownHeightGrid heights) {
        for (Identifier id : TownMarketTownBuilder.templateIds(heights)) {
            if (sizes.containsKey(id)) continue;
            templates.get(id).ifPresent(template -> {
                sizes.put(id, template.getSize());
                if (heights.expanded() && id.getPath().startsWith("imported/")) {
                    captureFoundation(id, template, heights);
                }
                if (heights.wide() && id.getPath().endsWith("chinese_street_lantern")) {
                    captureDetail(template, TownMarketTownBuilder.LANTERN_ARM, new BlockPos(0, 0, 3), new Vec3i(3, 8, 4));
                }
                if (heights.wide() && id.getPath().endsWith("barrel_cabin")) {
                    captureDetail(template, TownMarketTownBuilder.COTTAGE_FLOWER_BOX, new BlockPos(9, 1, 6), new Vec3i(2, 2, 3));
                }
            });
        }
        BlockPos origin = heights.origin();
        townX = origin.getX();
        finishedRoads = heights.finishedRoads();
        adaptiveLayout = heights.adaptiveLayout();
        int extent = heights.extent();
        BoundingBox area = new BoundingBox(origin.getX() - extent, Integer.MIN_VALUE,
                origin.getZ() - extent, origin.getX() + extent, Integer.MAX_VALUE, origin.getZ() + extent);
        TownMarketTownBuilder.plan(origin, RandomSource.create(seed ^ origin.asLong()), this, area, heights, this);
    }

    private void captureDetail(StructureTemplate source, Identifier id, BlockPos minimum, Vec3i size) {
        CompoundTag tag = source.save(new CompoundTag());
        ListTag sourceBlocks = tag.getListOrEmpty("blocks");
        ListTag detail = new ListTag();
        for (int index = 0; index < sourceBlocks.size(); index++) {
            CompoundTag block = sourceBlocks.getCompoundOrEmpty(index).copy();
            ListTag position = block.getListOrEmpty("pos");
            int x = position.getIntOr(0, 0) - minimum.getX();
            int y = position.getIntOr(1, 0) - minimum.getY();
            int z = position.getIntOr(2, 0) - minimum.getZ();
            if (x < 0 || x >= size.getX() || y < 0 || y >= size.getY() || z < 0 || z >= size.getZ()) continue;
            position.set(0, IntTag.valueOf(x));
            position.set(1, IntTag.valueOf(y));
            position.set(2, IntTag.valueOf(z));
            detail.add(block);
        }
        var dimensions = new ListTag();
        dimensions.add(IntTag.valueOf(size.getX()));
        dimensions.add(IntTag.valueOf(size.getY()));
        dimensions.add(IntTag.valueOf(size.getZ()));
        tag.put("size", dimensions);
        tag.put("blocks", detail);
        tag.put("entities", new ListTag());
        var fitted = new StructureTemplate();
        fitted.load(net.minecraft.core.registries.BuiltInRegistries.BLOCK, tag);
        fittedTemplates.put(id, fitted);
        sizes.put(id, size);
    }

    private void captureFoundation(Identifier id, StructureTemplate template, MarketTownHeightGrid heights) {
        boolean landscaped = heights.landscaped(), finishedRoads = heights.finishedRoads();
        CompoundTag tag = template.save(new CompoundTag());
        ListTag blocks = tag.getListOrEmpty("blocks");
        ListTag palette = tag.getListOrEmpty("palette");
        if (palette.isEmpty()) return;
        boolean changedPalette = false;
        for (int index = 0; index < palette.size(); index++) {
            var state = palette.getCompoundOrEmpty(index);
            String idString = state.getStringOr("id", "");
            if (heights.adaptiveLayout() && (idString.equals("minecraft:chest") || idString.equals("minecraft:trapped_chest"))) {
                // Both chest classes share facing, left/right pairing and waterlogging.
                state.putString("id", STOCK_CHEST);
                changedPalette = true;
            } else if (landscaped && id.getPath().endsWith("warehouse_forge") && idString.equals("minecraft:chest")) {
                var properties = new CompoundTag();
                properties.putString("facing", state.getCompoundOrEmpty("properties").getStringOr("facing", "north"));
                state.putString("id", "minecraft:barrel");
                state.put("properties", properties);
                changedPalette = true;
            }
            if (idString.endsWith("_leaves")) {
                var properties = state.getCompoundOrEmpty("properties");
                properties.putString("persistent", "true");
                state.put("properties", properties);
                changedPalette = true;
            }
        }
        Vec3i size = template.getSize();
        int width = size.getX();
        int depth = size.getZ();
        int area = width * depth;
        boolean[] occupiedAboveBase = new boolean[area];
        int baseCount = 0;
        for (int index = 0; index < blocks.size(); index++) {
            var block = blocks.getCompoundOrEmpty(index);
            var pos = block.getListOrEmpty("pos");
            if (pos.getIntOr(1, 0) == 0) {
                baseCount++;
            } else {
                int x = pos.getIntOr(0, -1);
                int z = pos.getIntOr(2, -1);
                if (x >= 0 && x < width && z >= 0 && z < depth) occupiedAboveBase[z * width + x] = true;
            }
        }
        String path = id.getPath();
        int ruinBedState = -1;
        if (landscaped && path.endsWith("crying_creeper_temple")) {
            // The imported ruin is carved into a hillside here, not transplanted into an ocean.
            // Its original layer-zero sea sheet has no edge and must not become exposed sources.
            CompoundTag ruinBed = new CompoundTag();
            ruinBed.putString("id", "minecraft:mossy_cobblestone");
            ruinBedState = palette.size();
            palette.add(ruinBed);
            changedPalette = true;
        }
        boolean landscape = path.endsWith("cherry_pond") || path.endsWith("leviathan_lighthouse")
                || path.endsWith("crying_creeper_temple");
        ListTag kept = new ListTag();
        Map<Integer, Integer> stairStates = new HashMap<>();
        Map<Long, BlockPos> footing = new HashMap<>();
        Map<Long, BlockPos> occupied = new HashMap<>();
        for (int index = 0; index < blocks.size(); index++) {
            var block = blocks.getCompoundOrEmpty(index);
            var pos = block.getListOrEmpty("pos");
            int x = pos.getIntOr(0, 0);
            int y = pos.getIntOr(1, 0);
            int z = pos.getIntOr(2, 0);
            // The redesigned crossing authors its own deck and supported railings.
            // Keep the blueprint's masonry and beams, not the old deck's trim or lamps.
            if (finishedRoads && path.endsWith("medieval_bridge") && y >= 8) continue;
            var materialState = palette.getCompoundOrEmpty(block.getIntOr("state", 0));
            String materialId = materialState.getStringOr("id", "");
            if (heights.adaptiveLayout() && materialId.equals(STOCK_CHEST) && block.contains("nbt")) {
                block = block.copy();
                // Keep inventories, named chests and optional loot tables unchanged.
                block.getCompoundOrEmpty("nbt").putString("id", STOCK_CHEST);
            }
            if (heights.repairLayout() && path.endsWith("crying_creeper_temple")
                    && materialId.equals("minecraft:spruce_stairs") && templeClimbingStair(x, y, z)) {
                int original = block.getIntOr("state", 0);
                var properties = materialState.getCompoundOrEmpty("properties");
                var direction = net.minecraft.core.Direction.byName(properties.getStringOr("facing", ""));
                if (direction != null && properties.getStringOr("half", "").equals("bottom")) {
                    int replacement = stairStates.computeIfAbsent(original, ignored -> {
                        CompoundTag corrected = materialState.copy();
                        corrected.getCompoundOrEmpty("properties").putString("facing", direction.getOpposite().getSerializedName());
                        int indexOfReplacement = palette.size();
                        palette.add(corrected);
                        return indexOfReplacement;
                    });
                    block = block.copy();
                    block.putInt("state", replacement);
                    changedPalette = true;
                }
            }
            if (ruinBedState >= 0 && y == 0 && materialId.equals("minecraft:water")) {
                block = block.copy();
                block.putInt("state", ruinBedState);
                materialId = "minecraft:mossy_cobblestone";
            }
            if (landscaped && (materialId.equals("minecraft:air") || materialId.equals("minecraft:cave_air")
                    || materialId.equals("minecraft:void_air") || materialId.equals("minecraft:structure_void"))) continue;
            if (path.endsWith("airship_short_wing") && y < 4) continue;
            if (y == 0 && x >= 0 && x < width && z >= 0 && z < depth && !landscape
                    && baseCount >= area * 0.8 && !occupiedAboveBase[z * width + x]
                    && !block.contains("nbt")) {
                String material = palette.getCompoundOrEmpty(block.getIntOr("state", 0)).getStringOr("id", "");
                if (isSceneryBase(path, material)) continue;
            }
            if (landscaped && path.endsWith("warehouse_forge") && materialId.equals("minecraft:barrel") && block.contains("nbt")) {
                block = block.copy();
                block.remove("nbt");
            }
            kept.add(block);
            var column = new BlockPos(x, y, z);
            long key = ChunkPos.pack(x, z);
            occupied.merge(key, column, (first, second) -> first.getY() <= second.getY() ? first : second);
            int groundLayer = path.endsWith("hearth_cottage") ? 3 : 1;
            if (y <= groundLayer) {
                footing.merge(key, column, (first, second) -> first.getY() <= second.getY() ? first : second);
            }
        }
        foundations.put(id, List.copyOf(footing.values()));
        occupiedColumns.put(id, List.copyOf(occupied.values()));
        if (landscaped && path.endsWith("medieval_bridge") && width == 7) {
            ListTag widened = new ListTag();
            for (int index = 0; index < kept.size(); index++) {
                var block = kept.getCompoundOrEmpty(index);
                var pos = block.getListOrEmpty("pos");
                int x = pos.getIntOr(0, 0);
                if (x < 3) widened.add(block);
                if (x >= 3) {
                    int copies = x == 3 ? 3 : 1;
                    for (int copy = 0; copy < copies; copy++) {
                        CompoundTag shifted = block.copy();
                        var shiftedPos = shifted.getListOrEmpty("pos");
                        shiftedPos.set(0, IntTag.valueOf(x + (x == 3 ? copy : 2)));
                        widened.add(shifted);
                    }
                }
            }
            tag.getListOrEmpty("size").set(0, IntTag.valueOf(9));
            sizes.put(id, new Vec3i(9, size.getY(), depth));
            kept = widened;
            changedPalette = true;
        }
        if (changedPalette || kept.size() < blocks.size()) {
            tag.put("blocks", kept);
            var fitted = new StructureTemplate();
            fitted.load(net.minecraft.core.registries.BuiltInRegistries.BLOCK, tag);
            fittedTemplates.put(id, fitted);
        }
    }

    // Interior flights in the source schematic, before the whole temple is rotated.
    private static boolean templeClimbingStair(int x, int y, int z) {
        if ((x == 23 || x == 24) && y >= 1 && y <= 3) return z == y + 6;
        if (x == 27 && y >= 4 && y <= 6) return z == y + 13;
        if (x == 28 && y >= 7 && y <= 11) return z == 26 - y;
        if (x == 27 && y >= 12 && y <= 14) return z == y + 3;
        return (z == 19 && (y >= 15 && y <= 20 && x + y == 39
                || y >= 15 && y <= 17 && x + y == 27 || y >= 21 && y <= 24 && x + y == 33))
                || z == 18 && y >= 18 && y <= 20 && y - x == 8;
    }

    private static boolean isSceneryBase(String path, String material) {
        return switch (material) {
            case "minecraft:cyan_terracotta" -> path.endsWith("trading_hall") || path.endsWith("guild_hall");
            case "minecraft:andesite" -> path.endsWith("grand_guild_warehouse") || path.endsWith("azure_cherry_manor");
            case "minecraft:grass_block", "minecraft:dirt", "minecraft:coarse_dirt", "minecraft:rooted_dirt",
                 "minecraft:stone", "minecraft:cobblestone" -> true;
            default -> false;
        };
    }

    static TownGenerationPlan get(WorldGenLevel world, MarketTownHeightGrid heights) {
        return get(world.getLevel().getStructureTemplateManager(), world.getSeed(), heights);
    }

    static TownGenerationPlan get(StructureTemplateManager templates, long seed, MarketTownHeightGrid heights) {
        Map<Key, TownGenerationPlan> worldPlans;
        synchronized (PLANS) {
            worldPlans = PLANS.computeIfAbsent(templates, ignored -> new ConcurrentHashMap<>());
        }
        Key key = new Key(seed, heights.origin(), heights.extent(), heights.farmApproaches(),
                heights.gradedStreets(), heights.finishedRoads(), heights.connectedFrontages(), heights.furnishedFrontages(),
                heights.civicLayout(), heights.townHallLayout(), heights.repairLayout(), heights.adaptiveLayout(),
                heights.contouredLayout(), heights.chapterTwoLayout(), heights.contourStreets());
        return worldPlans.computeIfAbsent(key, ignored -> new TownGenerationPlan(templates, key.seed(), heights));
    }

    /** Lowest possible write before the canopy-to-sky pass; no world reads or loads. */
    int affectedFloor(ChunkPos chunk) {
        long key = chunk.pack();
        var placements = chunks.get(key);
        if (placements == null) return Integer.MAX_VALUE;
        int floor = Integer.MAX_VALUE;
        for (int bottom : clearColumns.getOrDefault(key, Map.of()).values()) floor = Math.min(floor, bottom - 1);
        for (var column : townFoundations.getOrDefault(key, Map.of()).values()) floor = Math.min(floor, column.bottom());
        for (long interval : clearWalkways.getOrDefault(key, Map.of()).values()) floor = Math.min(floor, (int) (interval >> 32));
        for (var placement : placements) {
            if (placement instanceof Fill fill) floor = Math.min(floor, Math.min(fill.y1(), fill.y2()));
            else if (placement instanceof Template template) floor = Math.min(floor, template.origin().getY());
            else if (placement instanceof Emblem emblem) floor = Math.min(floor, emblem.pos().getY());
            else if (placement instanceof Sign sign) floor = Math.min(floor, sign.pos().getY());
        }
        return floor;
    }

    Set<BlockPos> placeChunk(WorldGenLevel world, ChunkPos chunk, BoundingBox bounds) {
        return placeChunk(world, chunk, bounds, TownMarketTownBuilder.templatePlacer(world, fittedTemplates));
    }

    Set<BlockPos> placeChunk(WorldGenLevel world, ChunkPos chunk, BoundingBox bounds, StructureTemplateManager manager) {
        return placeChunk(world, chunk, bounds, TownMarketTownBuilder.templatePlacer(world, manager, fittedTemplates));
    }

    private Set<BlockPos> placeChunk(WorldGenLevel world, ChunkPos chunk, BoundingBox bounds,
                                     TownMarketTownBuilder.TemplatePlacer templates) {
        List<Placement> placements = chunks.get(chunk.pack());
        if (placements == null) {
            return Set.of();
        }
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        // At top_layer_modification the live surface includes trees and other features.
        // Clear it before any of the town's own templates or garden trees are placed.
        Map<Long, Integer> columns = clearColumns.getOrDefault(chunk.pack(), Map.of());
        int topSection = finishedRoads ? world.getChunk(chunk.x(), chunk.z()).getHighestFilledSectionIndex() : -1;
        int highestOccupiedY = topSection < 0 ? world.getMinY() - 1
                : world.getMinY() + (topSection + 1) * 16 - 1;
        columns.forEach((position, bottom) -> {
            int x = ChunkPos.getX(position);
            int z = ChunkPos.getZ(position);
            // Scan through the highest occupied section, including isolated blocks
            // that an in-progress worldgen heightmap may not yet know about.
            int top = Math.min(bounds.maxY(), finishedRoads ? highestOccupiedY
                    : world.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
            int lowest = Math.max(bottom, bounds.minY());
            for (int y = lowest; y <= top; y++) {
                cursor.set(x, y, z);
                if (!world.getBlockState(cursor).isAir()) {
                    world.setBlock(cursor, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            if (finishedRoads && lowest <= top && lowest > bounds.minY()) {
                grassExposedDirt(world, cursor.set(x, lowest - 1, z));
            }
        });
        townFoundations.getOrDefault(chunk.pack(), Map.of()).forEach((position, column) -> {
            int x = ChunkPos.getX(position);
            int z = ChunkPos.getZ(position);
            for (int y = Math.max(column.bottom(), bounds.minY()); y <= Math.min(column.top(), bounds.maxY()); y++) {
                world.setBlock(cursor.set(x, y, z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
            }
        });
        for (Placement placement : placements) {
            placement.place(world, bounds, templates, cursor);
        }
        // The natural-terrain pass is deliberately first; the protected headroom pass
        // is last so no template trim or later terrain fill can cut the public path.
        clearWalkways.getOrDefault(chunk.pack(), Map.of()).forEach((position, interval) -> {
            int x = ChunkPos.getX(position), z = ChunkPos.getZ(position);
            int bottom = (int) (interval >> 32), top = interval.intValue();
            for (int y = Math.max(bottom, bounds.minY()); y <= Math.min(top, bounds.maxY()); y++) {
                cursor.set(x, y, z);
                if (!world.getBlockState(cursor).isAir()) world.setBlock(cursor, Blocks.AIR.defaultBlockState(), 2);
            }
        });
        for (Placement placement : placements) {
            if (!(placement instanceof Fill fill) || !fill.state().hasBlockEntity()) {
                continue;
            }
            BlockPos pos = cursor.set(fill.x1(), fill.y1(), fill.z1());
            if (!bounds.isInside(pos) || !world.getBlockState(pos).is(fill.state().getBlock())) {
                continue;
            }
            if (world.getBlockEntity(pos) instanceof MarketBannerBlockEntity banner) {
                MarketBanners.applyPatterns(banner, world.registryAccess());
            } else if (world.getBlockEntity(pos) instanceof MarketStockChestBlockEntity chest) {
                MarketOutpostDecorations.nameStockChest(chest, townX);
            }
        }
        if (!finishedRoads || columns.isEmpty()) return Set.of();
        var placedLogs = new HashSet<BlockPos>();
        scanCanopy(world, columns, (pos, state) -> {
            if (state.is(net.minecraft.tags.BlockTags.LOGS)) placedLogs.add(pos.immutable());
        });
        return placedLogs;
    }

    private static void grassExposedDirt(net.minecraft.world.level.LevelAccessor world, BlockPos ground) {
        var state = world.getBlockState(ground);
        if (state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT)) {
            world.setBlock(ground, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
    }

    private static void scanCanopy(net.minecraft.world.level.LevelAccessor level, Map<Long, Integer> columns,
                                   java.util.function.BiConsumer<BlockPos, BlockState> inspect) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        columns.forEach((column, bottom) -> {
            int x = ChunkPos.getX(column);
            int z = ChunkPos.getZ(column);
            int top = Math.min(level.getMaxY(), level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z));
            for (int y = Math.max(bottom, level.getMinY()); y < top; y++) {
                inspect.accept(cursor.set(x, y, z), level.getBlockState(cursor));
            }
        });
    }

    void clearLateCanopy(net.minecraft.server.level.ServerLevel level, ChunkPos chunk, Set<BlockPos> placedLogs) {
        scanCanopy(level, clearColumns.getOrDefault(chunk.pack(), Map.of()), (pos, state) -> {
            boolean naturalLeaves = state.is(net.minecraft.tags.BlockTags.LEAVES)
                    && !state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT);
            boolean lateLog = finishedRoads && state.is(net.minecraft.tags.BlockTags.LOGS) && !placedLogs.contains(pos);
            if (!naturalLeaves && !lateLog) return;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            if (lateLog && level.getBlockState(pos).isAir()) grassExposedDirt(level, pos.below());
        });
    }

    @Override
    public void set(BlockPos pos, BlockState state) {
        fill(pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ(), state);
    }

    @Override
    public void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
        if (adaptiveLayout && (state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST))) {
            state = ModBlocks.MARKET_STOCK_CHEST.get().withPropertiesOf(state);
        }
        add(x1, z1, x2, z2, new Fill(x1, y1, z1, x2, y2, z2, state));
    }

    @Override
    public void emblem(BlockPos pos, BlockState state, TownEmblemTile tile) {
        add(pos.getX(), pos.getZ(), pos.getX(), pos.getZ(), new Emblem(pos.immutable(), state, tile));
    }

    @Override
    public void clearWalkway(int x, int z, int bottom, int top) {
        // The latest road design owns the interval. In particular, do not merge a
        // low cut with a high bridge deck and accidentally punch through the deck.
        clearWalkways.computeIfAbsent(ChunkPos.pack(x >> 4, z >> 4), ignored -> new HashMap<>())
                .put(ChunkPos.pack(x, z), ((long) bottom << 32) | (top & 0xffffffffL));
    }

    @Override
    public void clearAbove(int x, int y, int z) {
        clearColumns.computeIfAbsent(ChunkPos.pack(x >> 4, z >> 4), ignored -> new HashMap<>())
                .merge(ChunkPos.pack(x, z), y, Math::min);
    }

    @Override
    public void lightIfOpen(BlockPos pos) {
        add(pos.getX(), pos.getZ(), pos.getX(), pos.getZ(), (world, bounds, templates, cursor) -> {
            if (bounds.isInside(pos) && world.getBlockState(pos).isAir() && world.getBlockState(pos.above()).isAir()) {
                world.setBlock(pos, Blocks.LIGHT.defaultBlockState(), 2);
            }
        });
    }

    @Override
    public void townFoundation(int x, int z, int bottom, int top) {
        townFoundations.computeIfAbsent(ChunkPos.pack(x >> 4, z >> 4), ignored -> new HashMap<>())
                .merge(ChunkPos.pack(x, z), new FoundationColumn(bottom, top), (old, next) ->
                        new FoundationColumn(Math.min(old.bottom(), next.bottom()), Math.max(old.top(), next.top())));
    }

    private record FoundationColumn(int bottom, int top) {
    }

    @Override
    public void npcPost(String role, BlockPos pos) {
        npcPosts.put(role, pos.immutable());
    }

    BlockPos npcPost(String role) {
        return npcPosts.get(role);
    }

    Map<String, BlockPos> npcPosts() {
        return Map.copyOf(npcPosts);
    }

    @Override
    public void npcRoute(String role, List<BlockPos> route) {
        npcRoutes.put(role, List.copyOf(route));
    }

    Map<String, List<BlockPos>> npcRoutes() {
        return Map.copyOf(npcRoutes);
    }

    @Override
    public void sign(BlockPos pos, BlockState state, String[] lines, boolean glowing) {
        add(pos.getX(), pos.getZ(), pos.getX(), pos.getZ(), new Sign(pos, state, lines, glowing));
    }

    @Override
    public Vec3i size(Identifier id) {
        return sizes.get(id);
    }

    @Override
    public List<BlockPos> occupiedColumns(Identifier id) {
        return occupiedColumns.getOrDefault(id, List.of());
    }

    @Override
    public List<BlockPos> foundation(Identifier id) {
        return foundations.getOrDefault(id, List.of());
    }

    @Override
    public boolean place(Identifier id, BlockPos origin, Rotation rotation, Mirror mirror, BoundingBox bounds, RandomSource random) {
        Vec3i size = size(id);
        if (size == null) {
            return false;
        }
        boolean turned = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        int width = turned ? size.getZ() : size.getX();
        int depth = turned ? size.getX() : size.getZ();
        add(origin.getX(), origin.getZ(), origin.getX() + width - 1, origin.getZ() + depth - 1,
                new Template(id, origin, rotation, mirror, random.nextLong()));
        return true;
    }

    private void add(int x1, int z1, int x2, int z2, Placement placement) {
        for (int x = x1 >> 4; x <= x2 >> 4; x++) {
            for (int z = z1 >> 4; z <= z2 >> 4; z++) {
                chunks.computeIfAbsent(ChunkPos.pack(x, z), ignored -> new ArrayList<>()).add(placement);
            }
        }
    }

    private record Key(long seed, BlockPos origin, int extent, boolean farmApproaches, boolean gradedStreets,
                       boolean finishedRoads, boolean connectedFrontages, boolean furnishedFrontages,
                       boolean civicLayout, boolean townHallLayout, boolean repairLayout, boolean adaptiveLayout,
                       boolean contouredLayout, boolean chapterTwoLayout, boolean contourStreets) {
    }

    private interface Placement {
        void place(WorldGenLevel world, BoundingBox bounds, TownMarketTownBuilder.TemplatePlacer templates,
                   BlockPos.MutableBlockPos cursor);
    }

    private record Fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) implements Placement {
        @Override
        public void place(WorldGenLevel world, BoundingBox bounds, TownMarketTownBuilder.TemplatePlacer templates,
                          BlockPos.MutableBlockPos cursor) {
            for (int x = Math.max(x1, bounds.minX()); x <= Math.min(x2, bounds.maxX()); x++) {
                for (int z = Math.max(z1, bounds.minZ()); z <= Math.min(z2, bounds.maxZ()); z++) {
                    for (int y = Math.max(y1, bounds.minY()); y <= Math.min(y2, bounds.maxY()); y++) {
                        world.setBlock(cursor.set(x, y, z), state, 2);
                    }
                }
            }
        }
    }

    private record Template(Identifier id, BlockPos origin, Rotation rotation, Mirror mirror, long seed) implements Placement {
        @Override
        public void place(WorldGenLevel world, BoundingBox bounds, TownMarketTownBuilder.TemplatePlacer templates,
                          BlockPos.MutableBlockPos cursor) {
            templates.place(id, origin, rotation, mirror, bounds, RandomSource.create(seed));
        }
    }

    private record Emblem(BlockPos pos, BlockState state, TownEmblemTile tile) implements Placement {
        @Override
        public void place(WorldGenLevel world, BoundingBox bounds, TownMarketTownBuilder.TemplatePlacer templates,
                          BlockPos.MutableBlockPos cursor) {
            if (!bounds.isInside(pos)) return;
            world.setBlock(pos, state, 2);
            if (world.getBlockEntity(pos) instanceof TownEmblemBlockEntity entity) entity.setTile(tile);
        }
    }

    private record Sign(BlockPos pos, BlockState state, String[] lines, boolean glowing) implements Placement {
        @Override
        public void place(WorldGenLevel world, BoundingBox bounds, TownMarketTownBuilder.TemplatePlacer templates,
                          BlockPos.MutableBlockPos cursor) {
            if (!bounds.isInside(pos)) {
                return;
            }
            if (state.getBlock() instanceof StandingSignBlock) {
                world.setBlock(pos.below(), Blocks.STONE_BRICKS.defaultBlockState(), 2);
            }
            world.setBlock(pos, state, 2);
            if (world.getBlockEntity(pos) instanceof SignBlockEntity sign) {
                var text = SignText.EMPTY.asMutable();
                if (glowing) text.setColor(DyeColor.YELLOW).setTextGlowing(true);
                for (int line = 0; line < lines.length; line++) {
                    text.setLine(line, Component.literal(lines[line]));
                }
                var tag = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, world.registryAccess());
                tag.store("front_text", SignText.CODEC, text.asImmutable());
                tag.store("back_text", SignText.CODEC, text.asImmutable());
                sign.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING,
                        world.registryAccess(), tag.buildResult()));
                sign.setChanged();
            }
        }
    }
}
