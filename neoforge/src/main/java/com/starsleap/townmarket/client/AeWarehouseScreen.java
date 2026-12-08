package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.component.ItemLore;

import static com.starsleap.townmarket.client.TownUi.*;

final class AeWarehouseScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int WIDTH = 366;
    private static final int HEIGHT = 273;
    private final long openedAt = net.minecraft.util.Util.getMillis();
    private UiViewport viewport;

    AeWarehouseScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void init() {
        super.init();
        viewport = UiViewport.fit(width, height, WIDTH, HEIGHT);
    }

    @Override protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) { }

    @Override public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        var font = minecraft.font;
        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        frame(graphics, 0, 0, WIDTH, HEIGHT, 37, true, openedAt);
        seal(graphics, 12, 6, 25);
        graphics.text(font, title, 46, 15, TEXT, false);
        button(graphics, font, "关闭", 302, 8, 50, 21, viewport.inside(mouseX, mouseY, 302, 8, 50, 21), false, true);
        for (int slot = 0; slot < 45; slot++) {
            var stack = menu.getSlot(slot).getItem();
            int x = 13 + slot % 9 * 38;
            int y = 44 + slot / 9 * 32;
            boolean hovered = viewport.inside(mouseX, mouseY, x, y, 34, 28);
            card(graphics, x, y, 34, 28, PAPER_LIGHT, hovered && !stack.isEmpty() ? BUY_INK : PAPER_LINE);
            if (stack.isEmpty()) continue;
            graphics.item(stack, x + 9, y + 6);
            if (hovered) graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
        }
        var summary = menu.getSlot(49).getItem();
        var details = summary.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines();
        if (details.size() >= 2) {
            graphics.text(font, font.plainSubstrByWidth(details.get(0).getString(), 335), 14, 208, MUTED_INK, false);
            graphics.text(font, font.plainSubstrByWidth(details.get(1).getString(), 335), 14, 222, INK, false);
        }
        control(graphics, mouseX, mouseY, 45, 13, 69, "上一页");
        control(graphics, mouseX, mouseY, 48, 99, 74, "刷新目录");
        graphics.text(font, summary.getHoverName(), 191, 246, INK, false);
        control(graphics, mouseX, mouseY, 52, 278, 74, "下一页");
        graphics.pose().popMatrix();
    }

    private void control(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int slot, int x, int width, String label) {
        if (menu.getSlot(slot).getItem().isEmpty()) return;
        button(graphics, minecraft.font, label, x, 239, width, 21,
                viewport.inside(mouseX, mouseY, x, 239, width, 21), false, false);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (viewport == null || minecraft.gameMode == null || event.button() != 0) return false;
        double x = event.x(), y = event.y();
        if (viewport.inside(x, y, 302, 8, 50, 21)) { onClose(); return true; }
        for (int slot = 0; slot < 45; slot++) {
            if (viewport.inside(x, y, 13 + slot % 9 * 38, 44 + slot / 9 * 32, 34, 28)) return click(slot);
        }
        if (viewport.inside(x, y, 13, 239, 69, 21)) return click(45);
        if (viewport.inside(x, y, 99, 239, 74, 21)) return click(48);
        if (viewport.inside(x, y, 278, 239, 74, 21)) return click(52);
        return super.mouseClicked(event, doubleClick);
    }

    private boolean click(int slot) {
        if (!menu.getSlot(slot).getItem().isEmpty()) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, slot);
        return true;
    }
}
