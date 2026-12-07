package com.starsleap.townmarket.client;

import com.starsleap.townmarket.ModEntities;
import com.starsleap.townmarket.ModBlockEntities;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = TownMarketMod.MOD_ID, value = Dist.CLIENT)
public final class MarketEntityRenderers {
    private MarketEntityRenderers() {
    }

    @SubscribeEvent
    public static void clearSkinCacheOnReload(AddClientReloadListenersEvent event) {
        event.addListener(
                Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "npc_skins"),
                (ResourceManagerReloadListener) resources -> {
                    NpcSkinProfiles.clear();
                    NpcSkinTextures.clear();
                }
        );
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(MarketNpcModel.LAYER, MarketNpcModel::createLayer);
        event.registerLayerDefinition(ResidentNpcModel.LAYER, ResidentNpcModel::createLayer);
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(
                ModEntities.MARKET_VENDOR.get(),
                MarketVendorRenderer::new
        );
        event.registerEntityRenderer(
                ModEntities.MARKET_GUARD.get(),
                MarketGuardRenderer::new
        );
        event.registerEntityRenderer(
                ModEntities.TOWN_RESIDENT.get(),
                TownResidentRenderer::new
        );
        event.registerBlockEntityRenderer(ModBlockEntities.TOWN_EMBLEM.get(), TownEmblemRenderer::new);
        event.registerBlockEntityRenderer(
                ModBlockEntities.MARKET_BANNER.get(),
                MarketBannerRenderer::new
        );
        event.registerBlockEntityRenderer(
                ModBlockEntities.MARKET_STOCK_CHEST.get(),
                MarketStockChestRenderer::new
        );
    }
}
