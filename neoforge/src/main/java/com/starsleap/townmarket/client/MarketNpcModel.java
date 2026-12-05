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
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

public final class MarketNpcModel extends HumanoidModel<HumanoidRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "market_npc"),
            "main"
    );

    public MarketNpcModel(net.minecraft.client.model.geom.ModelPart root) {
        super(root);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();
        root.getChild("head").addOrReplaceChild(
                "cap",
                CubeListBuilder.create()
                        .texOffs(64, 32)
                        .addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F,
                                new CubeDeformation(0.18F)),
                PartPose.offset(0.0F, -0.15F, -0.08F)
        );
        root.getChild("head").addOrReplaceChild(
                "cap_emblem",
                CubeListBuilder.create()
                        .texOffs(98, 32)
                        .addBox(
                                -5.5F,
                                -6.8F,
                                -4.48F,
                                11.0F,
                                4.4F,
                                0.04F,
                                java.util.Set.of(net.minecraft.core.Direction.NORTH)
                        ),
                PartPose.ZERO
        );
        root.getChild("head").addOrReplaceChild(
                "cap_brim",
                CubeListBuilder.create()
                        .texOffs(64, 0)
                        .addBox(-4.5F, -1.35F, -5.25F, 9.0F, 0.4F, 1.25F),
                PartPose.ZERO
        );
        root.getChild("body").addOrReplaceChild(
                "cape",
                CubeListBuilder.create()
                        .texOffs(64, 16)
                        .addBox(-4.0F, 0.0F, 2.35F, 8.0F, 14.0F, 0.35F),
                PartPose.ZERO
        );
        root.getChild("body").addOrReplaceChild(
                "cape_mark",
                CubeListBuilder.create()
                        .texOffs(54, 19)
                        .addBox(
                                -6.0F,
                                4.0F,
                                2.72F,
                                12.0F,
                                6.0F,
                                0.02F,
                                java.util.Set.of(net.minecraft.core.Direction.SOUTH)
                        ),
                PartPose.ZERO
        );
        return LayerDefinition.create(mesh, 128, 128);
    }
}
