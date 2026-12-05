package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMod;
import com.starsleap.townmarket.TownMarketMenu;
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
        if (!(screen instanceof AbstractContainerScreen<?> containerScreen)
                || !(containerScreen.getMenu() instanceof TownMarketMenu menu)
                || isCustomScreen(screen)) {
            return;
        }
        String title = screen.getTitle().getString();
        if (title.startsWith("910菜市场 · 团队管理")) {
            if (Minecraft.getInstance().player != null) {
                event.setNewScreen(new TeamManageScreen(
                        menu,
                        Minecraft.getInstance().player.getInventory(),
                        screen.getTitle()
                ));
            }
            return;
        }
        if (title.startsWith("910菜市场 · 欢迎")) {
            if (Minecraft.getInstance().player != null) {
                event.setNewScreen(new TeamSetupScreen(
                        menu,
                        Minecraft.getInstance().player.getInventory(),
                        screen.getTitle()
                ));
            }
            return;
        }
        if (title.startsWith("910菜市场使用指南")) {
            if (Minecraft.getInstance().player != null) {
                event.setNewScreen(new GuideScreen(
                        menu,
                        Minecraft.getInstance().player.getInventory(),
                        screen.getTitle()
                ));
            }
            return;
        }
        if (title.startsWith("910菜市场 · 团队阶段")) {
            if (Minecraft.getInstance().player != null) {
                event.setNewScreen(new StageMapScreen(
                        menu,
                        Minecraft.getInstance().player.getInventory(),
                        screen.getTitle()
                ));
            }
            return;
        }
        if (!title.startsWith("910菜市场")) {
            return;
        }
        if (Minecraft.getInstance().player == null) {
            return;
        }
        event.setNewScreen(new MarketScreen(
                menu,
                Minecraft.getInstance().player.getInventory(),
                screen.getTitle()
        ));
    }

    private static boolean isCustomScreen(Screen screen) {
        return screen instanceof MarketScreen
                || screen instanceof GuideScreen
                || screen instanceof StageMapScreen
                || screen instanceof TeamManageScreen
                || screen instanceof TeamSetupScreen;
    }
}

