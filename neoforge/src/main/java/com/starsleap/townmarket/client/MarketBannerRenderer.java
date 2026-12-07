package com.starsleap.townmarket.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.object.banner.BannerFlagModel;
import net.minecraft.client.model.object.banner.BannerModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BannerRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class MarketBannerRenderer extends BannerRenderer {
    private static final BannerPatternLayers BRANDED_PATTERNS = new BannerPatternLayers(List.of(
            new BannerPatternLayers.Layer(Holder.direct(new BannerPattern(
                    Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "market_910"),
                    "block.townmarket910.banner.market_910")), DyeColor.WHITE)
    ));

    private final SpriteGetter sprites;
    private final BannerModel support;
    private final BannerFlagModel cloth;

    public MarketBannerRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
        sprites = context.sprites();
        cloth = new BannerFlagModel(context.bakeLayer(ModelLayers.STANDING_BANNER_FLAG));
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("support", CubeListBuilder.create()
                .texOffs(44, 0).addBox(-11, -42, -1, 2, 42, 2)
                .texOffs(0, 42).addBox(-11, -44, -1, 22, 2, 2)
                .texOffs(0, 49).addBox(-11, -2, -1, 15, 2, 2), PartPose.ZERO);
        support = new BannerModel(LayerDefinition.create(mesh, 64, 64).bakeRoot());
    }

    @Override
    public void extractRenderState(BannerBlockEntity blockEntity, BannerRenderState state, float partialTick,
                                   Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        super.extractRenderState(blockEntity, state, partialTick, cameraPosition, crumblingOverlay);
        state.baseColor = DyeColor.BLUE;
        state.patterns = BRANDED_PATTERNS;
    }

    @Override
    public void submit(BannerRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.mulPose(state.transformation);
        var base = Sheets.BANNER_BASE;
        int overlay = OverlayTexture.NO_OVERLAY;
        collector.submitModel(support, Unit.INSTANCE, poseStack, state.lightCoords, overlay, -1, base, sprites, 0);
        collector.submitModel(cloth, state.phase, poseStack, state.lightCoords, overlay, -1, base, sprites, 0);
        submitPatterns(sprites, poseStack, collector, state.lightCoords, overlay, cloth, state.phase,
                true, state.baseColor, state.patterns);
        if (state.breakProgress != null) {
            var cracks = collector.order(state.patterns.layers().size() + 2);
            cracks.submitCrumblingOverlay(support, Unit.INSTANCE, poseStack, base.renderType(support.renderType()),
                    state.lightCoords, overlay, -1, state.breakProgress);
            cracks.submitCrumblingOverlay(cloth, state.phase, poseStack, base.renderType(cloth.renderType()),
                    state.lightCoords, overlay, -1, state.breakProgress);
        }
        poseStack.popPose();
    }
}
