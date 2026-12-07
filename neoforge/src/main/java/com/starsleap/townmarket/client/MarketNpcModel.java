package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

public final class MarketNpcModel extends HumanoidModel<HumanoidRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "market_npc"),
            "main"
    );

    private final ModelPart cape;

    public MarketNpcModel(ModelPart root) {
        super(root);
        cape = body.getChild("cape");
    }

    @Override
    public void setupAnim(HumanoidRenderState state) {
        super.setupAnim(state);
        ResidentNpcModel.animateCape(cape, state);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();
        root.getChild("head").addOrReplaceChild(
                "cap",
                CubeListBuilder.create()
                        .texOffs(64, 32)
                        .addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F,
                                new CubeDeformation(0.32F)),
                PartPose.offset(0.0F, -0.1F, -0.08F)
        );
        root.getChild("body").addOrReplaceChild(
                "cape",
                CubeListBuilder.create()
                        .texOffs(64, 16)
                        .addBox(-5.0F, 0.0F, 0.0F, 10.0F, 14.0F, 1.0F),
                PartPose.offset(0.0F, 0.25F, 2.35F)
        );
        root.getChild("body").addOrReplaceChild(
                "quiver",
                CubeListBuilder.create()
                        .texOffs(98, 32)
                        .addBox(-1.5F, -1.0F, 0.0F, 3.0F, 11.0F, 2.0F),
                PartPose.offsetAndRotation(1.0F, 0.0F, 2.05F, 0.0F, 0.0F, 0.3F)
        );
        return LayerDefinition.create(mesh, 128, 128);
    }
}
