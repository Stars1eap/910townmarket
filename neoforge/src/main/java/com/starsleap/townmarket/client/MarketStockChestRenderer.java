package com.starsleap.townmarket.client;

import com.starsleap.townmarket.MarketStockChestBlockEntity;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;

public final class MarketStockChestRenderer
        extends ChestRenderer<MarketStockChestBlockEntity> {
    private static final SpriteId SINGLE = sprite("market_stock_chest");
    private static final SpriteId LEFT = sprite("market_stock_chest_left");
    private static final SpriteId RIGHT = sprite("market_stock_chest_right");

    private static SpriteId sprite(String name) {
        return Sheets.CHEST_MAPPER.apply(Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, name));
    }

    public MarketStockChestRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected SpriteId getCustomSprite(
            MarketStockChestBlockEntity blockEntity,
            ChestRenderState renderState
    ) {
        return switch (renderState.type) {
            case SINGLE -> SINGLE;
            case LEFT -> LEFT;
            case RIGHT -> RIGHT;
        };
    }
}
