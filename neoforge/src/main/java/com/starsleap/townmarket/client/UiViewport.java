package com.starsleap.townmarket.client;

import net.minecraft.client.input.MouseButtonEvent;

final class UiViewport {
    private static final float MARGIN = 12.0F;
    private static final float MAX_SCALE = 1.35F;

    private final int virtualWidth;
    private final int virtualHeight;
    private final float scale;
    private final float originX;
    private final float originY;

    private UiViewport(
            int screenWidth,
            int screenHeight,
            int virtualWidth,
            int virtualHeight
    ) {
        this.virtualWidth = virtualWidth;
        this.virtualHeight = virtualHeight;
        float widthScale = Math.max(0.1F, (screenWidth - MARGIN) / virtualWidth);
        float heightScale = Math.max(0.1F, (screenHeight - MARGIN) / virtualHeight);
        this.scale = Math.min(MAX_SCALE, Math.min(widthScale, heightScale));
        this.originX = (screenWidth - virtualWidth * scale) / 2.0F;
        this.originY = (screenHeight - virtualHeight * scale) / 2.0F;
    }

    static UiViewport fit(
            int screenWidth,
            int screenHeight,
            int virtualWidth,
            int virtualHeight
    ) {
        return new UiViewport(screenWidth, screenHeight, virtualWidth, virtualHeight);
    }

    int virtualWidth() {
        return virtualWidth;
    }

    int virtualHeight() {
        return virtualHeight;
    }

    float scale() {
        return scale;
    }

    float originX() {
        return originX;
    }

    float originY() {
        return originY;
    }

    double toVirtualX(double screenX) {
        return (screenX - originX) / scale;
    }

    double toVirtualY(double screenY) {
        return (screenY - originY) / scale;
    }

    MouseButtonEvent toVirtual(MouseButtonEvent event) {
        return new MouseButtonEvent(
                toVirtualX(event.x()),
                toVirtualY(event.y()),
                event.buttonInfo()
        );
    }

    boolean inside(
            double screenX,
            double screenY,
            int x,
            int y,
            int width,
            int height
    ) {
        double virtualX = toVirtualX(screenX);
        double virtualY = toVirtualY(screenY);
        return virtualX >= x && virtualX < x + width
                && virtualY >= y && virtualY < y + height;
    }
}
