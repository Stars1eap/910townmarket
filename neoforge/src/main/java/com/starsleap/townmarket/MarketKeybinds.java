package com.starsleap.townmarket;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.sdl.SDLScancode;

@EventBusSubscriber(modid = TownMarketMod.MOD_ID, value = Dist.CLIENT)
public final class MarketKeybinds {
    private static final KeyMapping OPEN_MARKET = new KeyMapping(
            "key.townmarket910.open",
            SDLScancode.SDL_SCANCODE_I,
            KeyMapping.Category.MISC
    );

    private MarketKeybinds() {
    }

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(OPEN_MARKET);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        while (OPEN_MARKET.consumeClick()) {
            if (minecraft.player == null || minecraft.getConnection() == null) {
                continue;
            }
            // The server is authoritative: an unowned, revoked, or cross-world
            // terminal must never open the market, even if the client is modified.
            minecraft.getConnection().sendCommand("910 townmarket");
        }
    }
}

