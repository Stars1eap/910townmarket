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

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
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
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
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
        if (args.length > 1 || (args.length == 1 && !(List.of("civic_bowl", "reported_seed").contains(args[0]) || List.of("flat", "rolling", "bay", "two_rivers").contains(args[0].replaceFirst("^(city|settled|streets|earthworks)_", ""))))) {
            throw new IllegalArgumentException("Expected no argument (shared checks) or one terrain: flat, rolling, bay, two_rivers, civic_bowl");
        }
        Path directory = Files.createTempDirectory("910-repair-generation-");
        var location = new PackLocationInfo("town-repair-test", Component.literal("910 test"), PackSource.DEFAULT, Optional.empty());
        try (var storage = LevelStorageSource.createDefault(directory).createAccess("isolated");
             var resources = new MultiPackResourceManager(PackType.SERVER_DATA,
                     List.of(new PathPackResources(location, Path.of("src/main/resources"))))) {
            var templates = new StructureTemplateManager(resources, storage, DataFixers.getDataFixer(), BuiltInRegistries.BLOCK);
            if (args.length == 0) {
                checkEmblemTiles();
                checkAdaptiveExtent();
                checkLayoutPersistence(directory);
                checkCivicMaintenance(directory);
                checkAdaptiveTiling();
                checkBlueprintAudit(templates);
                checkCivicBends();
                checkConstructionFluids();
            } else if (args[0].equals("reported_seed")) {
                checkReportedSeed(templates);
            } else if (args[0].equals("civic_bowl")) {
                checkCivicBowl(templates);
            } else {
                checkTown(templates, args[0].replaceFirst("^(city|settled|streets|earthworks)_", ""),
                        args[0].contains("_") && !args[0].equals("two_rivers"), args[0].startsWith("settled_"),
                        args[0].startsWith("streets_"), args[0].startsWith("earthworks_"));
            }
        } finally {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static void checkConstructionFluids() {
        var grade = new BlockPos(16, 66, -1);
        var cells = new HashMap<BlockPos, BlockState>();
        cells.put(grade.below(7), Blocks.LAVA.defaultBlockState());
        cells.put(grade.below(3), Blocks.WATER.defaultBlockState());
        cells.put(grade.above(), Blocks.LAVA.defaultBlockState());
        cells.put(grade.above(2), Blocks.WATER.defaultBlockState());
        cells.put(grade.below(25), Blocks.LAVA.defaultBlockState());
        cells.put(grade.below(2).west(), Blocks.LAVA.defaultBlockState());
        cells.put(grade.below(2).east(), Blocks.WATER.defaultBlockState());
        var bounds = new BoundingBox(16, -64, -16, 31, 319, -1);
        TownConstructionFluids.prepare(bounds, grade.getX(), grade.getZ(), grade.getY(), true,
                pos -> cells.getOrDefault(pos, Blocks.STONE.defaultBlockState()),
                (pos, state) -> cells.put(pos.immutable(), state));
        require(cells.get(grade.below(7)).is(Blocks.STONE), "earthworks", "lava under footing survived");
        require(cells.get(grade.below(3)).is(Blocks.STONE), "earthworks", "water under dry footing survived");
        require(cells.get(grade.above()).isAir() && cells.get(grade.above(2)).isAir(), "earthworks", "fluids in headroom survived");
        require(cells.get(grade.below(25)).is(Blocks.LAVA), "earthworks", "deep cave changed");
        require(cells.get(grade.below(2).west()).is(Blocks.LAVA), "earthworks", "neighbour chunk written");
        require(cells.get(grade.below(2).east()).is(Blocks.WATER), "earthworks", "unplanned water changed");
        TownConstructionFluids.prepare(bounds, 17, -1, 66, false,
                pos -> cells.getOrDefault(pos, Blocks.STONE.defaultBlockState()),
                (pos, state) -> cells.put(pos.immutable(), state));
        require(cells.get(grade.below(2).east()).is(Blocks.WATER), "earthworks", "protected river water changed");
    }

    private static void checkCivicBends() {
        int edge = TownLandform.CIVIC_COURT_EDGE, reach = TownLandform.CIVIC_COURT_REACH;
        for (int sign : new int[]{-1, 1}) {
            require(TownLandform.civicTrackOffset(0, sign * reach, true) == 0, "curved court", "north/south access moved");
            require(TownLandform.civicTrackOffset(sign * edge, 0, true) == 0, "curved court", "east/west access moved");
            require(TownLandform.civicTrackOffset(sign * edge, sign * reach, true) == 0, "curved court", "corner disconnected");
            require(TownLandform.civicTrackOffset(sign * 48, sign * reach, true) > 0, "curved court", "old straight edge still paved at its midpoint");
            require(TownLandform.civicTrackOffset(sign * 48, sign * (reach + 5), true) == 0, "curved court", "no outer arc");
            require(TownLandform.civicTrackOffset(sign * 48, sign * reach, false) == 0, "curved court", "legacy route changed");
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
        var oldEarthworks = root.resolve("layout-25");
        var oldMarker = oldEarthworks.resolve("data/townmarket910/compact-town-layout");
        Files.createDirectories(oldMarker.getParent());
        Files.writeString(oldMarker, "25\n" + flat.origin().getX() + " " + flat.origin().getY() + " "
                + flat.origin().getZ() + "\n" + flat.extent() + "\n");
        require(MarketTownPlacement.readLayout(oldEarthworks).equals(new MarketTownPlacement.Layout("25", flat.origin(), flat.extent())),
                "layout", "an existing earthworks town must keep layout 25");
        MarketTownPlacement.writeAdaptiveLayout(a, flat);
        require(MarketTownPlacement.readLayout(b) == null, "layout", "a new world picked up another world's layout");
        MarketTownPlacement.writeAdaptiveLayout(b, coast);
        require(MarketTownPlacement.readLayout(a).equals(new MarketTownPlacement.Layout("26", flat.origin(), flat.extent())),
                "layout", "the reloaded flat world changed site or size");
        require(MarketTownPlacement.readLayout(b).equals(new MarketTownPlacement.Layout("26", coast.origin(), coast.extent())),
                "layout", "the coastal size did not survive independently");
        var previousR10 = root.resolve("layout-19");
        AtomicFiles.writeString(previousR10.resolve("data/townmarket910/compact-town-layout"), "19\n5171 72 -225\n992\n", false);
        require(MarketTownPlacement.readLayout(previousR10).equals(new MarketTownPlacement.Layout("19", flat.origin(), flat.extent())),
                "layout", "the previous r10 layout must not be upgraded implicitly");
        var preview = root.resolve("layout-six-rings");
        AtomicFiles.writeString(preview.resolve("data/townmarket910/compact-town-layout"), "14\n5171 72 -225\n992\n", false);
        require(MarketTownPlacement.readLayout(preview).equals(new MarketTownPlacement.Layout("14", flat.origin(), flat.extent())),
                "layout", "existing six-ring worlds must keep their original layout");
        Path chapterTwo = root.resolve("layout-11/data/townmarket910/compact-town-layout");
        AtomicFiles.writeString(chapterTwo, "11\n5171 72 -225\n992\n", false);
        require(MarketTownPlacement.readLayout(root.resolve("layout-11"))
                        .equals(new MarketTownPlacement.Layout("11", flat.origin(), flat.extent())),
                "layout", "original chapter two towns must keep their layout");
        var r7 = root.resolve("layout-r7");
        AtomicFiles.writeString(r7.resolve("data/townmarket910/compact-town-layout"), "18\n5171 72 -225\n992\n", false);
        require(MarketTownPlacement.readLayout(r7).equals(new MarketTownPlacement.Layout("18", flat.origin(), flat.extent())),
                "layout", "existing r7 worlds must keep their original layout");
        var r6 = root.resolve("layout-r6");
        AtomicFiles.writeString(r6.resolve("data/townmarket910/compact-town-layout"), "17\n5171 72 -225\n992\n", false);
        require(MarketTownPlacement.readLayout(r6).equals(new MarketTownPlacement.Layout("17", flat.origin(), flat.extent())),
                "layout", "existing r6 worlds must keep their original layout");
        var r5 = root.resolve("layout-r5");
        AtomicFiles.writeString(r5.resolve("data/townmarket910/compact-town-layout"), "16\n5171 72 -225\n992\n", false);
        require(MarketTownPlacement.readLayout(r5).equals(new MarketTownPlacement.Layout("16", flat.origin(), flat.extent())),
                "layout", "existing r5 worlds must keep their original layout");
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
        // This standalone test does not start a datapack reload. Install the tags
        // which the vanilla FenceBlock and natural-vegetation logic consume.
        BuiltInRegistries.BLOCK.prepareTagReload(new net.minecraft.tags.TagLoader.LoadResult<>(Registries.BLOCK, Map.of(
                net.minecraft.tags.BlockTags.FENCES, List.of(Blocks.SPRUCE_FENCE.builtInRegistryHolder()),
                net.minecraft.tags.BlockTags.WOODEN_FENCES, List.of(Blocks.SPRUCE_FENCE.builtInRegistryHolder()),
                net.minecraft.tags.BlockTags.LOGS, List.of(Blocks.OAK_LOG.builtInRegistryHolder())
        ))).apply();
    }

    private static void checkCivicMaintenance(Path directory) throws Exception {
        require(TownLandform.relaxedSurface(65, 75, 2, 1) == 75, "civic", "an adjoining road moved");
        require(TownLandform.relaxedSurface(65, 75, 9, 1) == 67, "civic", "exposed fill was not relaxed");
        require(TownLandform.relaxedSurface(82, 75, 9, 1) == 82, "civic", "a depression was not relaxed");
        require(VillageMarketCommands.travelRumor(-4000, -4000).contains("西北"), "civic", "wrong trail direction");
        require(VillageMarketCommands.travelRumor(10, 10).contains("边境站"), "civic", "no arrival hint");
        var origin = new BlockPos(10000, 72, 10000);
        var col = new TownGenerationPlan.CivicColumn(10000, 10000, 63, 72, 68);
        var chunk = ChunkPos.containing(origin);
        var grass = Blocks.GRASS_BLOCK.defaultBlockState();
        var dirt = Blocks.DIRT.defaultBlockState();
        var stone = Blocks.STONE.defaultBlockState();
        var air = Blocks.AIR.defaultBlockState();
        java.util.function.Function<BlockPos, BlockState> original = pos -> pos.getY() > 72 ? air
                : pos.getY() == 72 ? grass : pos.getY() >= 69 ? dirt : stone;
        var edits = CivicSurfacePatch.plan(col, original);
        require(edits.size() == 5, "civic", "expected five explicit edits");
        require(TownTerrainMaintenance.matchesPlan(edits, List.of(col), original), "civic", "journal cannot be replayed against original terrain");
        require(!TownTerrainMaintenance.matchesPlan(edits, List.of(col), pos -> pos.getY() == 73 ? Blocks.CHEST.defaultBlockState() : original.apply(pos)),
                "civic", "saved journal ignored newly blocked headroom");
        require(!TownTerrainMaintenance.matchesPlan(edits, List.of(col), pos -> pos.getY() == 67 ? air : original.apply(pos)),
                "civic", "saved journal ignored removed support");
        require(CivicSurfacePatch.plan(col, pos -> pos.getY() == 73 ? Blocks.CHEST.defaultBlockState() : original.apply(pos)).isEmpty(),
                "civic", "an occupied column must not be migrated");
        require(CivicSurfacePatch.plan(col, pos -> pos.getY() == 70 ? Blocks.COBBLESTONE.defaultBlockState() : original.apply(pos)).isEmpty(),
                "civic", "player-modified soil must not be migrated");
        var file = TownTerrainMaintenance.journalFile(directory.resolve("a"), origin, chunk);
        TownTerrainMaintenance.write(file, 42, origin, edits);
        var fromDisk = TownTerrainMaintenance.read(file, 42, origin, chunk, -64, 320);
        require(edits.equals(fromDisk) && TownTerrainMaintenance.token(42, origin, edits)
                .equals(TownTerrainMaintenance.token(42, origin, fromDisk)), "civic", "rollback journal changed state or token");
        var other = TownTerrainMaintenance.journalFile(directory.resolve("b"), origin, chunk);
        require(!Files.exists(other), "civic", "different saves shared a journal");
        try {
            TownTerrainMaintenance.read(file, 43, origin, chunk, -64, 320);
            throw new AssertionError("accepted a foreign world journal");
        } catch (java.io.IOException expected) { }
        try {
            TownTerrainMaintenance.read(file, 42, origin, new ChunkPos(chunk.x() + 1, chunk.z()), -64, 320);
            throw new AssertionError("accepted a foreign chunk journal");
        } catch (java.io.IOException expected) { }
        System.out.println("Civic surface, conflict rejection, rollback journal and world isolation checked");
    }

    private static void checkReportedSeed(StructureTemplateManager templates) throws ReflectiveOperationException {
        long seed = 8755151075136685978L;
        var lookup = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
        TownLandscapeSiteTest.bindBiomeTags(lookup);
        var overworld = net.minecraft.world.level.levelgen.presets.WorldPresets.getNormalOverworld(lookup);
        var generator = (net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator) overworld.generator();
        var state = net.minecraft.world.level.levelgen.RandomState.create(lookup.lookupOrThrow(Registries.NOISE), seed,
                generator.generatorSettings().value());
        var type = overworld.type().value();
        var height = LevelHeightAccessor.create(type.minY(), type.height());
        var site = MarketOutpostStructure.selectLandscapeSite(generator, state, height, seed);
        require(site != null, "reported seed", "no candidate with land for both villages");
        System.out.println("Reported seed site: " + site);
        var grid = MarketOutpostStructure.sampleOpenCity(generator, state, height, site.origin(), site.extent()).withNeighborhoodInfill();
        var plan = TownGenerationPlan.get(templates, seed, grid);
        var paths = plan.npcRoutes().entrySet().stream().filter(e -> e.getKey().startsWith("neighborhood_")
                || e.getKey().startsWith("shore_")).sorted(Map.Entry.comparingByKey()).toList();
        System.out.println("Reported seed additions: " + paths.stream().collect(java.util.stream.Collectors.groupingBy(
                e -> e.getKey().split(":")[0] + ":" + e.getKey().split(":")[1], java.util.TreeMap::new,
                java.util.stream.Collectors.counting())));
        int[] counts = neighborhoodHomes(plan, grid);
        System.out.println("Reported seed homes east bank/south interior: " + Arrays.toString(counts));
        checkVillageMix(plan, grid, "reported seed");
        require(paths.stream().filter(e -> e.getKey().startsWith("neighborhood_bridge:1:")).count() >= 2,
                "reported seed", "east bank needs two ways back to town");
        require(paths.stream().anyMatch(e -> e.getKey().startsWith("neighborhood_loop:1:")
                        && e.getValue().stream().anyMatch(p -> p.getZ() - grid.origin().getZ() >= 150)),
                "reported seed", "southern east bank has no through lane");
        var blocks = new TerrainSnapshot(plan, templates, grid);
        for (var route : paths) {
            var path = route.getValue();
            var columns = new HashSet<BlockPos>();
            int previousGrade = 0;
            for (int i = 0; i < path.size(); i++) {
                var foot = path.get(i);
                var label = "reported seed / " + route.getKey();
                require(columns.add(foot.atY(0)), label, "street overlaps itself: " + foot);
                blocks.placeAround(foot, 1);
                int grade = walkLevel(blocks, foot, label);
                if (i > 0) require(foot.atY(0).distManhattan(path.get(i - 1).atY(0)) == 1
                        && Math.abs(grade - previousGrade) <= 1, label, "broken street grade at " + foot);
                previousGrade = grade;
            }
        }
        require(counts[0] >= 24 && counts[1] >= 33, "reported seed", "river and south blocks remain sparse");
    }

    private static int[] neighborhoodHomes(TownGenerationPlan plan, MarketTownHeightGrid grid) {
        int[] counts = new int[2];
        for (var id : TownBlueprintCatalog.IDS) {
            if (!TownBlueprintCatalog.residence(id)) continue;
            for (var lot : plan.placementsOf(id)) {
                int x = lot.origin().getX() - grid.origin().getX();
                int z = lot.origin().getZ() - grid.origin().getZ();
                if (TownMarketTownBuilder.townRing(grid, x, z) > 3) continue;
                if (x >= 95 && x <= 280 && z >= -115 && z <= 165) counts[0]++;
                if (Math.abs(x) <= 240 && z >= 105 && z <= 295) counts[1]++;
            }
        }
        return counts;
    }

    private static void checkVillageMix(TownGenerationPlan plan, MarketTownHeightGrid grid, String label) {
        var counts = new int[2][3];
        for (var id : TownBlueprintCatalog.IDS) {
            String name = TownBlueprintCatalog.name(id);
            int category = TownBlueprintCatalog.residence(id) ? 0
                    : List.of("bandel_tavern", "tea_house", "inn", "medieval_bakery").contains(name) ? 1
                    : name.equals("jungle_pavilion") ? 2 : -1;
            if (category < 0) continue;
            for (var lot : plan.placementsOf(id)) {
                int z = lot.origin().getZ() - grid.origin().getZ();
                int x = lot.origin().getX() - grid.origin().getX();
                int gate = TownMarketTownBuilder.landscapeGate(grid, z < 0);
                if (TownMarketTownBuilder.inRuralBelt(grid, x, x, z, z)) counts[gate < 0 ? 0 : 1][category]++;
            }
        }
        var routes = plan.npcRoutes();
        if (routes.containsKey("village_rest:north")) counts[0][2]++;
        if (routes.containsKey("village_rest:south")) counts[1][2]++;
        System.out.printf("%s village homes/services/decor north=%s south=%s%n", label,
                Arrays.toString(counts[0]), Arrays.toString(counts[1]));
        for (int side = 0; side < 2; side++) {
            String section = side == 0 ? "north" : "south";
            require(counts[side][0] >= 12 && counts[side][1] >= 1 && counts[side][2] >= 1,
                    label, "missing connected village content on " + section);
            var lanes = routes.entrySet().stream().filter(entry -> entry.getKey().startsWith("village_street:" + section + ":")).toList();
            require(lanes.size() >= 2, label, "not enough side streets on " + section);
            for (var lane : lanes) {
                var steps = lane.getValue();
                for (int i = 1; i < steps.size(); i++) {
                    var previous = steps.get(i - 1);
                    var next = steps.get(i);
                    require(Math.abs(previous.getX() - next.getX()) + Math.abs(previous.getZ() - next.getZ()) == 1
                                    && Math.abs(previous.getY() - next.getY()) <= 1,
                            label, "non-walkable segment in " + lane.getKey());
                }
            }
        }
    }

    private static void checkCivicBowl(StructureTemplateManager templates) {
        String label = "civic bowl at high elevation";
        int extent = MarketOutpostStructure.adaptiveExtent(100, 0, 0);
        int step = MarketTownHeightGrid.STEP, size = extent * 2 / step + 1;
        int[] heights = new int[size * size];
        for (int i = 0; i < heights.length; i++) {
            int x = i % size * step - extent, z = i / size * step - extent;
            int distance = Math.max(0, Math.max(Math.abs(x) - 62, Math.abs(z - 16) - 58));
            heights[i] = 140 + Math.min(16, distance / 2);
        }
        var origin = new BlockPos(10000, 140, 10000);
        var original = new MarketTownHeightGrid(origin, step, size, heights, heights, extent, null,
                true, true, true, true, true, true, true, true, true, true, true, true);
        var bench = TownLandform.civicBench(original::surfaceY, origin.getX(), origin.getZ(), 63, 220);
        require(bench != null && bench.floor() >= 146 && bench.floor() <= 156, label, "wrong surveyed civic grade: " + bench);
        var world = origin.atY(bench.floor());
        var grid = new MarketTownHeightGrid(world, step, size, heights, heights, extent, null,
                true, true, true, true, true, true, true, true, true, true, true, true).withOpenCity(null).withStreetNetwork();
        var plan = TownGenerationPlan.get(templates, 2934123L, grid);
        var blocks = new TerrainSnapshot(plan, templates, grid);
        checkCrossMarket(grid, blocks, label);
        checkCivicWings(templates, grid, blocks, label);
        System.out.printf("%s: plaza Y=%d, surround Y=156; four paved arms and mirrored entrances checked%n", label, bench.floor());
    }

    private static void checkTown(StructureTemplateManager templates, String terrain, boolean city, boolean settled, boolean streets, boolean earthworks) {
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
        if (city) {
            var profile = fixture.withOpenCity(null);
            if (harbor != null) {
                int gate = TownMarketTownBuilder.findWaterGate(profile, harbor.x(), harbor.z(), harbor.waterY(), harbor.seaward());
                require(gate > 0, terrain, "enlarged wall has no water crossing");
                harbor = new MarketTownHeightGrid.Harbor(harbor.x(), harbor.z(), harbor.waterY(), harbor.seaward(), gate);
            }
            var cityGrid = profile.withOpenCity(harbor).withStreetNetwork();
            var oldGrid = fixture.withLargeCity();
            require(TownMarketTownBuilder.landscapeGate(cityGrid, false)
                    >= TownMarketTownBuilder.landscapeGate(oldGrid, false) + 50, terrain, "walls did not move out");
            if (settled) {
                cityGrid = cityGrid.withSettledCity();
                checkVillageMix(TownGenerationPlan.get(templates, 2934123L, cityGrid), cityGrid, "settled " + terrain);
            }
            if (streets) cityGrid = cityGrid.withNeighborhoodInfill();
            if (earthworks) {
                cityGrid = cityGrid.withFinishedEarthworks(true);
                var plan = TownGenerationPlan.get(templates, 2934123L, cityGrid);
                for (String name : List.of("town_hall", "civic_exchange")) {
                    require(plan.placementsOf(importedId(name)).size() == 4, terrain,
                            "curving the perimeter displaced a mirrored wing of " + name);
                }
                var blocks = new TerrainSnapshot(plan, templates, cityGrid);
                checkCivicWings(templates, cityGrid, blocks, terrain);
                checkCrossMarket(cityGrid, blocks, terrain);
                checkCurvedMarketPerimeter(cityGrid, blocks, terrain);
                checkInfillLoops(plan, blocks, cityGrid, terrain);
                checkWorkingHouseholds(plan, blocks, cityGrid, terrain);
            } else {
                checkCity(templates, cityGrid, terrain);
            }
            return;
        }
        var plan = TownGenerationPlan.get(templates, 1048912L + terrain.hashCode(), fixture.withCivicTerrain());
        int columns = 0;
        for (int dz = -9; dz <= 9; dz++) for (int dx = -9; dx <= 9; dx++) {
            var c = ChunkPos.containing(origin);
            columns += plan.civicColumns(new ChunkPos(c.x() + dx, c.z() + dz)).size();
        }
        require(columns > 0, terrain, "no exposed civic terrain qualified for relaxation");
        System.out.println("Civic terrain candidates: " + terrain + " " + columns);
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
        checkGateTown(templates, fixture.withRuralSettlements(), terrain);
        checkGateTown(templates, fixture.withTerraceStreets(), terrain);
        checkGateTown(templates, fixture.withLivedInTown(), terrain);
        checkGateTown(templates, fixture.withCivicCrossroads(), terrain);
        checkGateTown(templates, fixture.withGateTown(), terrain);
        checkSixRings(templates, fixture.withSixRings(), terrain);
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
            require(blocks.changes.long2ObjectEntrySet().stream().anyMatch(e -> e.getValue().is(BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("red_concrete")))
                            && BlockPos.of(e.getLongKey()).distSqr(ship) < 420), terrain,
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
            require((roadSurface(blocks.at(floor)) || blocks.at(floor).is(Blocks.STONE_BRICKS)) && clearMarketLane(blocks, floor.above()) && clearMarketLane(blocks, floor.above(2)), terrain, "unsafe trailhead width at " + floor);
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

    private static void checkCity(StructureTemplateManager templates, MarketTownHeightGrid grid, String terrain) {
        var plan = TownGenerationPlan.get(templates, 2934123L, grid);
        var world = grid.origin();
        var lanes = plan.npcRoutes().entrySet().stream().filter(e -> e.getKey().startsWith("terrace_lane:")).toList();
        int outer = Math.abs(TownMarketTownBuilder.landscapeGate(grid, false)) * 3 / 5;
        var outerStreets = lanes.stream().map(java.util.Map.Entry::getValue)
                .filter(path -> path.stream().allMatch(p -> Math.abs(p.getX() - world.getX()) >= outer))
                .flatMap(List::stream).toList();
        for (int side : new int[]{-1, 1}) {
            long total = lanes.stream().filter(e -> side * (e.getValue().getFirst().getX() - world.getX()) > 0).count();
            long deep = lanes.stream().filter(e -> e.getValue().stream().allMatch(p -> side * (p.getX() - world.getX()) >= outer)).count();
            System.out.printf("street network %s side %d: %d links, %d outer%n", terrain, side, total, deep);
            if (grid.streetNetwork()) {
                require(total >= (terrain.equals("bay") ? 1 : 8), terrain, "too few links on side " + side);
                if (terrain.equals("flat")) require(deep >= 2, terrain, "missing outer connections on side " + side);
            }
        }
        var homes = List.of("cherry_farmhouse", "strawberry_cottage", "hearth_cottage", "barrel_cabin",
                "farm_cottage_1", "farm_cottage_2", "medieval_residential", "medieval_field_cottage", "sakura_cottage");
        var counts = new int[4];
        var outerHomes = new int[2];
        for (String name : homes) for (var lot : plan.placementsOf(importedId(name))) {
            int x = lot.origin().getX() - world.getX(), z = lot.origin().getZ() - world.getZ();
            if (TownMarketTownBuilder.terrainWallDistance(grid, x, z) >= 0) continue;
            counts[(x < 0 ? 0 : 2) + (z < 0 ? 0 : 1)]++;
            var outlet = TownBlueprintCatalog.outlet(name, grid.openCity());
            var door = lot.origin().offset(TownMarketTownBuilder.districtLocal(outlet.foot(), plan.size(lot.id()),
                    lot.rotation(), lot.mirror()));
            if (outerStreets.stream().anyMatch(p -> door.distManhattan(p.atY(door.getY())) <= 22)) outerHomes[x < 0 ? 0 : 1]++;
        }
        if (grid.streetNetwork() && terrain.equals("flat")) {
            require(outerHomes[0] >= 3 && outerHomes[1] >= 3, terrain,
                    "outer streets lack nearby housing: " + java.util.Arrays.toString(outerHomes));
        }
        var facilities = List.of("warehouse_forge", "bandel_tavern", "medieval_grand_warehouse", "medieval_bakery",
                "tea_house", "grand_medieval_tavern", "grand_guild_warehouse", "airship_station_tower");
        long services = facilities.stream().filter(name -> plan.placementsOf(importedId(name)).stream().anyMatch(lot ->
                TownMarketTownBuilder.terrainWallDistance(grid, lot.origin().getX() - world.getX(),
                        lot.origin().getZ() - world.getZ()) < 0)).count();
        long industries = plan.npcPosts().keySet().stream().filter(k -> k.startsWith("industry_yard:")).count();
        boolean airship = plan.placementsOf(importedId("airship_short_wing")).stream()
                .anyMatch(lot -> lot.origin().getY() >= world.getY() + 28);
        boolean cherry = !plan.placementsOf(importedId("cherry_park_tree")).isEmpty();
        System.out.printf("city %s: homes by quadrant %s; services %d; industry %d; skyship %s; cherry park %s%n",
                terrain, java.util.Arrays.toString(counts), services, industries, airship, cherry);
        var missing = new java.util.ArrayList<String>();
        try (var files = java.nio.file.Files.walk(java.nio.file.Path.of("src/main/resources/data/townmarket910/structure"))) {
            var root = java.nio.file.Path.of("src/main/resources/data/townmarket910/structure");
            files.filter(path -> path.toString().endsWith(".nbt")).sorted().forEach(path -> {
                String key = root.relativize(path).toString().replace('\\', '/').replace(".nbt", "");
                if (plan.placementsOf(net.minecraft.resources.Identifier.fromNamespaceAndPath("townmarket910", key)).isEmpty()) missing.add(key);
            });
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        require(missing.isEmpty(), terrain, "missing blueprints: " + missing);
        var ruralHomes = new int[2];
        for (String key : plan.npcPosts().keySet()) {
            if (key.startsWith("rural_home:north:")) ruralHomes[0]++;
            if (key.startsWith("rural_home:south:")) ruralHomes[1]++;
        }
        System.out.printf("city %s: rural homes north/south %s%n", terrain, java.util.Arrays.toString(ruralHomes));
        require(ruralHomes[0] >= 12 && ruralHomes[1] >= 12, terrain, "village flanks were not built out");
        for (var id : TownBlueprintCatalog.IDS) for (var lot : plan.placementsOf(id)) {
            var size = plan.size(id);
            boolean turned = lot.rotation() == Rotation.CLOCKWISE_90 || lot.rotation() == Rotation.COUNTERCLOCKWISE_90;
            int x1 = lot.origin().getX() - world.getX(), z1 = lot.origin().getZ() - world.getZ();
            int z2 = z1 + (turned ? size.getX() : size.getZ()) - 1;
            int x2 = x1 + (turned ? size.getZ() : size.getX()) - 1;
            if (Math.max(Math.abs(z1), Math.abs(z2)) <= 240) continue;
            int sideZ = Math.abs(z1) > Math.abs(z2) ? z1 : z2;
            int gateZ = TownMarketTownBuilder.landscapeGate(grid, sideZ < 0);
            int beyond = Math.abs(sideZ) - Math.abs(gateZ);
            require(beyond <= TownMarketTownBuilder.outerBorderDistance(grid), terrain,
                    "blueprint in the roads-only ring or beyond: " + id + " at " + x2 + "," + sideZ);
        }
        require(java.util.Arrays.stream(counts).min().orElse(0) >= 10, terrain, "a city quadrant has fewer than ten homes");
        require(services >= 6, terrain, "fewer than six distinct service blueprints inside the walls");
        require(industries >= 8, terrain, "fewer than eight connected production yards");
        require(airship && cherry, terrain, "missing airborne airship or authored cherry park");
        require(plan.placementsOf(importedId("town_hall")).size() == 4 && plan.placementsOf(importedId("civic_exchange")).size() == 4,
                terrain, "the mirrored market precinct was not kept");
        for (var id : TownBlueprintCatalog.IDS) {
            if (!TownBlueprintCatalog.residence(id)) continue;
            var outlet = TownBlueprintCatalog.outlet(TownBlueprintCatalog.name(id), grid.openCity());
            require(outlet != null, terrain, "unclassified residential entry: " + id);
            for (var placed : plan.placementsOf(id)) {
                var face = placed.rotation().rotate(placed.mirror().mirror(outlet.outward()));
                require(face.getAxis() == Direction.Axis.Z, terrain, "residential entry does not face north or south: " + id);
            }
        }
        var regions = TownRegionIndex.from(world, grid, java.util.Map.of(), null);
        int gate = TownMarketTownBuilder.landscapeGate(grid, false);
        require(regions.sample(0, world.getY(), gate, world.getY()) == TownRegion.SOUTH_GATE, terrain, "no south gate plaque");
        require(regions.sample(0, world.getY(), 0, world.getY()) == TownRegion.INNER_CIVIC, terrain, "no civic ring plaque");
        int cutoff = TownMarketTownBuilder.fieldReach(grid), border = TownMarketTownBuilder.outerBorderDistance(grid);
        for (int d : new int[]{cutoff - 10, cutoff + 10, border + 10, TownMarketTownBuilder.outerRoadDistance(grid, gate) + 2}) {
            int z = gate + d;
            int x = TownMarketTownBuilder.farmApproachX(grid, gate, z);
            var expected = d <= cutoff ? TownRegion.OUTER_FIELDS : d <= border ? TownRegion.OUTER_BORDER
                    : d <= TownMarketTownBuilder.outerRoadDistance(grid, gate) ? TownRegion.OUTER_ROAD : TownRegion.NONE;
            require(regions.sample(x, world.getY(), z, world.getY()) == expected, terrain, "wrong outer ring plaque: " + d);
        }
        if (grid.streetNetwork()) {
            var blocks = new TerrainSnapshot(plan, templates, grid);
            for (var lane : lanes) {
                var path = lane.getValue();
                require(path.stream().distinct().count() == path.size(), terrain, "street crosses itself: " + lane.getKey());
                int prev = 0;
                for (int i = 0; i < path.size(); i++) {
                    var foot = path.get(i);
                    blocks.placeAround(foot, 1);
                    int grade = walkLevel(blocks, foot, terrain);
                    if (i > 0) require(foot.distManhattan(path.get(i - 1).atY(foot.getY())) == 1
                            && Math.abs(grade - prev) <= 1, terrain, "broken street grade: " + lane.getKey() + " at " + foot);
                    prev = grade;
                }
            }
        }
        if (terrain.equals("flat")) {
            var blocks = new TerrainSnapshot(plan, templates, grid);
            checkCivicWings(templates, grid, blocks, terrain);
            checkGeneratedBlueprintOutlets(templates, plan, blocks, terrain);
            var azure = importedId("azure_house");
            var azureLot = plan.placementsOf(azure).getFirst();
            var outlet = TownBlueprintCatalog.outlet("azure_house", true);
            var door = azureLot.origin().offset(TownMarketTownBuilder.districtLocal(outlet.foot(), plan.size(azure),
                    azureLot.rotation(), azureLot.mirror()));
            blocks.placeAround(door, 17);
            var lower = blocks.at(door);
            var upper = blocks.at(door.above());
            require(lower.is(Blocks.SPRUCE_DOOR) && upper.is(Blocks.SPRUCE_DOOR)
                    && lower.getValue(net.minecraft.world.level.block.DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
                    && upper.getValue(net.minecraft.world.level.block.DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER,
                    terrain, "the Azure House door was not placed upright: " + lower + ", " + upper);
            require(blocks.at(door.below()).is(Blocks.TUFF_BRICKS) && !blocks.at(door.below(4)).isAir(), terrain,
                    "the Azure House front door is not supported by its foundation");
        }
    }

    private static net.minecraft.resources.Identifier importedId(String name) {
        return net.minecraft.resources.Identifier.fromNamespaceAndPath("townmarket910", "imported/" + name);
    }

    private static void checkGateTown(StructureTemplateManager templates, MarketTownHeightGrid grid, String terrain) {
        var plan = TownGenerationPlan.get(templates, 2934123L, grid);
        var origin = grid.origin();
        var posts = plan.npcPosts();
        var routes = plan.npcRoutes();
        var blocks = new TerrainSnapshot(plan, templates, grid);
        var tasks = TownMarketTownBuilder.populationTasks(origin, grid, posts, routes);
        boolean crossroads = grid.civicCrossroads();
        String layoutLabel = grid.ruralSettlements() ? "r8 " : grid.terraceStreets() ? "r7 " : grid.livedInTown() ? "r6 " : crossroads ? "r5 " : "r3 ";
        if (grid.livedInTown()) checkLivedInTown(grid, plan, blocks, tasks, terrain);
        if (grid.ruralSettlements()) checkRuralSettlements(grid, plan, blocks, terrain);
        checkChapterSites(posts, blocks, layoutLabel + terrain);
        if (crossroads) checkCrossMarket(grid, blocks, terrain);
        require(tasks.stream().filter(t -> MarketGuard.GATE_REGISTRAR.equals(t.role())).count() == 2
                        && tasks.stream().noneMatch(t -> MarketGuard.REGISTRAR.equals(t.role())), terrain,
                "must have two gate registrars and no border registrars: " + posts.keySet().stream().filter(k -> k.contains("registrar")).toList());
        for (boolean north : new boolean[]{true, false}) {
            String section = north ? "north" : "south";
            int gate = TownMarketTownBuilder.landscapeGate(grid, north);
            var post = posts.get("gate_registrar:" + section);
            int relativeZ = post.getZ() - origin.getZ();
            require(Math.abs(relativeZ - gate) >= 15 && Math.abs(relativeZ - gate) <= 23
                            && Integer.signum(relativeZ - gate) == Integer.signum(gate), terrain,
                    "registrar not on the outside of the correct gate: " + post);
            blocks.placeAround(post, 8);
            require(blocks.open(post) && blocks.at(post.below()).is(Blocks.POLISHED_ANDESITE), terrain,
                    "gate registrar has unsafe platform: " + post);
            for (int side : new int[]{-1, 1}) {
                if (grid.terraceStreets()) {
                    var inspection = posts.get("gate_guard:" + section + ":inspection:" + side);
                    require(inspection != null, terrain, "missing " + section + " inspection platform on flank " + side);
                    require(Math.abs(inspection.getX() - origin.getX()) >= 7, terrain, "inspection guard occupies the main street");
                    blocks.placeAround(inspection, 10);
                    for (int dx = 0; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                        var cell = inspection.offset(-dx * side, 0, dz);
                        boolean walkable = false;
                        for (int dy = -2; dy <= 2; dy++) {
                            var foot = cell.above(dy);
                            var tread = blocks.at(foot.below());
                            if (blocks.open(foot) && (tread.is(Blocks.POLISHED_ANDESITE) || tread.is(Blocks.STONE_BRICK_SLAB)))
                                walkable = true;
                        }
                        require(walkable, terrain, "inspection area is blocked or too narrow at " + cell);
                    }
                }
                require(posts.containsKey("gate_archer:" + section + ":" + side), terrain, "missing gate watchtower");
                require(posts.containsKey("checkpoint_archer:" + section + ":" + side), terrain, "missing ordinary roadside watchtower");
            }
            var gatePosition = origin.south(gate);
            blocks.placeAround(gatePosition, 20);
            int gateFloor = blocks.surface(origin.getX(), gatePosition.getZ());
            // Find the primary gate floor below the imported roof, then verify the full passable core.
            int lowest = grid.surfaceY(origin.getX(), gatePosition.getZ()) - 32;
            int highest = grid.surfaceY(origin.getX(), gatePosition.getZ()) + 32;
            int passage = Integer.MIN_VALUE;
            for (int y = lowest; y <= Math.min(highest, gateFloor); y++) {
                if (blocks.at(gatePosition.atY(y)).is(Blocks.POLISHED_ANDESITE)
                        && blocks.open(gatePosition.atY(y + 1))) { passage = y; break; }
            }
            require(passage != Integer.MIN_VALUE, terrain, "no main gate passage " + section);
            for (int x = -4; x <= 4; x++) for (int dz = -8; dz <= 8; dz++) {
                require(blocks.open(gatePosition.offset(x, 0, dz).atY(passage + 1)), terrain, "obstructed gate passage: " + x + "," + dz);
            }
            for (int side : new int[]{-1, 1}) {
                require(blocks.at(gatePosition.east(side * 5).atY(passage + 4)).is(Blocks.POLISHED_ANDESITE),
                        terrain, "recessed side jamb still open");
            }
        }
        require(posts.keySet().stream().filter(k -> k.startsWith("wall_archer:")).count() >= 24, terrain, "missing wall lookouts");
        if (crossroads) {
            checkCivicWings(templates, grid, blocks, terrain);
            checkGeneratedBlueprintOutlets(templates, plan, blocks, terrain);
        }
        else {
            checkCivicApron(templates, grid, blocks, terrain, 0, "town_hall", new BlockPos(7, 3, 14),
                    Rotation.COUNTERCLOCKWISE_90, Mirror.NONE);
            checkCivicApron(templates, grid, blocks, terrain, -44, "civic_exchange", new BlockPos(39, 1, 12),
                    Rotation.CLOCKWISE_90, Mirror.LEFT_RIGHT);
        }
        if (grid.harbor() != null) {
            var harbor = grid.harbor();
            var lane = origin.offset(harbor.x() + harbor.waterGate(), harbor.waterY() - origin.getY(), harbor.z());
            blocks.placeAround(lane, 15);
            for (int length = -9; length <= 9; length++) {
                var at = lane.relative(harbor.seaward(), length);
                require(blocks.at(at).is(Blocks.WATER) && blocks.at(at.below()).is(Blocks.WATER) && blocks.open(at.above()),
                        terrain, "r3 blocked the water gate at " + at);
            }
        }
        var gardeners = posts.entrySet().stream().filter(e -> e.getKey().startsWith("civic_garden:")).toList();
        require(!gardeners.isEmpty() && gardeners.size() <= (crossroads ? 16 : 8), terrain, "missing or excessive civic gardens: " + gardeners.size());
        for (var garden : gardeners) {
            blocks.placeAround(garden.getValue(), 3);
            require(blocks.at(garden.getValue().above()).is(Blocks.LANTERN), terrain, "garden was erased by terrain or a lot");
        }
        var patrols = tasks.stream().filter(t -> t.tag().startsWith("townmarket910_population_city_patrol_")).toList();
        require(patrols.size() >= 12 && patrols.size() <= 18 && patrols.stream().map(TownMarketTownBuilder.PopulationTask::pos).distinct().count() == patrols.size(),
                terrain, "unexpected extra patrol count or overlapping spawns: " + patrols.size());
        System.out.println(layoutLabel + terrain + ": " + patrols.size() / 3 + " additional patrol squads, " + gardeners.size() + " gardens");
        var captains = patrols.stream().filter(t -> t.role().endsWith(MarketGuard.CAPTAIN_SUFFIX)).toList();
        require(captains.size() * 3 == patrols.size(), terrain, "street patrols must have one captain per three guards");
        var memberCounts = new java.util.HashMap<String, Integer>();
        for (var t : patrols) {
            if (!captains.contains(t)) {
                var follower = MarketGuard.patrolFollower(t.role(), java.util.Set.of(t.tag()));
                require(follower != null, terrain, "generated patrol member lacks a squad identity: " + t.tag());
                var matches = captains.stream().filter(c -> follower.matchesCaptain(c.role(), java.util.Set.of(c.tag()))).toList();
                require(matches.size() == 1, terrain, "generated patrol member must have exactly one captain: " + t.tag());
                memberCounts.merge(matches.getFirst().tag(), 1, Integer::sum);
            }
            for (var pos : t.route()) {
                blocks.placeAround(pos, 1);
                require(blocks.open(pos) && !blocks.at(pos.below()).isAir() && blocks.at(pos.below()).getFluidState().isEmpty(),
                        terrain, "new street patrol has unsafe waypoint " + t.tag() + " " + pos);
            }
        }
        require(captains.stream().allMatch(c -> memberCounts.getOrDefault(c.tag(), 0) == 2),
                terrain, "each generated captain must have two followers");
    }

    private static void checkRuralSettlements(MarketTownHeightGrid grid, TownGenerationPlan plan,
                                               TerrainSnapshot blocks, String terrain) {
        var posts = plan.npcPosts();
        int northGate = TownMarketTownBuilder.landscapeGate(grid, true);
        int southGate = TownMarketTownBuilder.landscapeGate(grid, false);
        for (var post : posts.entrySet()) {
            String name = post.getKey();
            if (!(name.startsWith("gate_archer:") || name.startsWith("gate_guard:") || name.startsWith("gate_registrar:"))
                    || !name.contains(":north")) continue;
            var south = posts.get(name.replace(":north", ":south"));
            require(south != null && post.getValue().getX() == south.getX()
                            && post.getValue().getZ() - grid.origin().getZ() - northGate
                            == -(south.getZ() - grid.origin().getZ() - southGate), terrain,
                    "gate facility is not mirrored: " + name + " " + post.getValue() + " / " + south);
        }
        for (String side : List.of("north", "south")) {
            var homes = posts.keySet().stream().filter(k -> k.startsWith("rural_home:" + side + ":")).toList();
            System.out.println("r8 " + terrain + " " + side + " houses: " + homes.size());
            require(homes.size() >= 5, terrain, "not enough houses in the " + side + " village: " + homes);
        }
        for (String name : List.of("bandel_tavern", "tea_house", "jungle_pavilion")) {
            var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("townmarket910", "imported/" + name);
            var outside = plan.placementsOf(id).stream().filter(p -> {
                int z = p.origin().getZ() - grid.origin().getZ();
                return z < northGate - 10 || z > southGate + 10;
            }).toList();
            require(!outside.isEmpty(), terrain, "missing rural blueprint " + name);
        }
        var bakery = net.minecraft.resources.Identifier.fromNamespaceAndPath("townmarket910", "imported/medieval_bakery");
        for (var placement : plan.placementsOf(bakery)) {
            var stray = placement.origin().offset(TownMarketTownBuilder.districtLocal(
                    new BlockPos(13, 15, 20), new net.minecraft.core.Vec3i(14, 16, 21), placement.rotation(), placement.mirror()));
            blocks.placeAround(stray, 0);
            require(!BuiltInRegistries.BLOCK.getKey(blocks.at(stray).getBlock()).getPath().equals("lime_stained_glass"), terrain, "stray blueprint glass still floating: " + stray);
        }
    }

    private static void checkWorkingHouseholds(TownGenerationPlan plan, TerrainSnapshot blocks,
                                                MarketTownHeightGrid grid, String terrain) {
        var posts = plan.npcPosts();
        var tasks = TownMarketTownBuilder.populationTasks(grid.origin(), grid, posts, plan.npcRoutes());
        for (String gate : List.of("north", "south")) {
            for (String sector : List.of("gate", "avenue")) {
                String key = "service_patrol:" + sector + "_" + gate + ":";
                long count = plan.npcRoutes().keySet().stream().filter(route -> route.startsWith(key)).count();
                require(count == (sector.equals("gate") ? 4 : 2), terrain, key + " missing patrol circuits: " + count);
            }
        }
        var serviceRoutes = plan.npcRoutes().entrySet().stream()
                .filter(e -> e.getKey().startsWith("service_patrol:building_")).toList();
        require(serviceRoutes.size() >= 16, terrain, "too few building frontage patrols: " + serviceRoutes.size());
        for (var route : serviceRoutes) for (var post : route.getValue()) {
            blocks.placeAround(post, 1);
            require(blocks.open(post) && !blocks.at(post.below()).isAir(), terrain,
                    "unsafe patrol waypoint " + route.getKey() + " " + post);
        }
        System.out.println(terrain + " building patrols: " + serviceRoutes.stream().map(java.util.Map.Entry::getKey).sorted().toList());
        for (var entry : posts.entrySet()) {
            if (!entry.getKey().startsWith("market_counter:")) continue;
            var counter = entry.getValue();
            blocks.placeAround(counter, 1);
            require(blocks.open(counter) && !blocks.at(counter.below()).isAir(), terrain, "unsafe customer stop " + counter);
        }
        require(posts.keySet().stream().filter(k -> k.startsWith("market_counter:")).count() >= 4, terrain,
                "visitors have no counter destinations");
        var alley = tasks.stream().filter(t -> t.role().equals("alley_stall")).toList();
        require(alley.size() >= 2 && alley.size() <= 4, terrain, "missing or excessive alley stalls: " + alley.size());
        for (var seller : alley) {
            blocks.placeAround(seller.pos(), 1);
            require(blocks.open(seller.pos()) && !blocks.at(seller.pos().below()).isAir(), terrain,
                    "unsafe alley stall " + seller.pos());
        }
        require(tasks.stream().anyMatch(t -> t.tag().startsWith("townmarket910_population_market_visitor_")),
                terrain, "the market must retain visiting customers");
        var households = tasks.stream().filter(t -> t.tag().startsWith("townmarket910_household_")).toList();
        require(households.size() >= 20, terrain, "not enough residents assigned to actual houses: " + households.size());
        require(households.stream().anyMatch(t -> TownResident.isChildVariant(t.variant()))
                && households.stream().anyMatch(t -> TownResident.isElderVariant(t.variant()))
                && households.stream().anyMatch(t -> TownResident.isFemaleVariant(t.variant()))
                && households.stream().anyMatch(t -> !TownResident.isFemaleVariant(t.variant())), terrain, "missing age or appearance variety");
        require(tasks.stream().map(TownMarketTownBuilder.PopulationTask::tag).distinct().count() == tasks.size(),
                terrain, "population has duplicate identities");
        require(households.stream().anyMatch(t -> t.tag().contains("rural_home")), terrain, "no rural households");
        require(households.stream().anyMatch(t -> t.role().equals("crop_worker")), terrain, "no crop workers with homes");
        require(households.stream().anyMatch(t -> t.role().equals("herder") || t.role().equals("beekeeper")),
                terrain, "no livestock or apiary workers with homes");
        require(tasks.stream().anyMatch(t -> t.role().equals("innkeeper")), terrain, "missing staffed tavern");
        var beds = new java.util.HashSet<BlockPos>();
        for (var task : households) {
            var bed = task.route().getFirst();
            blocks.placeAround(bed, 1);
            var state = blocks.at(bed);
            require(beds.add(bed) && state.getBlock() instanceof net.minecraft.world.level.block.BedBlock
                    && state.getValue(net.minecraft.world.level.block.BedBlock.PART)
                            == net.minecraft.world.level.block.state.properties.BedPart.HEAD,
                    terrain, "duplicate or invalid bed assigned to " + task.tag() + " at " + bed);
            blocks.placeAround(task.pos(), 1);
            require(blocks.open(task.pos()) && !blocks.at(task.pos().below()).isAir(), terrain,
                    "unsafe resident post " + task.tag() + " at " + task.pos());
        }
    }

    private static void checkLivedInTown(MarketTownHeightGrid grid, TownGenerationPlan plan, TerrainSnapshot blocks,
                                        List<TownMarketTownBuilder.PopulationTask> tasks, String terrain) {
        require(tasks.stream().filter(t -> t.kind() == TownMarketTownBuilder.PopulationKind.VENDOR).count() == 1
                        && tasks.stream().allMatch(t -> t.kind() == TownMarketTownBuilder.PopulationKind.GUARD
                                    || t.kind() == TownMarketTownBuilder.PopulationKind.VENDOR), terrain,
                "only guards and Ajiu should spawn in the new layout");
        if (grid.terraceStreets()) {
            checkTerraceLinks(grid, plan, blocks, tasks, terrain);
            var sentries = tasks.stream().filter(t -> t.tag().contains("_market_watch_")).toList();
            require(sentries.size() == 4 && sentries.stream().map(TownMarketTownBuilder.PopulationTask::pos).distinct().count() == 4,
                    terrain, "market must have four separate watch posts");
            for (var sentry : sentries) {
                blocks.placeAround(sentry.pos(), 0);
                require(blocks.open(sentry.pos()) && !blocks.at(sentry.pos().below()).isAir(), terrain, "blocked market watch post");
            }
        }
        for (String section : List.of("north", "south")) {
            var sentries = tasks.stream().filter(t -> t.tag().startsWith("townmarket910_population_gate_guard_" + section)).toList();
            require(sentries.size() >= 6, terrain, "not enough dedicated " + section + " gate guards: " + sentries.size());
            require(sentries.stream().map(TownMarketTownBuilder.PopulationTask::pos).distinct().count() == sentries.size(), terrain,
                    "overlapping " + section + " gate guards");
            for (var guard : sentries) {
                blocks.placeAround(guard.pos(), 0);
                require(blocks.open(guard.pos()) && !blocks.at(guard.pos().below()).isAir()
                                && blocks.at(guard.pos().below()).getFluidState().isEmpty(), terrain,
                        "gate sentry lacks a clear paved post: " + guard.tag() + " " + guard.pos() + " " + blocks.at(guard.pos()) + " / " + blocks.at(guard.pos().above()) + " / " + blocks.at(guard.pos().below()));
            }
        }
        if (grid.harbor() != null && grid.harbor().innerBay()) {
            var harborGuards = tasks.stream().filter(t -> t.tag().startsWith("townmarket910_population_harbor_gate_guard_")).toList();
            require(harborGuards.size() >= 2, terrain, "water gate has no marine lookout pair");
            for (var guard : harborGuards) {
                blocks.placeAround(guard.pos(), 0);
                var local = guard.pos().subtract(grid.origin());
                require(blocks.open(guard.pos()) && !blocks.at(guard.pos().below()).isAir()
                                && blocks.at(guard.pos().below()).getFluidState().isEmpty()
                                && !grid.harbor().inGateLane(local.getX(), local.getZ()), terrain,
                        "marine guard not on a safe deck outside the passage: " + guard.pos());
            }
        }
        var hub = grid.origin().south(55).atY(TownMarketTownBuilder.marketSquareFloor(grid));
        for (Direction arm : Direction.Plane.HORIZONTAL) {
            var rim = hub.relative(arm, 29);
            blocks.placeAround(rim, 9);
            var row = BlockPos.betweenClosed(rim.relative(arm, -8).relative(arm.getClockWise(), -4).above(),
                    rim.relative(arm, 8).relative(arm.getClockWise(), 4).above());
            require(java.util.stream.StreamSupport.stream(row.spliterator(), false)
                            .anyMatch(pos -> blocks.at(pos).is(Blocks.LIGHT)), terrain,
                    "civic arm lost fill lighting: " + arm);
        }
        if (terrain.equals("flat")) checkFenceAndFooting(grid, plan, blocks);
        var planted = hub.above(8);
        blocks.changes.put(planted.asLong(), Blocks.RED_MUSHROOM_BLOCK.defaultBlockState());
        blocks.changes.put(planted.above().asLong(), Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState());
        plan.clearLateCanopy(blocks.world, ChunkPos.containing(planted), java.util.Set.of(planted.above()));
        require(blocks.at(planted).isAir() && blocks.at(planted.above()).is(Blocks.BROWN_MUSHROOM_BLOCK), terrain,
                "late mushroom cleanup must remove only the tree feature, not planned scenery");
        blocks.changes.remove(planted.asLong());
        blocks.changes.remove(planted.above().asLong());
    }

    private static void checkTerraceLinks(MarketTownHeightGrid grid, TownGenerationPlan plan, TerrainSnapshot blocks,
                                          List<TownMarketTownBuilder.PopulationTask> tasks, String terrain) {
        var lanes = plan.npcRoutes().entrySet().stream().filter(e -> e.getKey().startsWith("terrace_lane:")).toList();
        require(lanes.size() >= 2 && lanes.size() <= 10, terrain, "missing or excessive terrace links: " + lanes.size());
        int tallest = 0;
        for (var lane : lanes) {
            var route = lane.getValue();
            require(route.stream().distinct().count() == route.size(), terrain, "terrace link crosses itself: " + lane.getKey());
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            for (int i = 0; i < route.size(); i++) {
                var pos = route.get(i);
                blocks.placeAround(pos, 2);
                int level = walkLevel(blocks, pos, terrain);
                low = Math.min(low, level);
                high = Math.max(high, level);
                if (i == 0) continue;
                var prev = route.get(i - 1);
                int dx = pos.getX() - prev.getX(), dz = pos.getZ() - prev.getZ();
                require(Math.abs(dx) + Math.abs(dz) == 1 && Math.abs(level - walkLevel(blocks, prev, terrain)) <= 1,
                        terrain, "broken terrace grade or junction: " + prev + " -> " + pos);
                if (i < 3 || i >= route.size() - 3 || (i & 1) != 0) continue;
                for (int side : new int[]{-1, 1}) {
                    var shoulder = pos.offset(dz * side, 0, -dx * side);
                    boolean clear = false;
                    for (int dy = -1; dy <= 1; dy++) {
                        var foot = shoulder.above(dy);
                        var state = blocks.at(foot.below());
                        if (blocks.open(foot) && (state.is(Blocks.STONE_BRICKS) || state.is(Blocks.ANDESITE)
                                || state.is(Blocks.STONE_BRICK_SLAB) || state.is(Blocks.POLISHED_ANDESITE))) clear = true;
                    }
                    require(clear, terrain, "terrace lane lost its three-wide surface: " + pos + " / " + shoulder);
                }
            }
            tallest = Math.max(tallest, high - low);
        }
        if (terrain.equals("rolling")) require(tallest >= 5, terrain, "no path crosses a meaningful height difference");
        require(tasks.stream().anyMatch(t -> t.tag().contains("_terrace_lane_")), terrain, "no guard walks the new lanes");
        System.out.println("r7 " + terrain + ": " + lanes.size() + " terrace links; largest half-block relief " + tallest);
        if (terrain.equals("flat")) {
            var foot = grid.origin().east(grid.extent() + 125).atY(72);
            plan.anchorToGround(foot.getX(), foot.getY() - 1, foot.getZ());
            plan.set(foot, Blocks.STONE_BRICKS.defaultBlockState());
            for (int i = 1; i <= 31; i++) blocks.changes.put(foot.below(i).asLong(), Blocks.AIR.defaultBlockState());
            blocks.placeAround(foot, 0);
            for (int i = 1; i <= 31; i++) require(blocks.at(foot.below(i)).is(Blocks.COBBLESTONE), terrain,
                    "deep cavity left a floating footing at " + foot.below(i));
            require(blocks.at(foot.below(32)).is(Blocks.STONE), terrain, "footing must stop at native stone");
        }
    }

    private static int walkLevel(TerrainSnapshot blocks, BlockPos foot, String terrain) {
        var surface = blocks.at(foot.below());
        require(blocks.open(foot) && !surface.isAir() && surface.getFluidState().isEmpty(), terrain,
                "terrace street has a blocked or unsupported tread: " + foot);
        return 2 * foot.getY() - ((surface.is(Blocks.STONE_BRICK_SLAB) || surface.is(Blocks.SPRUCE_SLAB)) ? 1 : 0);
    }

    private static void checkFenceAndFooting(MarketTownHeightGrid grid, TownGenerationPlan plan,
                                             TerrainSnapshot blocks) {
        // Cross a chunk edge, using separate postprocessing lists just as worldgen does.
        int x = ((grid.origin().getX() + grid.extent() + 96) & ~15) - 1;
        int z = grid.origin().getZ();
        var west = new BlockPos(x, grid.origin().getY() + 1, z);
        var east = west.east();
        var isolated = west.west(3);
        for (var pos : List.of(west, east, isolated)) {
            plan.set(pos, Blocks.SPRUCE_FENCE.defaultBlockState());
            plan.set(pos.below(), Blocks.COBBLESTONE.defaultBlockState());
        }
        var post = west.south(3);
        plan.anchorToGround(post.getX(), post.getY() - 2, post.getZ());
        plan.set(post.below(), Blocks.COBBLESTONE.defaultBlockState());
        for (int i = 2; i <= 4; i++) blocks.changes.put(post.below(i).asLong(), Blocks.AIR.defaultBlockState());
        blocks.placeAround(west, 4);
        blocks.finishFenceShapes(west, east);
        require(blocks.at(west).getValue(net.minecraft.world.level.block.FenceBlock.EAST)
                        && blocks.at(east).getValue(net.minecraft.world.level.block.FenceBlock.WEST)
                        && !blocks.at(isolated).getValue(net.minecraft.world.level.block.FenceBlock.EAST),
                "r6 fence", "adjacent fences did not connect across chunks or bridged a deliberate gap");
        for (int i = 2; i <= 4; i++) require(blocks.at(post.below(i)).is(Blocks.COBBLESTONE),
                "r6 foundation", "footing did not bridge a terrain void");
        require(blocks.at(post.below(5)).is(Blocks.STONE), "r6 foundation", "footing replaced native stone support");
    }

    private static void checkCrossMarket(MarketTownHeightGrid grid, TerrainSnapshot blocks, String terrain) {
        var hub = grid.origin().south(55).atY(TownMarketTownBuilder.marketSquareFloor(grid));
        for (Direction arm : Direction.Plane.HORIZONTAL) {
            Direction across = arm.getClockWise();
            int distance = arm.getAxis() == Direction.Axis.X ? 90 : 74;
            for (int row = 1; row <= distance; row++) {
                for (int lane = -4; lane <= 4; lane++) {
                    var floor = hub.relative(arm, row).relative(across, lane);
                    blocks.placeAround(floor, 0);
                    require((roadSurface(blocks.at(floor)) || blocks.at(floor).is(Blocks.STONE_BRICKS)) && clearMarketLane(blocks, floor.above()) && clearMarketLane(blocks, floor.above(2)), terrain,
                            "r5 market arm obstructed or unpaved: " + arm + " row " + row + " lane " + lane + " " + blocks.at(floor) + " / " + blocks.at(floor.above()) + " / " + blocks.at(floor.above(2)));
                }
            }
        }
    }

    private static void checkInfillLoops(TownGenerationPlan plan, TerrainSnapshot blocks,
                                         MarketTownHeightGrid grid, String terrain) {
        int homes = TownBlueprintCatalog.IDS.stream().filter(TownBlueprintCatalog::residence)
                .mapToInt(id -> plan.placementsOf(id).size()).sum();
        int loops = 0;
        for (int side : new int[]{1, -1}) {
            var routes = plan.npcRoutes().entrySet().stream()
                    .filter(e -> e.getKey().startsWith("neighborhood_infill_loop:" + side + ":")).toList();
            require(!routes.isEmpty(), terrain, "no extra through lanes on side " + side);
            loops += routes.size();
            for (var route : routes) {
                int previous = 0;
                var path = route.getValue();
                for (int i = 0; i < path.size(); i++) {
                    var foot = path.get(i);
                    blocks.placeAround(foot, 0);
                    int grade = walkLevel(blocks, foot, terrain + " / " + route.getKey());
                    require(TownMarketTownBuilder.terrainWallDistance(grid, foot.getX() - grid.origin().getX(),
                            foot.getZ() - grid.origin().getZ()) < 0, terrain, "infill lane escaped the wall");
                    if (i > 0) require(foot.atY(0).distManhattan(path.get(i - 1).atY(0)) == 1
                            && Math.abs(grade - previous) <= 1, terrain, "broken infill lane join at " + foot);
                    previous = grade;
                }
            }
        }
        System.out.printf("Earthworks %s: %d added through lanes, %d residential blueprint placements%n", terrain, loops, homes);
    }

    private static void checkCurvedMarketPerimeter(MarketTownHeightGrid grid, TerrainSnapshot blocks, String terrain) {
        int reach = TownLandform.CIVIC_COURT_REACH, edge = TownLandform.CIVIC_COURT_EDGE;
        var hub = grid.origin().south(TownLandform.CROSS_MARKET_Z)
                .atY(TownMarketTownBuilder.marketSquareFloor(grid));
        for (int side : new int[]{-1, 1}) {
            for (int x = -edge; x <= edge; x++) {
                int z = side * reach;
                while (TownLandform.civicTrackOffset(x, z, true) != 0) z += side;
                assertMarketWalkway(blocks, hub.offset(x, 0, z), terrain);
            }
            for (int z = -reach; z <= reach; z++) {
                int x = side * edge;
                while (TownLandform.civicTrackOffset(x, z, true) != 0) x += side;
                assertMarketWalkway(blocks, hub.offset(x, 0, z), terrain);
            }
            for (int end : new int[]{-1, 1}) {
                // Look for the formal edge stripe at the bowed midpoint, not just generic paving.
                var ends = List.of(hub.offset(side * 48, 0, end * (reach + 9)),
                        hub.offset(side * (edge + 9), 0, end * 40));
                for (var stripe : ends) {
                    blocks.placeAround(stripe, 0);
                    require(blocks.at(stripe).is(Blocks.POLISHED_DEEPSLATE), terrain,
                            "market perimeter did not bend while keeping its paving width: " + stripe + " " + blocks.at(stripe));
                }
            }
        }
    }

    private static void assertMarketWalkway(TerrainSnapshot blocks, BlockPos floor, String terrain) {
        blocks.placeAround(floor, 0);
        require(roadSurface(blocks.at(floor)) && clearMarketLane(blocks, floor.above())
                        && clearMarketLane(blocks, floor.above(2)), terrain,
                "perimeter route obstructed or unpaved at " + floor + ": " + blocks.at(floor)
                        + " / " + blocks.at(floor.above()) + " / " + blocks.at(floor.above(2)));
    }

    private static boolean clearMarketLane(TerrainSnapshot blocks, BlockPos pos) {
        return blocks.at(pos).isAir() || blocks.at(pos).is(Blocks.LIGHT);
    }

    private static void checkCivicWings(StructureTemplateManager templates, MarketTownHeightGrid grid,
                                        TerrainSnapshot blocks, String terrain) {
        for (String name : List.of("town_hall", "civic_exchange")) {
            boolean hall = name.equals("town_hall");
            var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("townmarket910", "imported/" + name);
            var size = templates.get(id).orElseThrow().getSize();
            var local = hall ? new BlockPos(7, 3, 14) : new BlockPos(39, 1, 12);
            var first = TownMarketTownBuilder.districtLocal(local, size,
                    hall ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90, Mirror.NONE);
            int x = (hall ? 7 : 35) + first.getX();
            int z = 27 - size.getX() + 1 + first.getZ();
            int y = TownMarketTownBuilder.marketSquareFloor(grid) + (hall ? -2 : 0) + first.getY();
            for (int side : new int[]{-1, 1}) for (Direction outward : List.of(Direction.NORTH, Direction.SOUTH)) {
                var door = grid.origin().offset(side * x, y - grid.origin().getY(), outward == Direction.NORTH ? z : 110 - z);
                blocks.placeAround(door, 15);
                var state = blocks.at(door);
                require(hall ? state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock
                                && state.getValue(net.minecraft.world.level.block.DoorBlock.FACING) == outward.getOpposite()
                                : clearMarketLane(blocks, door) && blocks.at(door.below()).is(Blocks.STONE_BRICKS)
                                && blocks.at(door.above(2)).is(Blocks.STONE_BRICKS),
                        terrain, "expected paired " + name + " entrance on the " + outward + " face at " + door + ": " + state);
                int rows = 0, wide = 0;
                for (int step = 1; step <= 12; step++) {
                    var foot = door.relative(outward, step);
                    if (!walkableApron(blocks, foot)) break;
                    rows++;
                    if (walkableApron(blocks, foot.east()) && walkableApron(blocks, foot.west())) wide++;
                }
                require(rows >= 4 && wide >= 2, terrain, "disconnected " + name + " apron " + door + " (" + rows + ", " + wide + ")");
                if (hall) require(blocks.at(door.relative(outward).east()).is(Blocks.OAK_FENCE)
                        && blocks.at(door.relative(outward).west()).is(Blocks.OAK_FENCE), terrain, "missing hall railing");
                else for (int lane = -1; lane <= 1; lane++) require(blocks.at(door.relative(outward).east(lane).below())
                        .is(Blocks.QUARTZ_STAIRS), terrain, "missing authored exchange stair");
            }
        }
    }

    private static void checkGeneratedBlueprintOutlets(StructureTemplateManager templates, TownGenerationPlan plan,
                                                        TerrainSnapshot blocks, String terrain) {
        int checked = 0;
        for (String name : List.of("medieval_bakery", "cherry_pond", "sakura_cottage", "barrel_cabin", "farm_windmill_1")) {
            var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("townmarket910", "imported/" + name);
            var outlet = TownMarketTownBuilder.r5DistrictOutlet(name);
            var size = templates.get(id).orElseThrow().getSize();
            for (var placement : plan.placementsOf(id)) {
                var foot = placement.origin().offset(TownMarketTownBuilder.districtLocal(outlet.foot(), size,
                        placement.rotation(), placement.mirror()));
                var face = placement.rotation().rotate(placement.mirror().mirror(outlet.outward()));
                blocks.placeAround(foot, 13);
                var support = blocks.at(foot.below());
                require(support.is(Blocks.GRASS_BLOCK) || support.getBlock() instanceof net.minecraft.world.level.block.StairBlock,
                        terrain, name + ": original outlet surface changed at " + foot + ": " + support + "; placement=" + placement
                                + "; below=" + blocks.at(foot.below(2)) + " / above=" + blocks.at(foot));
                Direction across = face.getClockWise();
                boolean wide = false;
                for (int step = 1; step <= 12; step++) {
                    var cell = foot.relative(face, step);
                    boolean walkable = false;
                    for (int dy = -1; dy <= 1; dy++) {
                        var at = cell.above(dy);
                        boolean pavement = walkableApron(blocks, at);
                        boolean naturalVerge = name.equals("farm_windmill_1") && blocks.at(at.below()).is(Blocks.GRASS_BLOCK)
                                && (blocks.at(at).is(Blocks.SHORT_GRASS) || clearMarketLane(blocks, at))
                                && clearMarketLane(blocks, at.above());
                        if (!pavement && !naturalVerge) continue;
                        walkable = true;
                        if (pavement && walkableApron(blocks, at.relative(across))
                                && walkableApron(blocks, at.relative(across.getOpposite()))) wide = true;
                    }
                    // The oldest row can still be a preserved grass verge of the blueprint.
                    if (step <= 3) require(walkable, terrain, name + ": blocked or unpaved handoff at " + cell + " from " + foot + ": " + java.util.stream.IntStream.rangeClosed(-3, 3).mapToObj(dy -> blocks.at(cell.above(dy))).toList());
                }
                require(wide, terrain, name + ": no three-wide exterior landing near " + foot);
                checked++;
            }
        }
        require(checked > 0, terrain, "no audited district outlets placed");
        System.out.println("Generated blueprint outlets: " + terrain + " " + checked);
    }

    private static void checkBlueprintAudit(StructureTemplateManager templates) throws Exception {
        var structures = Path.of("src/main/resources/data/townmarket910/structure");
        var audited = new HashSet<String>();
        for (String row : Files.readAllLines(Path.of("../docs/repairs/r5-blueprints.tsv"))) {
            if (row.isBlank() || row.startsWith("#")) continue;
            var fields = row.split("\\t", -1);
            require(fields.length == 3 && !fields[2].isBlank() && audited.add(fields[0]), "blueprints", "invalid audit row: " + row);
            var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("townmarket910", fields[0]);
            var size = templates.get(id).orElseThrow().getSize();
            require(fields[1].equals(size.getX() + "x" + size.getY() + "x" + size.getZ()), "blueprints", "size drift: " + id);
        }
        try (var files = Files.walk(structures)) {
            var actual = files.filter(p -> p.toString().endsWith(".nbt"))
                    .map(p -> structures.relativize(p).toString().replace('\\', '/').replace(".nbt", ""))
                    .collect(java.util.stream.Collectors.toSet());
            require(actual.equals(audited), "blueprints", "audit must cover every shipped NBT; found " + actual.size() + " files, " + audited.size() + " entries");
        }
        // The old straight line from the bakery door hit its garden fence.
        checkBlueprintOutlet(templates, "medieval_bakery", new BlockPos(0, 1, 6), Direction.WEST, Blocks.GRASS_BLOCK);
        checkBlueprintOutlet(templates, "cherry_pond", new BlockPos(8, 4, 20), Direction.SOUTH, Blocks.GRASS_BLOCK);
        checkBlueprintOutlet(templates, "sakura_cottage", new BlockPos(1, 2, 16), Direction.WEST, Blocks.STONE_STAIRS);
        checkBlueprintOutlet(templates, "barrel_cabin", new BlockPos(5, 1, 0), Direction.NORTH, Blocks.OAK_STAIRS);
        checkBlueprintOutlet(templates, "farm_windmill_1", new BlockPos(15, 2, 22), Direction.SOUTH, Blocks.COBBLESTONE_STAIRS);
        System.out.println("Blueprint inventory: " + audited.size() + " NBT structures checked");
    }

    private static void checkBlueprintOutlet(StructureTemplateManager templates, String name, BlockPos expected,
                                             Direction outward, Block material) {
        var outlet = TownMarketTownBuilder.r5DistrictOutlet(name);
        require(outlet != null && outlet.foot().equals(expected) && outlet.outward() == outward,
                "blueprints", name + ": incorrect authored outlet " + outlet);
        var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("townmarket910", "imported/" + name);
        var template = templates.get(id).orElseThrow();
        var states = template.filterBlocks(BlockPos.ZERO, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), material);
        require(states.stream().anyMatch(info -> info.pos().equals(expected.below())), "blueprints", name + ": missing authored support " + expected);
        for (Rotation rotation : Rotation.values()) for (Mirror mirror : Mirror.values()) {
            var point = TownMarketTownBuilder.districtLocal(outlet.foot(), template.getSize(), rotation, mirror);
            var neighbor = TownMarketTownBuilder.districtLocal(outlet.foot().relative(outlet.outward()), template.getSize(), rotation, mirror);
            require(neighbor.equals(point.relative(rotation.rotate(mirror.mirror(outlet.outward())))),
                    "blueprints", name + ": outlet edge transformed differently from template");
        }
    }

    private static boolean walkableApron(TerrainSnapshot blocks, BlockPos foot) {
        BlockState support = blocks.at(foot.below());
        return (isApronPaving(support) || roadSurface(support))
                && clearMarketLane(blocks, foot) && clearMarketLane(blocks, foot.above());
    }

    private static void checkCivicApron(StructureTemplateManager templates, MarketTownHeightGrid grid, TerrainSnapshot blocks,
                                        String terrain, int x, String name, BlockPos local,
                                        Rotation rotation, Mirror mirror) {
        var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("townmarket910", "imported/" + name);
        var size = templates.get(id).orElseThrow().getSize();
        var origin = grid.origin();
        var transformed = TownMarketTownBuilder.districtLocal(local, size, rotation, mirror);
        int floor = TownMarketTownBuilder.marketSquareFloor(grid) + (name.equals("town_hall") ? -2 : 0) + transformed.getY();
        var door = origin.offset(x - size.getZ() / 2, floor - origin.getY(), 23 - (size.getX() - 1) / 2 - size.getX() / 2)
                .offset(transformed.getX(), 0, transformed.getZ());
        blocks.placeAround(door, 14);
        int rows = 0, wide = 0;
        for (int row = 1; row <= 30; row++) {
            var at = door.south(row);
            if (!isApronPaving(blocks.at(at.below())) || !blocks.open(at)) break;
            rows++;
            if (blocks.open(at.east()) && blocks.open(at.west())
                    && isApronPaving(blocks.at(at.east().below()))
                    && isApronPaving(blocks.at(at.west().below()))) wide++;
        }
        if (name.equals("town_hall")) {
            require(blocks.at(door.south().east()).is(Blocks.OAK_FENCE) && blocks.at(door.south().west()).is(Blocks.OAK_FENCE),
                    terrain, "town hall entrance lost its authored railing");
        } else {
            for (int side = -1; side <= 1; side++) {
                require(blocks.at(door.south().east(side).below()).is(Blocks.QUARTZ_STAIRS),
                        terrain, "exchange lost its three-wide entrance stairs");
            }
        }
        require(rows > 0 && wide >= 2, terrain,
                name + " lacks a continuous apron at " + door + " (rows=" + rows + ", three-wide=" + wide + ")");
    }

    private static boolean isApronPaving(BlockState state) {
        return state.is(Blocks.POLISHED_ANDESITE) || state.is(Blocks.STONE_BRICKS) || state.is(Blocks.QUARTZ_STAIRS);
    }

    private static void checkSixRings(StructureTemplateManager templates, MarketTownHeightGrid grid, String terrain) {
        long seed = 2934123L;
        var plan = TownGenerationPlan.get(templates, seed, grid);
        var posts = plan.npcPosts();
        var origin = grid.origin();
        var population = Map.of("civic_garden:", 1, "district_home:", 2, "residential_lot:", 2,
                "district_park:", 2, "industry_yard:", 3, "farm_home:", 4);
        for (var category : population.entrySet()) {
            var lots = posts.entrySet().stream().filter(e -> e.getKey().startsWith(category.getKey())).toList();
            int minimum = terrain.equals("flat") ? switch (category.getKey()) {
                case "district_home:", "residential_lot:" -> 22;
                case "industry_yard:" -> 8;
                case "civic_garden:", "farm_home:" -> 6;
                default -> 5;
            } : 1;
            System.out.println("Six rings " + terrain + " " + category.getKey() + " " + lots.size());
            require(lots.size() >= minimum, terrain, category.getKey() + " insufficient lots");
            require(lots.stream().allMatch(e -> ring(grid, e.getValue()) == category.getValue()), terrain,
                    category.getKey() + " escaped its own ring");
        }
        require(posts.containsKey("exchange_annex"), terrain, "no connected exchange annex");
        var blocks = new TerrainSnapshot(plan, templates, grid);
        checkChapterSites(posts, blocks, "six rings " + terrain);
        checkNorthTrailhead(grid, blocks, plan.northTrailhead(), terrain);
        for (String section : List.of("north", "south")) {
            var local = plan.npcRoutes().getOrDefault("registrar:" + section, List.of());
            require(!local.isEmpty(), terrain, "no " + section + " registrar");
            for (var post : local) {
                blocks.placeAround(post, 2);
                require(ring(grid, post) == 5 && blocks.open(post), terrain, "unsafe registrar " + post);
            }
            require(!plan.npcRoutes().containsKey("outer_patrol:" + section)
                    && !plan.npcRoutes().containsKey("link_patrol:" + section), terrain, "staff in link-only zone");
        }
        require(posts.values().stream().noneMatch(pos -> ring(grid, pos) == 6), terrain, "unexpected NPC/fixture in road-only belt");
        if (terrain.equals("flat")) {
            checkWalkableTrunk(grid, blocks, plan.northTrailhead());
            var moved = TownGenerationPlan.get(templates, seed + 7, grid);
            for (String fixed : List.of("vendor", "guildmaster")) {
                require(posts.get(fixed).equals(moved.npcPosts().get(fixed)), terrain, "fixed landmark moved: " + fixed);
            }
            for (String random : List.of("exchange_annex", "civic_garden:0", "district_home:0", "industry_yard:0")) {
                require(!posts.get(random).equals(moved.npcPosts().get(random)), terrain, "optional landmark stayed fixed: " + random);
            }
        }
    }

    private static int ring(MarketTownHeightGrid grid, BlockPos post) {
        return TownMarketTownBuilder.townRing(grid, post.getX() - grid.origin().getX(), post.getZ() - grid.origin().getZ());
    }

    private static void checkWalkableTrunk(MarketTownHeightGrid grid, TerrainSnapshot blocks, BlockPos trailhead) {
        var pending = new java.util.ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        pending.add(trailhead.below());
        seen.add(trailhead.below());
        var origin = grid.origin();
        while (!pending.isEmpty()) {
            var at = pending.remove();
            if (at.getZ() >= origin.getZ() + 45) return;
            for (var side : Direction.Plane.HORIZONTAL) for (int dy = -1; dy <= 1; dy++) {
                var next = at.relative(side).above(dy);
                if (Math.abs(next.getX() - origin.getX()) >= 110 || next.getZ() < trailhead.getZ() || seen.contains(next)) continue;
                blocks.placeAround(next, 0);
                var pavement = blocks.at(next);
                if (!roadSurface(pavement) && !pavement.is(Blocks.STONE_BRICKS)) continue;
                if (!blocks.open(next.above())) continue;
                seen.add(next);
                pending.add(next);
            }
        }
        int reached = seen.stream().mapToInt(BlockPos::getZ).max().orElseThrow();
        throw new AssertionError("north route cannot reach the civic market at row " + (reached - origin.getZ()));
    }

    private static final class TerrainSnapshot {
        private static final int MIN_Y = -64;
        private static final int HEIGHT = 384;
        private final TownGenerationPlan plan;
        private final StructureTemplateManager templates;
        private final MarketTownHeightGrid grid;
        // Packed positions avoid one boxed Long and one HashMap node per changed block.
        private final Long2ObjectOpenHashMap<BlockState> changes = new Long2ObjectOpenHashMap<>();
        private final Set<ChunkPos> visited = new HashSet<>();
        private final ProtoChunk terrainCeiling;
        private final Map<Long, ProtoChunk> testChunks = new HashMap<>();
        private final PalettedContainerFactory terrainFactory;
        private final WorldGenLevel world;

        TerrainSnapshot(TownGenerationPlan plan, StructureTemplateManager templates, MarketTownHeightGrid grid) {
            this.plan = plan;
            this.templates = templates;
            this.grid = grid;
            var biome = new Biome.BiomeBuilder().temperature(0.8F).downfall(0.4F)
                    .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x3f76e4).build())
                    .mobSpawnSettings(MobSpawnSettings.EMPTY).generationSettings(BiomeGenerationSettings.EMPTY).build();
            terrainFactory = new PalettedContainerFactory(Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY),
                    Blocks.AIR.defaultBlockState(), null, Strategy.createForBiomes(new IdMapper<>()), Holder.direct(biome), null);
            terrainCeiling = new ProtoChunk(new ChunkPos(0, 0), UpgradeData.EMPTY,
                    LevelHeightAccessor.create(MIN_Y, HEIGHT), terrainFactory, null);
            terrainCeiling.setBlockState(new BlockPos(0, 175, 0), Blocks.OAK_LOG.defaultBlockState(), 2);
            world = (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(),
                    new Class<?>[]{WorldGenLevel.class}, this::invoke);
        }

        private Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            return switch (method.getName()) {
                case "getMinY" -> MIN_Y;
                case "isClientSide" -> false;
                case "getHeight" -> args == null ? HEIGHT : surface((Integer) args[1], (Integer) args[2]);
                case "getChunk" -> args.length == 2 && args[0] instanceof Integer x && grid.livedInTown()
                        ? testChunks.computeIfAbsent(ChunkPos.pack(x, (Integer) args[1]), key -> newTestChunk(x, (Integer) args[1]))
                        : terrainCeiling;
                case "getRandom" -> net.minecraft.util.RandomSource.create(42);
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

        private ProtoChunk newTestChunk(int x, int z) {
            var chunk = new ProtoChunk(new ChunkPos(x, z), UpgradeData.EMPTY,
                    LevelHeightAccessor.create(MIN_Y, HEIGHT), terrainFactory, null);
            chunk.setBlockState(new BlockPos(x << 4, 175, z << 4), Blocks.OAK_LOG.defaultBlockState(), 2);
            return chunk;
        }

        private void finishFenceShapes(BlockPos... fences) {
            for (var pos : fences) {
                var chunk = testChunks.get(ChunkPos.containing(pos).pack());
                int section = chunk.getSectionIndex(pos.getY());
                var offsets = chunk.getPostProcessing()[section];
                require(offsets != null && offsets.contains(ProtoChunk.packOffsetCoordinates(pos)),
                        "r6 fence", "fence was not queued for postprocessing: " + pos);
                changes.put(pos.asLong(), Block.updateFromNeighbourShapes(at(pos), world, pos));
            }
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
            return clearMarketLane(this, foot) && clearMarketLane(this, foot.above());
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
