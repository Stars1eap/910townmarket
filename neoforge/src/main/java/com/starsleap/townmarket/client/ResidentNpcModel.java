package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;

public final class ResidentNpcModel extends HumanoidModel<TownResidentRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "town_resident"),
            "main"
    );
    private final net.minecraft.client.model.geom.ModelPart skirt;

    public ResidentNpcModel(net.minecraft.client.model.geom.ModelPart root) {
        super(root);
        this.skirt = root.getChild("body").getChild("skirt");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();
        root.getChild("body").addOrReplaceChild(
                "skirt",
                CubeListBuilder.create()
                        .texOffs(16, 20)
                        .addBox(-4.25F, 7.5F, -2.15F, 8.5F, 5.0F, 4.3F),
                PartPose.ZERO
        );
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(TownResidentRenderState state) {
        super.setupAnim(state);
        skirt.visible = state.female;
        float width = state.widthScale <= 0.0F ? 1.0F : state.widthScale;
        body.xScale = width;
        leftArm.xScale = width * 0.96F;
        rightArm.xScale = width * 0.96F;
        leftLeg.xScale = width;
        rightLeg.xScale = width;
        if (state.elder) {
            body.xRot += state.bodyTilt;
            head.xRot -= state.bodyTilt * 0.55F;
        }
    }
}
