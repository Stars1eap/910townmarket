package com.starsleap.townmarket.client;

import com.starsleap.townmarket.MarketVendor;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

public final class MarketVendorRenderer extends HumanoidMobRenderer<
        MarketVendor,
        HumanoidRenderState,
        MarketNpcModel
        > {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            TownMarketMod.MOD_ID,
            "textures/entity/market_vendor.png"
    );

    public MarketVendorRenderer(EntityRendererProvider.Context context) {
        super(context, new MarketNpcModel(context.bakeLayer(MarketNpcModel.LAYER)), 0.5F);
    }

    @Override
    public HumanoidRenderState createRenderState() {
        return new HumanoidRenderState();
    }

    @Override
    public Identifier getTextureLocation(HumanoidRenderState state) {
        return TEXTURE;
    }
}
