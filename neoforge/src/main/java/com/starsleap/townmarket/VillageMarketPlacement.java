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
            if (villageSet && state.hasStructureChunkInRange(set, chunkX, chunkZ, 0)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public MapCodec<? extends StructurePlacement> codec() {
        return CODEC;
    }
}
