package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.fml.ModList;

import java.util.Set;
import java.util.function.Predicate;

/** Narrow adapters: optional jars never appear in signatures or class-loading requirements. */
final class StoryCompat {
    private StoryCompat() {}

    private static final Set<String> ORCHARDS = Set.of("pantryforblockheads:peach_sapling", "pantryforblockheads:lemon_sapling",
            "saros_fruit_trees_mod:apple_sapling", "saros_fruit_trees_mod:pear_sapling", "saros_fruit_trees_mod:oranges_sapling");

    static Identifier id(BlockState state) { return BuiltInRegistries.BLOCK.getKey(state.getBlock()); }
    static Identifier id(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()); }
    static boolean orchard(BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.SAPLINGS) || ORCHARDS.contains(id(state).toString());
    }
    static boolean honeyReady(BlockState state) {
        return state.hasProperty(BlockStateProperties.LEVEL_HONEY) && state.getValue(BlockStateProperties.LEVEL_HONEY) == 5;
    }
    static int tankFish(BlockState state, BlockEntity entity) {
        if (!id(state).toString().equals("betterfishtanks:fish_tank_block") || entity == null) return 0;
        try {
            Object fish = entity.getClass().getMethod("getFishCount").invoke(entity);
            Object fill = entity.getClass().getMethod("getWaterLevelScaled").invoke(entity);
            return fish instanceof Number count && fill instanceof Number water && water.floatValue() > 0 ? Math.max(0, count.intValue()) : 0;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { return 0; }
    }

    static String season(ServerLevel level) {
        if (ModList.get().isLoaded("sereneseasons")) {
            try {
                var helper = Class.forName("sereneseasons.api.season.SeasonHelper");
                if (Boolean.TRUE.equals(helper.getMethod("hasSeasons", Level.class).invoke(null, level))) {
                    var state = helper.getMethod("getSeasonState", Level.class).invoke(null, level);
                    var api = Class.forName("sereneseasons.api.season.ISeasonState");
                    return "时令 " + api.getMethod("getSubSeason").invoke(state) + (level.isRaining() ? " · 雨天" : "");
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
        }
        return "游戏日 " + TownChapter.today(level) + (level.isRaining() ? " · 雨天" : "");
    }

    static boolean troughStocked(BlockEntity entity) {
        if (entity == null) return false;
        try {
            Object items = entity.getClass().getMethod("getItems").invoke(entity);
            if (items instanceof Iterable<?> slots) for (Object slot : slots) {
                if (slot instanceof ItemStack stack && !stack.isEmpty()) return true;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
        return false;
    }

    static boolean kitchen(String id) {
        return id.equals("cookingforblockheads:cooking_table") || id.equals("cookingforblockheads:oven")
                || id.startsWith("cookingforblockheads:") && (id.endsWith("_cooking_table") || id.endsWith("_oven"));
    }

    static boolean waypoint(String id) {
        return id.startsWith("waystones:") && (id.endsWith("waystone") || id.endsWith("_sharestone") || id.endsWith("_portstone"));
    }

    static boolean travelGear(ItemStack stack) {
        String key = id(stack).toString();
        return key.equals("travelerscompass:travelerscompass") || key.equals("travelertoolbelt:belt")
                || key.startsWith("travelertoolbelt:") && key.endsWith("_belt")
                || key.startsWith("sophisticatedbackpacks:") && key.endsWith("backpack");
    }

    static String usedMelody(ItemStack stack) {
        if (!id(stack).getNamespace().equals("immersive_melodies")) return "";
        try {
            var item = stack.getItem();
            Object result = item.getClass().getMethod("isPlaying", ItemStack.class).invoke(item, stack);
            return Boolean.TRUE.equals(result) ? id(stack).toString() : "";
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { return ""; }
    }

    static boolean jewelry(ItemStack stack) {
        return Set.of("jewelry", "relics_rpgs", "travelertoolbelt", "sophisticatedbackpacks").contains(id(stack).getNamespace());
    }

    static String equipped(ServerPlayer player, Predicate<ItemStack> predicate) {
        if (!ModList.get().isLoaded("curios")) return "";
        try {
            var api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Object result = api.getMethod("getCuriosInventory", net.minecraft.world.entity.LivingEntity.class).invoke(null, player);
            if (!(result instanceof java.util.Optional<?> opt) || opt.isEmpty()) return "";
            var handler = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            Object matches = handler.getMethod("findCurios", Predicate.class).invoke(opt.get(), predicate);
            if (!(matches instanceof java.util.List<?> list) || list.isEmpty()) return "";
            Object slot = list.getFirst();
            return slot.getClass().getMethod("stack").invoke(slot) instanceof ItemStack stack ? id(stack).toString() : "";
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { return ""; }
    }

    static String signSample(BlockEntity entity) {
        if (entity == null || !ModList.get().isLoaded("itemsigns")) return "";
        try {
            var sign = Class.forName("me.roundaround.itemsigns.interfaces.SignBlockEntityExtensions");
            if (sign.isInstance(entity)) for (String method : java.util.List.of("itemsigns$getFrontStack", "itemsigns$getBackStack")) {
                if (sign.getMethod(method).invoke(entity) instanceof ItemStack stack && !stack.isEmpty()
                        && Set.of("townmarket910:orchard_preserves", "townmarket910:night_market_pastry", "townmarket910:inn_riverfish_meal").contains(id(stack).toString()))
                    return id(stack).toString();
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
        return "";
    }

    static boolean village(String key) {
        return key.startsWith("minecraft:village_") || key.equals("joshie:village_ocean")
                || (!key.startsWith("townmarket910:") && key.substring(key.indexOf(':') + 1).contains("village"));
    }
    static boolean coastal(String key) {
        return key.startsWith("hopo:underwater/") || key.startsWith("minecraft:ocean_ruin_")
                || key.equals("minecraft:monument") || key.startsWith("minecraft:shipwreck") || key.equals("joshie:village_ocean");
    }
    static boolean nether(String key) { return key.startsWith("incendium:") || key.equals("minecraft:fortress") || key.equals("minecraft:bastion_remnant"); }
    static boolean end(String key) { return key.equals("minecraft:end_city") || key.equals("nullscape:crashed_ship") || key.startsWith("mes:"); }
    static boolean roadside(String key) {
        return coastal(key) || village(key) || key.startsWith("explorify:") || key.startsWith("trek:") || key.startsWith("campfire_structures:");
    }

    // StructureManager#getStructureWithPieceAt may request a start chunk. Read only
    // references whose start chunk is already available; never generate/load for evidence.
    static String site(ServerLevel level, BlockPos pos, Predicate<String> matches) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return "";
        var structures = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        for (var entry : chunk.getAllReferences().entrySet()) {
            Structure structure = entry.getKey();
            Identifier id = structures.getKey(structure);
            if (id == null || !matches.test(id.toString())) continue;
            var iter = entry.getValue().iterator();
            while (iter.hasNext()) {
                var start = net.minecraft.world.level.ChunkPos.unpack(iter.nextLong());
                ChunkAccess nearby = level.getChunkSource().getChunkNow(start.x(), start.z());
                if (nearby == null) continue;
                var actual = nearby.getStartForStructure(structure);
                if (actual != null && actual.isValid() && level.structureManager().structureHasPieceAt(pos, actual)) return id.toString();
            }
        }
        return "";
    }
}
