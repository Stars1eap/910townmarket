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
    private static final SpriteId SPRITE = new SpriteId(
            Sheets.CHEST_SHEET,
            Identifier.fromNamespaceAndPath(
                    TownMarketMod.MOD_ID,
                    "entity/chest/market_stock_chest"
            )
    );

    public MarketStockChestRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected SpriteId getCustomSprite(
            MarketStockChestBlockEntity blockEntity,
            ChestRenderState renderState
    ) {
        return SPRITE;
    }
}
