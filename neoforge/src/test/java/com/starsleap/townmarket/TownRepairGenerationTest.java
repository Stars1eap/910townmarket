package com.starsleap.townmarket;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.Optional;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMapper;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Uses real resources and the production planner; no game or server is launched. */
public final class TownRepairGenerationTest {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registerBlocks();
        checkEmblemTiles();
        checkAdaptiveExtent();
        Path directory = Files.createTempDirectory("910-repair-generation-");
        var location = new PackLocationInfo("town-repair-test", Component.literal("910 test"), PackSource.DEFAULT, Optional.empty());
        try (var storage = LevelStorageSource.createDefault(directory).createAccess("isolated");
             var resources = new MultiPackResourceManager(PackType.SERVER_DATA,
                     List.of(new PathPackResources(location, Path.of("src/main/resources"))))) {
            checkLayoutPersistence(directory);
            checkAdaptiveTiling();
            var templates = new StructureTemplateManager(resources, storage, DataFixers.getDataFixer(), BuiltInRegistries.BLOCK);
            for (String terrain : List.of("flat", "rolling", "bay", "two_rivers")) {
                checkTown(templates, terrain);
            }
        } finally {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static void checkAdaptiveExtent() {
        String label = "adaptive town size";
        int flat = MarketOutpostStructure.adaptiveExtent(100, 0, 0);
        int rolling = MarketOutpostStructure.adaptiveExtent(84, 28, 0);
        require(2 * flat + 1 >= 1960 && 2 * flat + 1 <= 2040, label, "flat town is not centered on 2000 blocks");
        require(rolling > flat, label, "more difficult land did not change the planned size");
        for (int usable = 0; usable <= 100; usable++) {
            for (int relief = 0; relief <= 80; relief++) {
                int extent = MarketOutpostStructure.adaptiveExtent(usable, relief, 0);
                int side = 2 * extent + 1;
                require(MarketTownHeightGrid.validAdaptiveExtent(extent) && side >= 1900 && side <= 2100,
                        label, "ordinary terrain escaped the target band: " + side);
            }
        }
        int justPast = MarketOutpostStructure.adaptiveExtent(88, 28, 1057);
        int farther = MarketOutpostStructure.adaptiveExtent(88, 28, 1177);
        require(justPast >= 1057 && justPast < 1057 + 8 && farther >= 1177 && farther < 1177 + 8,
                label, "coastal extension must take only the extra distance required by the landing");
        require(2 * MarketOutpostStructure.adaptiveExtent(88, 28, 2000) + 1 <= 2500,
                label, "coastal extent exceeded the absolute cap");
        var site = new BlockPos(0, 72, 0);
        require(MarketOutpostStructure.surveyAdaptiveExtent((x, z) -> z >= 920 ? 62 : 72, site, 63, 100, 0) == flat,
                label, "the town expanded out to sea without a dry landing");
        require(MarketOutpostStructure.surveyAdaptiveExtent((x, z) -> x >= 940 ? 62 : 72, site, 63, 100, 0) == flat,
                label, "a side without an approach affected the size");
        require(MarketOutpostStructure.surveyAdaptiveExtent((x, z) -> z >= 980 && z <= 1010 ? 62 : 72,
                site, 63, 100, 0) == flat, label, "a local pool enlarged the entire town");
        int coastal = MarketOutpostStructure.surveyAdaptiveExtent((x, z) -> z >= 906 && z < 1160 ? 62 : 71,
                site, 63, 100, 0);
        require(coastal >= 1175 && coastal <= 1192, label, "verified shore did not extend the road envelope: " + coastal);

    }

    private static void checkLayoutPersistence(Path root) throws Exception {
        var a = root.resolve("layout-a");
        var b = root.resolve("layout-b");
        var old = root.resolve("layout-r2");
        var flat = new MarketOutpostStructure.LandscapeSite(new BlockPos(5171, 72, -225), 992);
        var coast = new MarketOutpostStructure.LandscapeSite(new BlockPos(-5217, 71, 4734), 1248);
        MarketTownPlacement.writeAdaptiveLayout(a, flat);
        require(MarketTownPlacement.readLayout(b) == null, "layout", "a new world picked up another world's layout");
        MarketTownPlacement.writeAdaptiveLayout(b, coast);
        require(MarketTownPlacement.readLayout(a).equals(new MarketTownPlacement.Layout("13", flat.origin(), flat.extent())),
                "layout", "the reloaded flat world changed site or size");
        require(MarketTownPlacement.readLayout(b).equals(new MarketTownPlacement.Layout("13", coast.origin(), coast.extent())),
                "layout", "the coastal size did not survive independently");
        Path chapterTwo = root.resolve("layout-11/data/townmarket910/compact-town-layout");
        AtomicFiles.writeString(chapterTwo, "11\n5171 72 -225\n992\n", false);
        require(MarketTownPlacement.readLayout(root.resolve("layout-11"))
                        .equals(new MarketTownPlacement.Layout("11", flat.origin(), flat.extent())),
                "layout", "original chapter two towns must keep their layout");
        Path r3 = root.resolve("layout-r3/data/townmarket910/compact-town-layout");
        AtomicFiles.writeString(r3, "10\n5171 72 -225\n992\n", false);
        require(MarketTownPlacement.readLayout(root.resolve("layout-r3"))
                        .equals(new MarketTownPlacement.Layout("10", flat.origin(), flat.extent())),
                "layout", "r3 layout was converted or rejected");
        Path marker = old.resolve("data/townmarket910/compact-town-layout");
        AtomicFiles.writeString(marker, "8\n5171 72 -225\n", false);
        require(MarketTownPlacement.readLayout(old).equals(new MarketTownPlacement.Layout("8", flat.origin(), 504)),
                "layout", "r2 lost its original site or footprint");
    }

    private static void checkAdaptiveTiling() {
        for (int extent : new int[]{952, 992, 1000, 1048, 1176, 1248}) {
            for (var site : List.of(new BlockPos(-193, 72, 31), new BlockPos(10000, 72, -9999))) {
                var anchor = ChunkPos.containing(site);
                int tiles = MarketTownPlacement.tileRadius(extent);
                for (int x = (site.getX() - extent) >> 4; x <= (site.getX() + extent) >> 4; x++) {
                    for (int z = (site.getZ() - extent) >> 4; z <= (site.getZ() + extent) >> 4; z++) {
                        int ownerX = anchor.x() + 8 * Math.floorDiv(x - anchor.x() + 4, 8);
                        int ownerZ = anchor.z() + 8 * Math.floorDiv(z - anchor.z() + 4, 8);
                        var owner = new ChunkPos(ownerX, ownerZ);
                        var bounds = MarketTownPlacement.tileBounds(owner, -64, 320);
                        require(MarketTownPlacement.isTileStart(anchor, owner, tiles)
                                        && bounds.isInside(new BlockPos(x * 16, 72, z * 16))
                                        && bounds.isInside(new BlockPos(x * 16 + 15, 72, z * 16 + 15)),
                                "layout", "uncovered edge chunk at " + x + ", " + z + " for extent " + extent);
                    }
                }
            }
        }
    }

    private static void checkEmblemTiles() {
        var start = new BlockPos(15, 63, 15);
        for (Direction face : Direction.values()) {
            for (int[] size : new int[][]{{1, 1}, {2, 1}, {2, 2}, {5, 5}, {10, 10}, {16, 16}}) {
                int width = size[0], height = size[1];
                var last = start.relative(TownEmblemTile.right(face), width - 1)
                        .relative(TownEmblemTile.down(face), height - 1);
                var rect = TownEmblemTile.fromCorners(last, start, face);
                require(rect != null && rect.width() == width && rect.height() == height
                                && rect.target(0, 0).equals(start.relative(face))
                                && rect.target(width - 1, height - 1).equals(last.relative(face)),
                        "emblem", "corner layout is incorrect for " + face + " / " + width + "x" + height);
                for (int row = 0; row < height; row++) for (int column = 0; column < width; column++) {
                    var tile = new TownEmblemTile(width, height, column, row);
                    float right = column + 1 == width ? 1 : new TownEmblemTile(width, height, column + 1, row).u0();
                    float bottom = row + 1 == height ? 1 : new TownEmblemTile(width, height, column, row + 1).v0();
                    require(tile.u1() == right && tile.v1() == bottom, "emblem", "image tiles have a gap");
                }
            }
            require(TownEmblemTile.fromCorners(start, start.relative(face), face) == null,
                    "emblem", "selection must stay on one plane");
        }
    }

    private static void registerBlocks() throws Exception {
        var registry = (MappedRegistry<?>) BuiltInRegistries.BLOCK;
        registry.unfreeze(true);
        var constructor = RegisterEvent.class.getDeclaredConstructor(net.minecraft.resources.ResourceKey.class,
                net.minecraft.core.Registry.class);
        constructor.setAccessible(true);
        var event = constructor.newInstance(Registries.BLOCK, registry);
        Method register = Arrays.stream(ModBlocks.BLOCKS.getClass().getSuperclass().getDeclaredMethods())
                .filter(method -> Arrays.equals(method.getParameterTypes(), new Class<?>[]{RegisterEvent.class}))
                .findFirst().orElseThrow();
        register.setAccessible(true);
        register.invoke(ModBlocks.BLOCKS, event);
        registry.freeze();
    }

    private static void checkTown(StructureTemplateManager templates, String terrain) {
        var origin = new BlockPos(10000, 72, 10000);
        int extent = MarketOutpostStructure.adaptiveExtent(terrain.equals("flat") ? 100 : 82,
                terrain.equals("flat") ? 0 : 27, terrain.equals("bay") ? 1248 : 0);
        int step = 2 * MarketTownHeightGrid.STEP, grid = extent * 2 / step + 1;
        int[] heights = new int[grid * grid];
        int[] ground = new int[heights.length];
        for (int i = 0; i < heights.length; i++) {
            double x = i % grid * step - extent, z = i / grid * step - extent;
            boolean river = terrain.equals("two_rivers") && Math.abs(x) <= 70
                    && (Math.abs(z - 130) <= 12 || Math.abs(z - 198) <= 12);
            boolean water = river || terrain.equals("bay") && x >= 128 && (Math.abs(z) <= 96 || x >= 312);
            heights[i] = water ? 62 : terrain.equals("flat") || terrain.equals("two_rivers") ? 72
                    : 72 + (int) Math.round(5 * Math.cos(x / 85) + 5 * Math.sin(z / 86) + Math.max(0, -x - 60) * .032);
            ground[i] = water ? 48 : heights[i];
        }
        MarketTownHeightGrid.Harbor harbor = null;
        if (terrain.equals("bay")) {
            var profile = new MarketTownHeightGrid(origin, step, grid, heights, ground, extent, null,
                    true, true, true, true, true, true, true, true, true, true);
            int gate = TownMarketTownBuilder.findWaterGate(profile, 136, 0, 62, Direction.EAST);
            require(gate > 0, terrain, "deep bay has no corridor for the water gate");
            harbor = new MarketTownHeightGrid.Harbor(136, 0, 62, Direction.EAST, gate);
            require(TownMarketTownBuilder.adaptiveShipBerth(profile, harbor) != null, terrain, "full flower ship cannot fit the deep bay");
            require(TownMarketTownBuilder.adaptiveShipBerth(profile, new MarketTownHeightGrid.Harbor(136 + gate - 45, 0, 62, Direction.EAST, 45)) == null,
                    terrain, "a blocked gangway still qualified for a berth");
        }
        var fixture = new MarketTownHeightGrid(origin, step, grid, heights, ground, extent, harbor,
                true, true, true, true, true, true, true, true, true, true, true, true);
        var plan = TownGenerationPlan.get(templates, 1048912L + terrain.hashCode(), fixture);
        var posts = plan.npcPosts();
        var routes = plan.npcRoutes();
        require(posts.containsKey("vendor") && posts.containsKey("guildmaster"), terrain, "missing civic roles");
        require(!posts.containsKey("gatekeeper"), terrain, "deprecated gatekeeper was still placed");
        var vendor = posts.get("vendor");
        var guild = posts.get("guildmaster");
        require(Math.abs(vendor.getX() - origin.getX()) <= 7 && guild.getX() < origin.getX() - 14,
                terrain, "town hall must house the mayor, with the guild in the west exchange (" + vendor + ", " + guild + ")");
        for (String section : List.of("north", "south")) {
            require(routes.getOrDefault("registrar:" + section, List.of()).size() >= 2, terrain, "missing " + section + " registration route");
            for (int side : new int[]{-1, 1}) {
                require(posts.containsKey("gate_archer:" + section + ":" + side), terrain, "missing gate post " + section + ":" + side);
                require(posts.containsKey("checkpoint_archer:" + section + ":" + side), terrain, "missing checkpoint post " + section + ":" + side);
            }
        }
        require(posts.keySet().stream().filter(k -> k.startsWith("wall_archer")).count() >= 24, terrain, "not enough wall archers");
        if (terrain.equals("flat")) {
            for (int side : new int[]{-1, 1}) {
                long neighborhoods = posts.entrySet().stream().filter(e -> e.getKey().matches("district_home:[^:]+")
                        && Integer.signum(e.getValue().getX() - origin.getX()) == side).count();
                require(neighborhoods >= 6, terrain, "not enough repeated homes on side " + side + ": " + neighborhoods);
                require(posts.entrySet().stream().filter(e -> e.getKey().startsWith("district_park:")
                                && Integer.signum(e.getValue().getX() - origin.getX()) == side).count() >= 2,
                        terrain, "only one decoration or no decoration on side " + side);
            }
            require(routes.keySet().stream().filter(k -> k.startsWith("district_patrol:")).count() >= 6,
                    terrain, "district patrols did not scale with the street network");
        }
        var blocks = new TerrainSnapshot(plan, templates, fixture);
        checkNorthTrailhead(fixture, blocks, plan.northTrailhead(), terrain);
        checkChapterSites(posts, blocks, terrain);
        if (terrain.equals("flat")) {
            var junction = origin.south(108);
            blocks.placeAround(junction, 22);
            for (int row = 90; row <= 126; row++) {
                var cell = origin.south(row);
                for (int dy = 0; dy <= 8; dy++) {
                    var surface = cell.above(dy);
                    require(!blocks.at(surface).is(Blocks.SPRUCE_PLANKS)
                                    && !blocks.at(surface).is(Blocks.SPRUCE_SLAB), terrain,
                            "a dry street was given the forced two-level wooden overpass at " + surface);
                }
            }
        }
        if (terrain.equals("two_rivers")) {
            for (int row : new int[]{130, 198}) {
                var span = origin.south(row);
                blocks.placeAround(span, 18);
                for (int dz = -3; dz <= 3; dz++) {
                    int wood = 0;
                    for (int dx = -17; dx <= 17; dx++) {
                        var column = span.offset(dx, 0, dz);
                        for (int y = 63; y < 79; y++) {
                            var at = column.atY(y);
                            if (blocks.at(at).is(Blocks.SPRUCE_PLANKS) || blocks.at(at).is(Blocks.SPRUCE_SLAB)) {
                                require(blocks.open(at.above()), terrain, "obstruction on bridge deck at " + at);
                                wood++;
                                break;
                            }
                        }
                    }
                    require(wood >= 9, terrain, "incomplete deck at river row " + (row + dz) + ": " + wood);
                }
            }
        }
        blocks.placeAround(vendor, 8);
        blocks.placeAround(guild, 8);
        // The asymmetric L approaches must be exact reflections about the plaza axis.
        var east = guild.offset(2 * (origin.getX() - guild.getX()), 0, 0);
        var staff = posts.entrySet().stream().filter(e -> e.getKey().startsWith("exchange_worker:")).toList();
        require(staff.size() == 56, terrain, "a mirrored market hall lost its authored stalls: " + staff.size());
        for (var worker : staff) {
            var at = worker.getValue();
            var mirror = at.offset(2 * (origin.getX() - at.getX()), 0, 0);
            require(staff.stream().anyMatch(other -> other.getValue().equals(mirror)), terrain, "stall is not mirrored at " + at);
            blocks.placeAround(at, 2);
            require(blocks.open(at) && !blocks.at(at.below()).isAir(), terrain, "no open trading cell at " + at);
        }
        blocks.placeAround(east, 12);
        require(blocks.open(vendor) && blocks.open(guild), terrain, "a civic NPC is inside a wall");
        require(blocks.roofAbove(vendor) && blocks.roofAbove(guild) && blocks.roofAbove(east),
                terrain, "missing civic hall or exchange: " + vendor + "=" + blocks.roofAbove(vendor) + " " + guild + "=" + blocks.roofAbove(guild) + " " + east + "=" + blocks.roofAbove(east));
        for (BlockPos door : List.of(vendor.south(4), guild.offset(1, 0, 12), east.offset(-1, 0, 12))) {
            blocks.placeAround(door, 9);
            require(blocks.open(door.south()) && blocks.open(door.south(2)), terrain,
                    "a civic approach is blocked outside the south entrance at " + door);
        }
        var square = origin.offset(-7, TownMarketTownBuilder.marketSquareFloor(fixture) - origin.getY(), 75);
        blocks.placeAround(square, 9);
        require(blocks.at(square.above()).is(ModBlocks.TOWN_NOTICE_BOARD.get())
                        && blocks.at(square.south().above()).is(Blocks.DARK_OAK_WALL_SIGN)
                        && blocks.at(square.south().above(2)).is(ModBlocks.TOWN_EMBLEM.get()) && blocks.open(square.south(2).above()),
                terrain, "market notice is missing or its reading area is blocked at " + square);
        for (var entry : posts.entrySet()) {
            if (!entry.getKey().startsWith("gate_archer:") && !entry.getKey().startsWith("checkpoint_archer:")) continue;
            BlockPos foot = entry.getValue();
            blocks.placeAround(foot, 5);
            require(blocks.open(foot) && !blocks.at(foot.below()).isAir(), terrain,
                    entry.getKey() + " has an obstructed or missing platform at " + foot);
            require(blocks.roofAbove(foot), terrain, entry.getKey() + " is missing its oak lookout roof");
        }
        if (harbor != null) {
            require(posts.containsKey("fisher"), terrain, "no harbor service post");
            var berth = TownMarketTownBuilder.adaptiveShipBerth(fixture, harbor);
            BlockPos ship = origin.offset(harbor.x() + berth.distance(), 64 - origin.getY(), berth.side() * 25);
            blocks.placeAround(ship, 9);
            require(blocks.changes.entrySet().stream().anyMatch(e -> e.getValue().is(BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("red_concrete")))
                            && BlockPos.of(e.getKey()).distSqr(ship) < 420), terrain,
                    "authored flower ship not placed in the verified berth at " + ship);
            var lane = origin.offset(harbor.x() + harbor.waterGate(), harbor.waterY() - origin.getY(), harbor.z());
            blocks.placeAround(lane, 15);
            for (int length = -9; length <= 9; length++) {
                var point = lane.relative(harbor.seaward(), length);
                require(blocks.at(point).is(Blocks.WATER) && blocks.at(point.below()).is(Blocks.WATER)
                                && blocks.open(point.above()), terrain, "blocked ship lane at " + point + " (" + blocks.at(point) + ", " + blocks.at(point.below()) + ", " + blocks.at(point.above()) + ")");
            }
        }
        System.out.println(terrain + " production placement: " + (2 * extent + 1)
                + " blocks/side; civic buildings, watchtowers and road/harbor fixtures checked");
    }

    // Sparse, deterministic terrain plus the real rotated templates and final road pass.
    // It does not simulate lighting, entity AI, block entities, or water ticks.
    private static void checkNorthTrailhead(MarketTownHeightGrid fixture, TerrainSnapshot blocks, BlockPos end, String terrain) {
        int gate = fixture.origin().getZ() + TownMarketTownBuilder.landscapeGate(fixture, true);
        require(end != null && gate - end.getZ() >= 228 && gate - end.getZ() <= 335,
                terrain, "north trailhead should be within walking distance beyond the checkpoint: " + end);
        blocks.placeAround(end, 14);
        for (int dx = -4; dx <= 4; dx++) {
            BlockPos floor = end.offset(dx, -1, 0);
            require(roadSurface(blocks.at(floor)) && blocks.open(floor.above()), terrain, "unsafe trailhead width at " + floor);
        }
        for (int dz = 1; dz <= 5; dz++) {
            boolean road = false;
            for (int dy = -3; dy <= 3; dy++) road |= roadSurface(blocks.at(end.offset(0, dy, dz)));
            require(road, terrain, "no north road behind its final row toward town");
        }
        for (int dz = -8; dz < 0; dz++) for (int dy = -4; dy <= 4; dy++) {
            require(!roadSurface(blocks.at(end.offset(0, dy, dz))), terrain, "pavement extended north beyond its actual end");
        }
    }

    private static boolean roadSurface(BlockState state) {
        return state.is(Blocks.POLISHED_ANDESITE) || state.is(Blocks.STONE_BRICK_SLAB)
                || state.is(Blocks.POLISHED_DEEPSLATE) || state.is(Blocks.SMOOTH_STONE)
                || state.is(Blocks.CHISELED_STONE_BRICKS) || state.is(Blocks.SPRUCE_PLANKS) || state.is(Blocks.SPRUCE_SLAB);
    }

    private static void checkChapterSites(Map<String, BlockPos> posts, TerrainSnapshot blocks, String terrain) {
        for (var beat : TownChapterRules.Beat.values()) {
            if (beat != TownChapterRules.Beat.DONE) require(posts.get(beat.speaker) != null, terrain, "missing story role " + beat.speaker);
        }
        for (var project : TownChapterRules.Project.values()) {
            var plot = TownWorksPlot.find(posts, project);
            require(plot != null, terrain, "no reserved plot for " + project);
            blocks.placeAround(plot.entry(), 22);
            for (var cell : plot.cells()) require(cell.matches(blocks.at(cell.pos()), TownChapterRules.Phase.OPEN),
                    terrain, project + " generation mismatched at " + cell.pos() + " expected " + cell.open() + " but was " + blocks.at(cell.pos()));
            for (var foot : List.of(plot.desk(), plot.workSpot(), plot.secondWorkSpot(), plot.restSpot())) {
                require(blocks.open(foot) && !blocks.at(foot.below()).isAir(), terrain, "blocked work spot: " + foot);
            }
            for (int x = -1; x <= 1; x++) {
                require(blocks.open(plot.at(x, 1, 0)), terrain, "blocked town works approach");
                for (int z = 4; z <= 10; z++) if (project == TownChapterRules.Project.BRIDGE) {
                    var deck = plot.at(x, 0, z);
                    for (var cell : plot.cells()) if (cell.pos().equals(deck)) {
                        require(!cell.done().isAir(), terrain, "bridge has a hole at " + deck);
                    }
                }
            }
            var cells = plot.cells();
            require(!TownWorksPlot.matches(cells, at -> at.equals(cells.getFirst().pos())
                            ? Blocks.DIAMOND_BLOCK.defaultBlockState() : blocks.at(at),
                    TownChapterRules.Phase.OPEN, TownChapterRules.Phase.DONE), terrain, "player edit did not stop works");
            require(TownWorksPlot.matches(cells, at -> cells.stream().filter(c -> c.pos().equals(at)).findFirst().orElseThrow().done(),
                    TownChapterRules.Phase.BUILDING, TownChapterRules.Phase.DONE), terrain, "world save replay did not accept the completed cells");
        }
        // A non-air block beneath the authored post is not enough: a carpet has no sturdy top.
        // Spawn and routine points in the smithy must stand on the actual floor, not above its rug.
        for (String key : List.of("blacksmith", "routine:blacksmith:work", "routine:blacksmith:rest")) {
            var foot = posts.get(key);
            require(foot != null, terrain, "missing smithy station " + key);
            blocks.placeAround(foot, 2);
            BlockPos support = foot.below();
            require(blocks.open(foot) && blocks.at(support).isFaceSturdy(
                            net.minecraft.world.level.EmptyBlockGetter.INSTANCE, support, Direction.UP),
                    terrain, key + " must have two clear blocks over a sturdy floor at " + foot + ": " + blocks.at(support));
        }
        for (var entry : posts.entrySet()) {
            if (!entry.getKey().startsWith("routine:")) continue;
            var pos = entry.getValue();
            blocks.placeAround(pos, 2);
            require(blocks.open(pos) && !blocks.at(pos.below()).isAir(), terrain, "routine " + entry.getKey() + " has no walkable pad at " + pos);
        }
        System.out.println("Chapter works and routine posts: " + terrain + ", " + posts.keySet().stream().filter(k -> k.startsWith("routine:")).count() + " secondary posts");
    }

    private static final class TerrainSnapshot {
        private static final int MIN_Y = -64;
        private static final int HEIGHT = 384;
        private final TownGenerationPlan plan;
        private final StructureTemplateManager templates;
        private final MarketTownHeightGrid grid;
        private final Map<Long, BlockState> changes = new HashMap<>();
        private final Set<ChunkPos> visited = new HashSet<>();
        private final ProtoChunk terrainCeiling;
        private final WorldGenLevel world;

        TerrainSnapshot(TownGenerationPlan plan, StructureTemplateManager templates, MarketTownHeightGrid grid) {
            this.plan = plan;
            this.templates = templates;
            this.grid = grid;
            var biome = new Biome.BiomeBuilder().temperature(0.8F).downfall(0.4F)
                    .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x3f76e4).build())
                    .mobSpawnSettings(MobSpawnSettings.EMPTY).generationSettings(BiomeGenerationSettings.EMPTY).build();
            var factory = new PalettedContainerFactory(Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY),
                    Blocks.AIR.defaultBlockState(), null, Strategy.createForBiomes(new IdMapper<>()), Holder.direct(biome), null);
            terrainCeiling = new ProtoChunk(new ChunkPos(0, 0), UpgradeData.EMPTY,
                    LevelHeightAccessor.create(MIN_Y, HEIGHT), factory, null);
            terrainCeiling.setBlockState(new BlockPos(0, 175, 0), Blocks.OAK_LOG.defaultBlockState(), 2);
            world = (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(),
                    new Class<?>[]{WorldGenLevel.class}, this::invoke);
        }

        private Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            return switch (method.getName()) {
                case "getMinY" -> MIN_Y;
                case "isClientSide" -> false;
                case "getHeight" -> args == null ? HEIGHT : surface((Integer) args[1], (Integer) args[2]);
                case "getChunk" -> terrainCeiling;
                case "getBlockState" -> at((BlockPos) args[0]);
                case "getFluidState" -> at((BlockPos) args[0]).getFluidState();
                case "setBlock" -> {
                    changes.put(((BlockPos) args[0]).asLong(), (BlockState) args[1]);
                    yield true;
                }
                case "getBlockEntity" -> null;
                case "scheduleTick" -> null;
                default -> {
                    if (method.isDefault()) yield InvocationHandler.invokeDefault(proxy, method, args);
                    throw new UnsupportedOperationException(method.toString());
                }
            };
        }

        private int surface(int x, int z) {
            for (int y = 200; y >= MIN_Y; --y) {
                if (!at(new BlockPos(x, y, z)).isAir()) return y + 1;
            }
            return MIN_Y;
        }

        private BlockState at(BlockPos at) {
            var updated = changes.get(at.asLong());
            if (updated != null) return updated;
            int surface = grid.surfaceY(at.getX(), at.getZ());
            int depth = grid.waterDepth(at.getX(), at.getZ());
            if (at.getY() > surface) return Blocks.AIR.defaultBlockState();
            if (at.getY() > surface - depth) return Blocks.WATER.defaultBlockState();
            if (at.getY() == surface - depth) return (depth == 0 ? Blocks.GRASS_BLOCK : Blocks.GRAVEL).defaultBlockState();
            return Blocks.STONE.defaultBlockState();
        }

        private boolean open(BlockPos foot) {
            return at(foot).isAir() && at(foot.above()).isAir();
        }

        private boolean roofAbove(BlockPos foot) {
            for (int dy = 3; dy <= 15; dy++) {
                var state = at(foot.above(dy));
                if (!state.isAir() && state.getFluidState().isEmpty()) return true;
            }
            return false;
        }

        private void placeAround(BlockPos center, int radius) {
            for (int x = (center.getX() - radius) >> 4; x <= (center.getX() + radius) >> 4; x++) {
                for (int z = (center.getZ() - radius) >> 4; z <= (center.getZ() + radius) >> 4; z++) {
                    var chunk = new ChunkPos(x, z);
                    if (!visited.add(chunk)) continue;
                    plan.placeChunk(world, chunk, new BoundingBox(x * 16, MIN_Y, z * 16,
                            x * 16 + 15, MIN_Y + HEIGHT - 1, z * 16 + 15), templates);
                }
            }
        }
    }

    private static void require(boolean pass, String terrain, String reason) {
        if (!pass) throw new AssertionError(terrain + ": " + reason);
    }
}
