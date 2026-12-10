package com.starsleap.townmarket;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tracks each authored position even while its resident is in an unloaded chunk. */
final class TownPopulation extends SavedData {
    private static final Codec<TownPopulation> CODEC = Codec.unboundedMap(Codec.STRING, Assignment.CODEC)
            .xmap(TownPopulation::new, data -> data.assignments);
    private static final SavedDataType<TownPopulation> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "npc_posts"),
            () -> new TownPopulation(Map.of()), CODEC);

    private final Map<String, Assignment> assignments;

    private TownPopulation(Map<String, Assignment> assignments) {
        this.assignments = new HashMap<>(assignments);
    }

    static TownPopulation get(ServerLevel level) {
        return level.getServer().getDataStorage().computeIfAbsent(TYPE);
    }

    boolean occupied(ServerLevel level, String post) {
        Assignment assignment = assignments.get(post);
        if (assignment == null) {
            return false;
        }
        return level.getEntityInAnyDimension(assignment.entity()) != null
                || !level.areEntitiesLoaded(assignment.chunk());
    }

    void remember(String post, Entity entity) {
        Assignment assignment = new Assignment(entity.getUUID(), ChunkPos.pack(entity.blockPosition()));
        if (!assignment.equals(assignments.put(post, assignment))) {
            setDirty();
        }
    }

    static void onLoaded(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)
                || !Level.OVERWORLD.equals(level.dimension())) {
            return;
        }
        Entity entity = event.getEntity();
        String post = postOf(entity);
        if (post == null) {
            return;
        }
        TownPopulation population = get(level);
        Assignment assignment = population.assignments.get(post);
        if (assignment != null && !assignment.entity().equals(entity.getUUID())
                && level.getEntityInAnyDimension(assignment.entity()) != null) {
            TownMarketMod.LOGGER.warn("Ignoring duplicate 910 NPC {} at post {}", entity.getUUID(), post);
            event.setCanceled(true);
        } else {
            // Also adopts tagged NPCs from worlds saved before the position index existed.
            population.remember(post, entity);
        }
    }

    static void onMoved(EntityEvent.EnteringSection event) {
        Entity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())
                || event.getOldPos().chunk().equals(event.getNewPos().chunk())) {
            return;
        }
        String post = postOf(entity);
        if (post != null) {
            TownPopulation population = get(level);
            Assignment assignment = population.assignments.get(post);
            if (assignment != null && assignment.entity().equals(entity.getUUID())) {
                population.remember(post, entity);
            }
        }
    }

    private static String postOf(Entity entity) {
        if (!(entity instanceof TownResident || entity instanceof MarketGuard
                || entity instanceof MarketVendor || entity instanceof Villager)) {
            return null;
        }
        for (String tag : entity.entityTags()) {
            if (tag.startsWith("townmarket910_population_") || tag.startsWith("townmarket910_family_")
                    || tag.startsWith("townmarket910_household_")) {
                return tag;
            }
        }
        return null;
    }

    private record Assignment(UUID entity, long chunk) {
        private static final Codec<Assignment> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("entity").forGetter(Assignment::entity),
                Codec.LONG.fieldOf("chunk").forGetter(Assignment::chunk)
        ).apply(instance, Assignment::new));
    }
}
