package com.starsleap.townmarket;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = TownMarketMod.MOD_ID, value = Dist.CLIENT)
public final class ClientWindowTitle {
    private static String appliedTitle = "";

    private ClientWindowTitle() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        String configured = TownMarketMod.economyConfig().windowTitle;
        String title = configured == null || configured.isBlank()
                ? "910菜市场"
                : configured;
        if (title.equals(appliedTitle)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getWindow() != null) {
            minecraft.getWindow().setTitle(title);
            appliedTitle = title;
            TownMarketMod.LOGGER.info("Applied client window title: {}", title);
        }
    }
}

