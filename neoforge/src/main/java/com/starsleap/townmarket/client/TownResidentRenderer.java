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
    private static final Identifier[] TEXTURES = {
            texture("male_street"),
            texture("male_farmer"),
            texture("male_craftsman"),
            texture("male_elder"),
            texture("female_gardener"),
            texture("female_baker"),
            texture("female_elder"),
            texture("female_youth"),
            texture("male_miner"),
            texture("male_merchant"),
            texture("male_scholar"),
            texture("male_child"),
            texture("female_weaver"),
            texture("female_innkeeper"),
            texture("female_elder_blue"),
            texture("female_child")
    };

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
        state.specialQuestGiver = "special_quest_giver".equals(entity.npcType());
    }

    @Override
    public Identifier getTextureLocation(TownResidentRenderState state) {
        return TEXTURES[Math.floorMod(state.variant, TEXTURES.length)];
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(
                TownMarketMod.MOD_ID,
                "textures/entity/resident/" + name + ".png"
        );
    }
}
