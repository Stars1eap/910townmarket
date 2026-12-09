package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMod;
import com.starsleap.townmarket.TownRegion;
import com.starsleap.townmarket.TownRegionPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Non-interactive arrival plaque: four measured rows within a fixed-height HUD layer. */
@EventBusSubscriber(modid = TownMarketMod.MOD_ID, value = Dist.CLIENT)
public final class TownRegionHud {
    private static final int DURATION_MS = 3200;
    private static final int FADE_IN_MS = 340;
    private static final int FADE_OUT_MS = 640;
    private static final float TITLE_SCALE = 1.48f;
    private static final int HEIGHT = 70;
    private static final Component FRAME = Component.translatable("gui.townmarket910.region.frame");
    private static ClientLevel plaqueLevel;
    private static TownRegion region = TownRegion.NONE;
    private static long shownAt;

    private TownRegionHud() {}

    @SubscribeEvent
    public static void registerPayload(RegisterClientPayloadHandlersEvent event) {
        event.register(TownRegionPayload.TYPE, (payload, context) -> {
            region = payload.region();
            plaqueLevel = region == TownRegion.NONE ? null : Minecraft.getInstance().level;
            shownAt = Util.getMillis();
        });
    }

    @SubscribeEvent
    public static void registerLayer(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR,
                Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "region_plaque"), TownRegionHud::render);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    private static void clear() {
        region = TownRegion.NONE;
        plaqueLevel = null;
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        if (region == TownRegion.NONE) return;
        var minecraft = Minecraft.getInstance();
        long elapsed = Util.getMillis() - shownAt;
        if (plaqueLevel == null || minecraft.level != plaqueLevel || elapsed >= DURATION_MS) {
            clear();
            return;
        }
        float fade = Math.clamp(Math.min(elapsed / (float) FADE_IN_MS,
                (DURATION_MS - elapsed) / (float) FADE_OUT_MS), 0f, 1f);
        fade = fade * fade * (3f - 2f * fade);
        if (fade < 0.025f) return;

        Font font = minecraft.font;
        Component title = Component.translatable(region.translationKey()).withStyle(net.minecraft.ChatFormatting.BOLD);
        Component caption = Component.translatable(region.translationKey() + ".subtitle");
        int width = Math.max(156, 38 + Math.max(font.width(FRAME),
                Math.max((int) Math.ceil(font.width(title) * TITLE_SCALE), font.width(caption))));
        int maxHeight = graphics.guiHeight() / 2 - 20;
        float scale = Math.min(1f, Math.min((graphics.guiWidth() - 16f) / width, maxHeight / (float) HEIGHT));
        if (scale <= 0) return;
        float centerX = graphics.guiWidth() / 2f;
        float top = (graphics.guiHeight() / 2f - 14f - HEIGHT * scale) * 0.65f;
        int left = -width / 2, right = left + width;
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(centerX, top).scale(scale);
            graphics.fill(left + 2, 3, right + 2, HEIGHT + 3, color(0x080506, 115, fade));
            graphics.fill(left, 0, right, HEIGHT, color(0x17121B, 224, fade));
            border(graphics, left, right, 0, HEIGHT, color(0xB48657, 238, fade));
            border(graphics, left + 3, right - 3, 3, HEIGHT - 3, color(0x775844, 136, fade));
            for (int x : new int[]{left, right - 4}) {
                graphics.fill(x, 0, x + 4, 2, color(region.accent(), 255, fade));
                graphics.fill(x, HEIGHT - 2, x + 4, HEIGHT, color(region.accent(), 255, fade));
            }
            int ornament = color(0xE1BA7D, 255, fade);
            drawRow(graphics, font, FRAME, 9, 1f, ornament);
            drawRow(graphics, font, title, 24, TITLE_SCALE, color(region.accent(), 255, fade));
            drawRow(graphics, font, caption, 42, 1f, color(0xE9DAC7, 255, fade));
            drawRow(graphics, font, FRAME, 55, 1f, ornament);
        } finally {
            pose.popMatrix();
        }
    }

    private static void drawRow(GuiGraphicsExtractor graphics, Font font, Component text, int y, float scale, int color) {
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            int width = font.width(text);
            pose.translate(-width * scale / 2f, y).scale(scale);
            graphics.text(font, text, 0, 0, color, true);
        } finally {
            pose.popMatrix();
        }
    }

    private static void border(GuiGraphicsExtractor g, int left, int right, int top, int bottom, int color) {
        g.fill(left, top, right, top + 1, color);
        g.fill(left, bottom - 1, right, bottom, color);
        g.fill(left, top + 1, left + 1, bottom - 1, color);
        g.fill(right - 1, top + 1, right, bottom - 1, color);
    }

    private static int color(int rgb, int opacity, float fade) {
        return Math.round(opacity * fade) << 24 | rgb;
    }
}
