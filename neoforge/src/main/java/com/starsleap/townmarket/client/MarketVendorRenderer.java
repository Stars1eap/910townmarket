package com.starsleap.townmarket.client;

import com.starsleap.townmarket.MarketVendor;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;

public final class MarketVendorRenderer extends HumanoidMobRenderer<
        MarketVendor,
        TownResidentRenderState,
        ResidentNpcModel
        > {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            TownMarketMod.MOD_ID,
            "textures/entity/market_vendor.png"
    );

    public MarketVendorRenderer(EntityRendererProvider.Context context) {
        super(context, new ResidentNpcModel(context.bakeLayer(ResidentNpcModel.LAYER)), 0.5F);
    }

    @Override
    public TownResidentRenderState createRenderState() {
        return new TownResidentRenderState();
    }

    @Override
    public void extractRenderState(MarketVendor vendor, TownResidentRenderState state, float partialTick) {
        super.extractRenderState(vendor, state, partialTick);
        state.useSkin(vendor.isTownPrincipal()
                ? NpcSkinProfiles.get(9, "a_jiu") : NpcSkinProfiles.get(9, "resident"));
    }

    @Override
    protected HumanoidModel.ArmPose getArmPose(MarketVendor vendor, HumanoidArm arm) {
        if (!vendor.getItemHeldByArm(arm).isEmpty()) {
            return HumanoidModel.ArmPose.ITEM;
        }
        return super.getArmPose(vendor, arm);
    }

    @Override
    public Identifier getTextureLocation(TownResidentRenderState state) {
        return state.skin.regalia() != null ? TEXTURE : NpcSkinTextures.texture(state.skin);
    }
}
