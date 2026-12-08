package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Reads only this decoration chunk's existing structure references, never requests full chunks. */
final class TownStructureCompatibility {
    private TownStructureCompatibility() {}

    static boolean clear(StructureManager manager, ChunkPos chunk, BoundingBox bounds, int floor, BlockPos marker) {
        if (floor > bounds.maxY() && !bounds.isInside(marker)) return true;
        return manager.startsForStructure(chunk.x(), chunk.z(), structure -> !(structure instanceof MarketOutpostStructure))
                .stream().flatMap(start -> start.getPieces().stream())
                .noneMatch(piece -> overlaps(bounds, floor, marker, piece.getBoundingBox()));
    }

    static boolean overlaps(BoundingBox bounds, int floor, BlockPos marker, BoundingBox foreign) {
        return bounds.isInside(marker) && foreign.isInside(marker)
                || floor <= bounds.maxY() && foreign.maxY() >= Math.max(bounds.minY(), floor)
                && foreign.minY() <= bounds.maxY()
                && foreign.intersects(bounds.minX(), bounds.minZ(), bounds.maxX(), bounds.maxZ());
    }
}
