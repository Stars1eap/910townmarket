package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class TownEmblemBlockEntity extends BlockEntity {
    private TownEmblemTile tile = TownEmblemTile.SINGLE;

    TownEmblemBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TOWN_EMBLEM.get(), pos, state);
    }

    public TownEmblemTile tile() { return tile; }
    public boolean seal() { return getBlockState().getValue(TownEmblemBlock.SEAL); }

    void setTile(TownEmblemTile tile) {
        this.tile = tile;
        setChanged();
    }

    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        try {
            tile = new TownEmblemTile(input.getIntOr("Width", 1), input.getIntOr("Height", 1),
                    input.getIntOr("Column", 0), input.getIntOr("Row", 0));
        } catch (IllegalArgumentException invalidTile) {
            tile = TownEmblemTile.SINGLE;
        }
    }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Width", tile.width());
        output.putInt("Height", tile.height());
        output.putInt("Column", tile.column());
        output.putInt("Row", tile.row());
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
