package com.starsleap.townmarket.client;

import com.starsleap.townmarket.MarketGuard;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.HumanoidArm;

public final class MarketGuardRenderer extends HumanoidMobRenderer<
        MarketGuard,
        HumanoidRenderState,
        MarketNpcModel
        > {
    private static final ContextKey<Identifier> SKIN = new ContextKey<>(
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "guard_skin")
    );
    private static final Identifier[] GUARDS = textures("guard");
    private static final Identifier[] ARCHERS = textures("archer");

    private static Identifier[] textures(String role) {
        var skins = new Identifier[4];
        for (int i = 0; i < skins.length; i++) {
            skins[i] = Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID,
                    "textures/entity/market_" + role + (i == 0 ? "" : "_" + i) + ".png");
        }
        return skins;
    }

    public MarketGuardRenderer(EntityRendererProvider.Context context) {
        super(context, new MarketNpcModel(context.bakeLayer(MarketNpcModel.LAYER)), 0.5F);
    }

    @Override
    public HumanoidRenderState createRenderState() {
        return new HumanoidRenderState();
    }

    @Override
    protected HumanoidModel.ArmPose getArmPose(MarketGuard guard, HumanoidArm arm) {
        if (guard.isUsingItem() && guard.holdsGuardBow() && arm == guard.getMainArm()) {
            return HumanoidModel.ArmPose.BOW_AND_ARROW;
        }
        if (!guard.getItemHeldByArm(arm).isEmpty()) {
            return HumanoidModel.ArmPose.ITEM;
        }
        return super.getArmPose(guard, arm);
    }

    @Override
    public void extractRenderState(MarketGuard guard, HumanoidRenderState state, float partialTick) {
        super.extractRenderState(guard, state, partialTick);
        state.setRenderData(SKIN, (guard.holdsGuardBow() ? ARCHERS : GUARDS)[guard.skinVariant()]);
    }

    @Override
    public Identifier getTextureLocation(HumanoidRenderState state) {
        var skin = state.getRenderData(SKIN);
        return skin == null ? GUARDS[0] : skin;
    }
}
