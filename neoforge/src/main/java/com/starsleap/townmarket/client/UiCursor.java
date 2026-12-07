package com.starsleap.townmarket.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.sdl.SDLMouse;

final class UiCursor {
    private static Screen sourceScreen;
    private static double pixelX;
    private static double pixelY;
    private static boolean pending;
    private static int ticksRemaining;

    private UiCursor() {
    }

    static void remember(Screen screen, double screenX, double screenY) {
        Minecraft minecraft = Minecraft.getInstance();
        var window = minecraft.getWindow();
        if (screen.width <= 0 || screen.height <= 0) {
            return;
        }
        pixelX = screenX * window.getWidth() / screen.width;
        pixelY = screenY * window.getHeight() / screen.height;
        sourceScreen = screen;
        pending = true;
        ticksRemaining = 12;
    }

    static void restoreAfterScreenChange() {
        if (!pending || sourceScreen == null) {
            return;
        }
        if (--ticksRemaining <= 0) {
            pending = false;
            sourceScreen = null;
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Screen current = minecraft.gui.screen();
        if (current == sourceScreen || !isMarketScreen(current)) {
            return;
        }
        SDLMouse.SDL_WarpMouseInWindow(
                minecraft.getWindow().handle(),
                (float) pixelX,
                (float) pixelY
        );
        minecraft.mouseHandler.resyncMousePosition();
        pending = false;
        sourceScreen = null;
    }

    static boolean isMarketScreen(Screen screen) {
        return screen instanceof MarketScreen
                || screen instanceof GuideScreen
                || screen instanceof TownPeopleScreen
                || screen instanceof TownJournalScreen
                || screen instanceof StageMapScreen
                || screen instanceof TeamManageScreen
                || screen instanceof TeamSetupScreen
                || screen instanceof AdminAmountScreen
                || screen instanceof VendorScreen
                || screen instanceof GuardDialogueScreen;
    }
}
