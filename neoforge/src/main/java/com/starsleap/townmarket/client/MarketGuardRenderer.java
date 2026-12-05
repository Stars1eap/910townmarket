package com.starsleap.townmarket.client;

import com.starsleap.townmarket.MarketGuard;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

public final class MarketGuardRenderer extends HumanoidMobRenderer<
        MarketGuard,
        HumanoidRenderState,
        MarketNpcModel
        > {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            TownMarketMod.MOD_ID,
            "textures/entity/market_guard.png"
    );

    public MarketGuardRenderer(EntityRendererProvider.Context context) {
        super(context, new MarketNpcModel(context.bakeLayer(MarketNpcModel.LAYER)), 0.5F);
    }

    @Override
    public HumanoidRenderState createRenderState() {
        return new HumanoidRenderState();
    }

    @Override
    protected HumanoidModel.ArmPose getArmPose(MarketGuard guard, HumanoidArm arm) {
        if (!guard.getItemHeldByArm(arm).isEmpty()) {
            return HumanoidModel.ArmPose.ITEM;
        }
        return super.getArmPose(guard, arm);
    }

    @Override
    public Identifier getTextureLocation(HumanoidRenderState state) {
        return TEXTURE;
    }
}
