package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.util.ProblemReporter;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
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
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

final class TownGenerationPlan implements TownMarketTownBuilder.Setter, TownMarketTownBuilder.TemplatePlacer {
    private static final Map<StructureTemplateManager, Map<Key, TownGenerationPlan>> PLANS = new WeakHashMap<>();

    private final Map<Long, List<Placement>> chunks = new HashMap<>();
    private final Map<Long, Map<Long, Integer>> clearColumns = new HashMap<>();
    private final Map<String, BlockPos> npcPosts = new HashMap<>();
    private final Map<String, List<BlockPos>> npcRoutes = new HashMap<>();
    private final Map<Identifier, List<BlockPos>> foundations = new HashMap<>();
    private final Map<Identifier, StructureTemplate> fittedTemplates = new HashMap<>();
    private final Map<Identifier, Vec3i> sizes = new HashMap<>();
    private final int townX;

    private TownGenerationPlan(StructureTemplateManager templates, long seed,
                               MarketTownHeightGrid heights) {
        for (Identifier id : TownMarketTownBuilder.templateIds()) {
            if (sizes.containsKey(id)) continue;
            templates.get(id).ifPresent(template -> {
                sizes.put(id, template.getSize());
                if (heights.expanded() && id.getPath().startsWith("imported/")) {
                    captureFoundation(id, template);
                }
            });
        }
        BlockPos origin = heights.origin();
        townX = origin.getX();
        int extent = heights.extent();
        BoundingBox area = new BoundingBox(origin.getX() - extent, Integer.MIN_VALUE,
                origin.getZ() - extent, origin.getX() + extent, Integer.MAX_VALUE, origin.getZ() + extent);
        TownMarketTownBuilder.plan(origin, RandomSource.create(seed ^ origin.asLong()), this, area, heights, this);
    }

    private void captureFoundation(Identifier id, StructureTemplate template) {
        CompoundTag tag = template.save(new CompoundTag());
        ListTag blocks = tag.getListOrEmpty("blocks");
        ListTag palette = tag.getListOrEmpty("palette");
        if (palette.isEmpty()) return;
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
        boolean landscape = path.endsWith("cherry_pond") || path.endsWith("leviathan_lighthouse")
                || path.endsWith("crying_creeper_temple");
        ListTag kept = new ListTag();
        Map<Long, BlockPos> footing = new HashMap<>();
        for (int index = 0; index < blocks.size(); index++) {
            var block = blocks.getCompoundOrEmpty(index);
            var pos = block.getListOrEmpty("pos");
            int x = pos.getIntOr(0, 0);
            int y = pos.getIntOr(1, 0);
            int z = pos.getIntOr(2, 0);
            if (y == 0 && x >= 0 && x < width && z >= 0 && z < depth && !landscape
                    && baseCount >= area * 0.8 && !occupiedAboveBase[z * width + x]
                    && !block.contains("nbt")) {
                String material = palette.getCompoundOrEmpty(block.getIntOr("state", 0)).getStringOr("id", "");
                if (isSceneryBase(path, material)) continue;
            }
            kept.add(block);
            int groundLayer = path.endsWith("hearth_cottage") ? 3 : 1;
            if (y <= groundLayer) {
                var foot = new BlockPos(x, y, z);
                footing.merge(ChunkPos.pack(x, z), foot, (first, second) -> first.getY() <= second.getY() ? first : second);
            }
        }
        foundations.put(id, List.copyOf(footing.values()));
        if (kept.size() < blocks.size()) {
            tag.put("blocks", kept);
            var fitted = new StructureTemplate();
            fitted.load(net.minecraft.core.registries.BuiltInRegistries.BLOCK, tag);
            fittedTemplates.put(id, fitted);
        }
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
        Key key = new Key(seed, heights.origin(), heights.extent(), heights.farmApproaches());
        return worldPlans.computeIfAbsent(key, ignored -> new TownGenerationPlan(templates, key.seed(), heights));
    }

    void placeChunk(WorldGenLevel world, ChunkPos chunk, BoundingBox bounds) {
        List<Placement> placements = chunks.get(chunk.pack());
        if (placements == null) {
            return;
        }
        var templates = TownMarketTownBuilder.templatePlacer(world, true, fittedTemplates);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        // At top_layer_modification the live surface includes trees and other features.
        // Clear it before any of the town's own templates or garden trees are placed.
        clearColumns.getOrDefault(chunk.pack(), Map.of()).forEach((position, bottom) -> {
            int x = ChunkPos.getX(position);
            int z = ChunkPos.getZ(position);
            int top = Math.min(bounds.maxY(), world.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
            for (int y = Math.max(bottom, bounds.minY()); y <= top; y++) {
                world.setBlock(cursor.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
        });
        for (Placement placement : placements) {
            placement.place(world, bounds, templates, cursor);
        }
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
    }

    @Override
    public void set(BlockPos pos, BlockState state) {
        fill(pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ(), state);
    }

    @Override
    public void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
        add(x1, z1, x2, z2, new Fill(x1, y1, z1, x2, y2, z2, state));
    }

    @Override
    public void clearAbove(int x, int y, int z) {
        clearColumns.computeIfAbsent(ChunkPos.pack(x >> 4, z >> 4), ignored -> new HashMap<>())
                .merge(ChunkPos.pack(x, z), y, Math::min);
    }

    @Override
    public void npcPost(String role, BlockPos pos) {
        npcPosts.put(role, pos.immutable());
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
    public void sign(BlockPos pos, String[] lines) {
        add(pos.getX(), pos.getZ(), pos.getX(), pos.getZ(), new Sign(pos, lines));
    }

    @Override
    public Vec3i size(Identifier id) {
        return sizes.get(id);
    }

    @Override
    public List<BlockPos> foundation(Identifier id) {
        return foundations.getOrDefault(id, List.of());
    }

    @Override
    public boolean place(Identifier id, BlockPos origin, Rotation rotation, BoundingBox bounds, RandomSource random) {
        Vec3i size = size(id);
        if (size == null) {
            return false;
        }
        boolean turned = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        int width = turned ? size.getZ() : size.getX();
        int depth = turned ? size.getX() : size.getZ();
        add(origin.getX(), origin.getZ(), origin.getX() + width - 1, origin.getZ() + depth - 1,
                new Template(id, origin, rotation, random.nextLong()));
        return true;
    }

    private void add(int x1, int z1, int x2, int z2, Placement placement) {
        for (int x = x1 >> 4; x <= x2 >> 4; x++) {
            for (int z = z1 >> 4; z <= z2 >> 4; z++) {
                chunks.computeIfAbsent(ChunkPos.pack(x, z), ignored -> new ArrayList<>()).add(placement);
            }
        }
    }

    private record Key(long seed, BlockPos origin, int extent, boolean farmApproaches) {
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

    private record Template(Identifier id, BlockPos origin, Rotation rotation, long seed) implements Placement {
        @Override
        public void place(WorldGenLevel world, BoundingBox bounds, TownMarketTownBuilder.TemplatePlacer templates,
                          BlockPos.MutableBlockPos cursor) {
            templates.place(id, origin, rotation, bounds, RandomSource.create(seed));
        }
    }

    private record Sign(BlockPos pos, String[] lines) implements Placement {
        @Override
        public void place(WorldGenLevel world, BoundingBox bounds, TownMarketTownBuilder.TemplatePlacer templates,
                          BlockPos.MutableBlockPos cursor) {
            if (!bounds.isInside(pos)) {
                return;
            }
            world.setBlock(pos.below(), Blocks.STONE_BRICKS.defaultBlockState(), 2);
            world.setBlock(pos, Blocks.SPRUCE_SIGN.defaultBlockState(), 2);
            if (world.getBlockEntity(pos) instanceof SignBlockEntity sign) {
                var text = SignText.EMPTY.asMutable();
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
