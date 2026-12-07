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
import net.minecraft.util.Mth;

public final class ResidentNpcModel extends HumanoidModel<TownResidentRenderState> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "town_resident"),
            "main"
    );
    private final ModelPart skirt;
    private final ModelPart brim;
    private final ModelPart crown;
    private final ModelPart badge;
    private final ModelPart cape;
    private final ModelPart token;

    public ResidentNpcModel(ModelPart root) {
        super(root);
        skirt = body.getChild("skirt");
        brim = head.getChild("town_brim");
        crown = head.getChild("town_crown");
        badge = head.getChild("town_badge");
        cape = body.getChild("town_cape");
        token = body.getChild("town_token");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();
        root.getChild("body").addOrReplaceChild(
                "skirt",
                CubeListBuilder.create()
                        .texOffs(0, 36)
                        .addBox(-4.0F, 8.0F, -2.0F, 8.0F, 5.0F, 4.0F,
                                new CubeDeformation(0.18F)),
                PartPose.ZERO
        );
        PartDefinition head = root.getChild("head");
        head.addOrReplaceChild("town_brim", CubeListBuilder.create().texOffs(64, 4)
                .addBox(-6.0F, 0.0F, -5.0F, 12.0F, 2.0F, 10.0F), PartPose.offset(0.0F, -7.5F, 0.0F));
        head.addOrReplaceChild("town_crown", CubeListBuilder.create().texOffs(64, 48)
                .addBox(-4.0F, -4.0F, -4.0F, 8.0F, 4.0F, 8.0F), PartPose.offset(0.0F, -7.5F, 0.0F));
        head.addOrReplaceChild("town_badge", CubeListBuilder.create().texOffs(96, 48)
                .addBox(-6.0F, -3.5F, -1.0F, 12.0F, 7.0F, 1.0F), PartPose.ZERO);
        PartDefinition body = root.getChild("body");
        body.addOrReplaceChild("town_cape", CubeListBuilder.create().texOffs(64, 64)
                .addBox(-5.0F, 0.0F, 0.0F, 10.0F, 15.0F, 1.0F), PartPose.offset(0.0F, 0.25F, 2.35F));
        body.addOrReplaceChild("town_token", CubeListBuilder.create().texOffs(92, 64)
                .addBox(-6.0F, 0.0F, -1.0F, 12.0F, 10.0F, 1.0F), PartPose.offset(-1.7F, 8.5F, -2.22F));
        return LayerDefinition.create(mesh, NpcSkinTextures.ATLAS_SIZE, NpcSkinTextures.ATLAS_SIZE);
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
        if (state.tavernDrinker) {
            float sip = Mth.clamp(Math.min(state.drinkPhase, 28F - state.drinkPhase) / 7F, 0F, 1F);
            ModelPart arm = state.mainArm == net.minecraft.world.entity.HumanoidArm.LEFT ? leftArm : rightArm;
            arm.xRot = Mth.lerp(sip, arm.xRot, -1.85F);
            arm.yRot += (arm == rightArm ? 0.35F : -0.35F) * sip;
            head.xRot -= 0.17F * sip;
        } else if (state.tavernAsleep) {
            // Rotate around the hips; sibling parts do not inherit the torso transform.
            // Feet stay on the floor, while neck and shoulder anchors move with the torso.
            float slump = -0.33F + 0.025F * Mth.sin(state.ageInTicks * 0.09F);
            float sin = Mth.sin(slump);
            float cos = Mth.cos(slump);
            body.xRot = slump;
            body.y = 12.0F * (1.0F - cos);
            body.z = -12.0F * sin;
            followTorso(head, 0.0F, 0.0F, sin, cos);
            followTorso(leftArm, 2.0F, 0.0F, sin, cos);
            followTorso(rightArm, 2.0F, 0.0F, sin, cos);
            head.xRot = 0.55F + slump * 0.15F;
            head.yRot = -0.12F;
            head.zRot = 0.19F;
            leftArm.xRot = slump * 0.45F;
            rightArm.xRot = slump - 0.19F;
            leftArm.yRot = rightArm.yRot = 0.0F;
            leftArm.zRot = -0.08F;
            rightArm.zRot = 0.07F;
            leftLeg.xRot = rightLeg.xRot = 0.0F;
            leftLeg.yRot = rightLeg.yRot = 0.0F;
            leftLeg.zRot = rightLeg.zRot = 0.0F;
        }
        applyRegalia(state);
    }

    private void followTorso(ModelPart part, float y, float z, float sin, float cos) {
        part.y = body.y + y * cos - z * sin;
        part.z = body.z + y * sin + z * cos;
    }

    private void applyRegalia(TownResidentRenderState state) {
        String regalia = state.skin.regalia();
        boolean visible = regalia != null;
        brim.visible = visible;
        crown.visible = visible;
        badge.visible = visible;
        cape.visible = visible;
        token.visible = visible;
        if (!visible) {
            return;
        }

        brim.yScale = 0.54F;
        crown.xScale = 1.10F;
        crown.zScale = 1.10F;
        switch (regalia) {
            case "a_jiu" -> {
                brim.xScale = 1.02F;
                brim.zScale = 1.04F;
                crown.yScale = 1.12F;
                cape.xScale = 1.09F;
                cape.yScale = 1.16F;
            }
            case "blacksmith" -> {
                brim.xScale = 0.84F;
                brim.zScale = 0.93F;
                crown.yScale = 0.64F;
            }
            case "innkeeper" -> {
                brim.xScale = 0.79F;
                brim.zScale = 0.92F;
                crown.yScale = 0.81F;
            }
            case "guildmaster" -> {
                brim.xScale = 0.92F;
                brim.zScale = 0.96F;
                crown.yScale = 0.91F;
            }
            case "fisher" -> {
                brim.xScale = 1.13F;
                brim.zScale = 1.12F;
                brim.yScale = 0.42F;
                crown.yScale = 0.58F;
            }
            default -> {
                brim.xScale = 0.88F;
                brim.zScale = 0.96F;
                crown.yScale = 0.78F;
            }
        }
        badge.xScale = 0.43F;
        badge.yScale = crown.yScale * 0.38F;
        badge.zScale = 0.23F;
        badge.y = crown.y - 2.02F * crown.yScale;
        badge.z = -4.0F * crown.zScale - 0.08F;
        token.xScale = 0.27F;
        token.yScale = 0.25F;
        token.zScale = 0.22F;
        animateCape(cape, state);
    }

    static void animateCape(ModelPart cape, HumanoidRenderState state) {
        float stride = Mth.clamp(state.walkAnimationSpeed, 0.0F, 1.0F);
        float step = state.walkAnimationPos * 0.66F;
        float time = state.ageInTicks * 0.13F;
        cape.xRot = 0.09F + stride * (0.18F + 0.10F * Mth.cos(step)) + 0.028F * Mth.sin(time);
        cape.yRot = 0.016F * Mth.sin(time * 0.8F) + stride * 0.043F * Mth.sin(step);
        cape.zRot = 0.015F * Mth.cos(time) + stride * 0.037F * Mth.cos(step);
    }
}
