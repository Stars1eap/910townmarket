package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMod;
import com.starsleap.townmarket.TownResident;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

public final class TownResidentRenderer extends HumanoidMobRenderer<
        TownResident,
        TownResidentRenderState,
        ResidentNpcModel
        > {
    public TownResidentRenderer(EntityRendererProvider.Context context) {
        super(
                context,
                new ResidentNpcModel(context.bakeLayer(ResidentNpcModel.LAYER)),
                0.5F
        );
    }

    @Override
    public TownResidentRenderState createRenderState() {
        return new TownResidentRenderState();
    }

    @Override
    public void extractRenderState(
            TownResident entity,
            TownResidentRenderState state,
            float partialTick
    ) {
        super.extractRenderState(entity, state, partialTick);
        state.variant = entity.variant();
        state.female = TownResident.isFemaleVariant(state.variant);
        state.child = TownResident.isChildVariant(state.variant);
        state.elder = TownResident.isElderVariant(state.variant);
        state.specialQuestGiver = entity.entityTags().contains(TownResident.SPECIAL_TAG);
        NpcSkinProfile profile = NpcSkinProfiles.get(
                state.variant,
                state.specialQuestGiver
        );
        state.widthScale = profile.widthScale();
        state.bodyTilt = profile.bodyTilt();
    }

    @Override
    public Identifier getTextureLocation(TownResidentRenderState state) {
        return NpcSkinTextures.texture(state.variant, state.specialQuestGiver);
    }
}
