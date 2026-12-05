package com.starsleap.townmarket;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, TownMarketMod.MOD_ID);
    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, TownMarketMod.MOD_ID);

    public static final DeferredHolder<StructureType<?>, StructureType<MarketOutpostStructure>>
            MARKET_TOWN_TYPE = STRUCTURE_TYPES.register(
                    "market_town",
                    () -> () -> MarketOutpostStructure.CODEC
            );
    public static final DeferredHolder<StructurePieceType, StructurePieceType>
            MARKET_TOWN_PIECE = STRUCTURE_PIECES.register(
                    "market_town",
                    () -> (context, tag) -> new MarketOutpostPiece(tag)
            );
    private ModStructures() {
    }

    public static void register(IEventBus modBus) {
        STRUCTURE_TYPES.register(modBus);
        STRUCTURE_PIECES.register(modBus);
    }
}
