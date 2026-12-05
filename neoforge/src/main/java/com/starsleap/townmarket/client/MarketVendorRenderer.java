package com.starsleap.townmarket.client;

import com.starsleap.townmarket.MarketVendor;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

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
    protected HumanoidModel.ArmPose getArmPose(MarketVendor vendor, HumanoidArm arm) {
        if (!vendor.getItemHeldByArm(arm).isEmpty()) {
            return HumanoidModel.ArmPose.ITEM;
        }
        return super.getArmPose(vendor, arm);
    }

    @Override
    public Identifier getTextureLocation(HumanoidRenderState state) {
        return TEXTURE;
    }
}
