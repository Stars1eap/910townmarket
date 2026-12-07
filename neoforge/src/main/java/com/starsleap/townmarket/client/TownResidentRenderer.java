package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownResident;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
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
        addLayer(new ItemInHandLayer<>(this));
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
        state.useSkin(NpcSkinProfiles.get(entity.skinVariant(), entity.npcType()));
        state.tavernDrinker = entity.npcType().equals("tavern_drinker");
        state.tavernAsleep = entity.npcType().equals("tavern_asleep");
        state.drinkPhase = (state.ageInTicks + Math.floorMod(entity.getId() * 23, 120)) % 120F;
    }

    @Override
    public Identifier getTextureLocation(TownResidentRenderState state) {
        return NpcSkinTextures.texture(state.skin);
    }
}
