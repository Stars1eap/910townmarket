package com.starsleap.townmarket.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class UiMotion {
    private UiMotion() {
    }

    static float fadeIn(long startedAt, long durationMs) {
        if (!enabled() || startedAt == 0L) {
            return 1.0F;
        }
        float raw = Math.max(0.0F, Math.min(1.0F,
                (System.currentTimeMillis() - startedAt) / (float) durationMs));
        return 1.0F - (1.0F - raw) * (1.0F - raw);
    }

    static boolean enabled() {
        Minecraft client = Minecraft.getInstance();
        return client == null || client.options.screenEffectScale().get() > 0.0;
    }

    static float pulse(long periodMs) {
        if (!enabled()) {
            return 0.5F;
        }
        double phase = (System.currentTimeMillis() % periodMs) / (double) periodMs;
        return 0.5F + 0.5F * (float) Math.sin(phase * Math.PI * 2.0);
    }

    static void headerGlint(GuiGraphicsExtractor graphics, int x, int y, int width, long openedAt) {
        if (!enabled() || openedAt == 0L) return;
        float progress = (System.currentTimeMillis() - openedAt) / 500.0F;
        if (progress < 0 || progress >= 1) return;
        int center = Math.round(progress * (width + 36)) - 18;
        for (int offset = -14; offset <= 14; offset += 2) {
            int start = Math.max(0, center + offset);
            int end = Math.min(width, center + offset + 2);
            if (end > start) {
                float shine = (1.0F - Math.abs(offset) / 16.0F) * 0.72F;
                graphics.fill(x + start, y, x + end, y + 2, alpha(0xFFFFD994, shine));
            }
        }
    }

    static int alpha(int color, float alpha) {
        int value = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
        return (color & 0x00FFFFFF) | (value << 24);
    }

    static int blend(int from, int to, float amount) {
        float value = Math.max(0.0F, Math.min(1.0F, amount));
        int a = Math.round(((from >>> 24) & 0xFF) * (1.0F - value)
                + ((to >>> 24) & 0xFF) * value);
        int r = Math.round(((from >> 16) & 0xFF) * (1.0F - value)
                + ((to >> 16) & 0xFF) * value);
        int g = Math.round(((from >> 8) & 0xFF) * (1.0F - value)
                + ((to >> 8) & 0xFF) * value);
        int b = Math.round((from & 0xFF) * (1.0F - value)
                + (to & 0xFF) * value);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
