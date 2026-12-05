package com.starsleap.townmarket.client;

final class UiMotion {
    private UiMotion() {
    }

    static float fadeIn(long startedAt, long durationMs) {
        float raw = Math.max(0.0F, Math.min(1.0F,
                (System.currentTimeMillis() - startedAt) / (float) durationMs));
        return 1.0F - (1.0F - raw) * (1.0F - raw);
    }

    static float pulse(long periodMs) {
        double phase = (System.currentTimeMillis() % periodMs) / (double) periodMs;
        return 0.5F + 0.5F * (float) Math.sin(phase * Math.PI * 2.0);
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
