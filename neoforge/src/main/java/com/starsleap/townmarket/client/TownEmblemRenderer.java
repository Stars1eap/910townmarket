package com.starsleap.townmarket.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.starsleap.townmarket.TownEmblemBlockEntity;
import com.starsleap.townmarket.TownEmblemTile;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

public final class TownEmblemRenderer implements BlockEntityRenderer<TownEmblemBlockEntity, TownEmblemRenderer.State> {
    private static final RenderType STANDARD = renderType("town_emblem");
    private static final RenderType SEAL = renderType("town_emblem_seal");

    private static RenderType renderType(String path) {
        return RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "textures/block/" + path + ".png"));
    }

    public TownEmblemRenderer(BlockEntityRendererProvider.Context context) {}

    public static final class State extends BlockEntityRenderState {
        Direction front;
        TownEmblemTile tile;
        boolean seal;
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(TownEmblemBlockEntity entity, State state, float partialTick, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, camera, overlay);
        state.front = entity.getBlockState().getValue(BlockStateProperties.FACING);
        state.tile = entity.tile();
        state.seal = entity.seal();
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        Direction front = state.front;
        Direction right = TownEmblemTile.right(front), down = TownEmblemTile.down(front);
        TownEmblemTile tile = state.tile;
        int light = state.lightCoords;
        collector.submitCustomGeometry(pose, state.seal ? SEAL : STANDARD, (matrix, vertices) -> {
            vertex(vertices, matrix, front, right, down, -0.5f, 0.5f, tile.u0(), tile.v1(), light);
            vertex(vertices, matrix, front, right, down, 0.5f, 0.5f, tile.u1(), tile.v1(), light);
            vertex(vertices, matrix, front, right, down, 0.5f, -0.5f, tile.u1(), tile.v0(), light);
            vertex(vertices, matrix, front, right, down, -0.5f, -0.5f, tile.u0(), tile.v0(), light);
        });
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose matrix, Direction front, Direction right, Direction down,
            float x, float y, float u, float v, int light) {
        float offset = 0.44f;
        out.addVertex(matrix, 0.5f + x * right.getStepX() + y * down.getStepX() - offset * front.getStepX(),
                0.5f + x * right.getStepY() + y * down.getStepY() - offset * front.getStepY(),
                0.5f + x * right.getStepZ() + y * down.getStepZ() - offset * front.getStepZ())
                .setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(matrix, front.getStepX(), front.getStepY(), front.getStepZ());
    }
}
