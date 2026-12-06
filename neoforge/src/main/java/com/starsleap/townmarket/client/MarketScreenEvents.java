package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMenu;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = TownMarketMod.MOD_ID, value = Dist.CLIENT)
public final class MarketScreenEvents {
    private MarketScreenEvents() {
    }

    @SubscribeEvent
    public static void onMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (UiCursor.isMarketScreen(event.getScreen())) {
            UiCursor.remember(
                    event.getScreen(),
                    event.getMouseX(),
                    event.getMouseY()
            );
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        UiCursor.restoreAfterScreenChange();
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        Screen screen = event.getNewScreen();
        var player = Minecraft.getInstance().player;
        if (player != null && screen instanceof AbstractContainerScreen<?> container
                && container.getMenu() instanceof TownMarketMenu menu && !UiCursor.isMarketScreen(screen)) {
            event.setNewScreen(MarketScreens.createScreen(menu, player.getInventory(), screen.getTitle()));
        }
    }
}
