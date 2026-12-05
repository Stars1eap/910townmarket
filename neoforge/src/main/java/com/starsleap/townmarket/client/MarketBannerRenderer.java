package com.starsleap.townmarket.client;

import com.starsleap.townmarket.MarketBannerBlockEntity;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BannerRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class MarketBannerRenderer extends BannerRenderer {
    private static final BannerPatternLayers BRANDED_PATTERNS = new BannerPatternLayers(List.of(
            new BannerPatternLayers.Layer(
                    Holder.direct(new BannerPattern(
                            Identifier.withDefaultNamespace("border"),
                            "block.minecraft.banner.border"
                    )),
                    DyeColor.YELLOW
            ),
            new BannerPatternLayers.Layer(
                    Holder.direct(new BannerPattern(
                            Identifier.fromNamespaceAndPath(
                                    TownMarketMod.MOD_ID,
                                    "market_910"
                            ),
                            "block.townmarket910.banner.market_910"
                    )),
                    DyeColor.YELLOW
            )
    ));

    public MarketBannerRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void extractRenderState(
            net.minecraft.world.level.block.entity.BannerBlockEntity blockEntity,
            BannerRenderState renderState,
            float partialTick,
            Vec3 cameraPosition,
            ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        super.extractRenderState(
                blockEntity,
                renderState,
                partialTick,
                cameraPosition,
                crumblingOverlay
        );
        renderState.baseColor = DyeColor.BLUE;
        renderState.patterns = BRANDED_PATTERNS;
    }
}
