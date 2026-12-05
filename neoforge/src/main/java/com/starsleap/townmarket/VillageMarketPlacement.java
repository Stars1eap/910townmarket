package com.starsleap.townmarket;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

public final class VillageMarketPlacement implements StructurePlacement {
    public static final VillageMarketPlacement INSTANCE = new VillageMarketPlacement();
    public static final MapCodec<VillageMarketPlacement> CODEC =
            MapCodec.unit(INSTANCE);

    private VillageMarketPlacement() {
    }

    @Override
    public boolean isStructureChunk(
            ChunkGeneratorStructureState state,
            int chunkX,
            int chunkZ
    ) {
        for (Holder<StructureSet> set : state.possibleStructureSets()) {
            boolean villageSet = set.value().structures().stream().anyMatch(entry ->
                    entry.structure().unwrapKey()
                            .map(key -> key.identifier().getPath().startsWith("village_"))
                            .orElse(false)
            );
            if (villageSet
                    && state.hasStructureChunkInRange(set, chunkX, chunkZ, 0)
                    && sparseSelection(state.getLevelSeed(), chunkX, chunkZ)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sparseSelection(long seed, int chunkX, int chunkZ) {
        long mixed = seed
                ^ chunkX * 341873128712L
                ^ chunkZ * 132897987541L;
        mixed ^= mixed >>> 33;
        mixed *= 0xff51afd7ed558ccdL;
        mixed ^= mixed >>> 33;
        mixed *= 0xc4ceb9fe1a85ec53L;
        mixed ^= mixed >>> 33;
        return (mixed & 3L) == 0L;
    }

    @Override
    public MapCodec<? extends StructurePlacement> codec() {
        return CODEC;
    }
}
