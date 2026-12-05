package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

public final class GuideScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int[] ENTRY_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };
    private static final int VIRTUAL_WIDTH = 520;
    private static final int VIRTUAL_HEIGHT = 260;
    private static final int HEADER = 32;
    private static final int FOOTER = 34;
    private static final int MAX_ROWS = 10;

    public GuideScreen(
            TownMarketMenu menu,
            Inventory inventory,
            Component title
    ) {
        super(menu, inventory, title, VIRTUAL_WIDTH, VIRTUAL_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        float scale = uiScale();
        float originX = originX(scale);
        float originY = originY(scale);
        graphics.pose().pushMatrix();
        graphics.pose().translate(originX, originY);
        graphics.pose().scale(scale, scale);

        int footerTop = VIRTUAL_HEIGHT - FOOTER;
        graphics.fill(0, 0, VIRTUAL_WIDTH, VIRTUAL_HEIGHT, 0xFFF5EDDE);
        graphics.fill(0, 0, VIRTUAL_WIDTH, HEADER, 0xFF176B63);
        graphics.fill(0, HEADER, VIRTUAL_WIDTH, footerTop, 0xFFFFFCF5);
        graphics.fill(0, footerTop, VIRTUAL_WIDTH, VIRTUAL_HEIGHT, 0xFFE4D8C0);
        graphics.fill(0, HEADER, VIRTUAL_WIDTH, HEADER + 2, 0xFF2A8C80);

        Font font = minecraft.font;
        ItemStack chapterCard = menu.getSlot(4).getItem();
        String chapter = chapterCard.isEmpty()
                ? ""
                : chapterCard.getHoverName().getString();
        text(graphics, font, "910菜市场手册", 12, 11, 0xFFFFFFFF);
        text(graphics, font, trim(font, chapter, 240), 100, 11, 0xFFE7F7F3);
        String page = pageText();
        text(graphics, font, page, 330, 11, 0xFFD8F1EC);
        drawActionButton(graphics, font, 53, VIRTUAL_WIDTH - 66, 5, 58, 20,
                inverseX(mouseX), inverseY(mouseY));

        int count = Math.min(entryCount(), MAX_ROWS);
        int listTop = HEADER + 6;
        int rowHeight = Math.max(
                17,
                Math.min(36, (footerTop - listTop - 5) / Math.max(1, count))
        );
        int shown = 0;
        for (int index : ENTRY_SLOTS) {
            ItemStack stack = menu.getSlot(index).getItem();
            if (stack.isEmpty()) {
                continue;
            }
            if (shown >= count) {
                break;
            }
            int rowY = listTop + shown * rowHeight;
            int background = shown % 2 == 0 ? 0xFFF8F3EA : 0xFFFFFCF7;
            graphics.fill(8, rowY, VIRTUAL_WIDTH - 8, rowY + rowHeight - 2, background);
            graphics.fill(8, rowY, 10, rowY + rowHeight - 2, 0xFFB79D6B);

            int centerY = rowY + rowHeight / 2;
            int stepX = 22;
            graphics.fill(stepX - 7, centerY - 7, stepX + 7, centerY + 7, 0xFF2A8C80);
            String step = String.valueOf(shown + 1);
            text(graphics, font, step,
                    stepX - font.width(step) / 2,
                    centerY - 4,
                    0xFFFFFFFF);
            graphics.item(stack, 36, centerY - 8);

            String action = trim(font, stack.getHoverName().getString(), 205);
            String description = lore(stack).isEmpty()
                    ? ""
                    : trim(font, lore(stack).getFirst().getString(), 248);
            text(graphics, font, action, 58, centerY - 4, 0xFF164E48);
            text(graphics, font, description, 260, centerY - 4, 0xFF746858);

            if (shown + 1 < count) {
                graphics.fill(stepX, rowY + rowHeight - 6,
                        stepX + 1, rowY + rowHeight + 2, 0xFFB7D2CA);
            }
            double virtualMouseX = inverseX(mouseX);
            double virtualMouseY = inverseY(mouseY);
            if (inside(virtualMouseX, virtualMouseY, 8, rowY,
                    VIRTUAL_WIDTH - 16, rowHeight - 2)) {
                graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
            shown++;
        }

        int buttonY = VIRTUAL_HEIGHT - 27;
        drawActionButton(graphics, font, 45, 8, buttonY, 58, 20,
                inverseX(mouseX), inverseY(mouseY));
        drawActionButton(graphics, font, 47, 70, buttonY, 58, 20,
                inverseX(mouseX), inverseY(mouseY));
        drawActionButton(graphics, font, 51, 366, buttonY, 64, 20,
                inverseX(mouseX), inverseY(mouseY));
        drawActionButton(graphics, font, 49, 434, buttonY, 58, 20,
                inverseX(mouseX), inverseY(mouseY));
        graphics.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = inverseX(event.x());
        double y = inverseY(event.y());
        int listTop = HEADER + 6;
        int footerTop = VIRTUAL_HEIGHT - FOOTER;
        int count = Math.min(entryCount(), MAX_ROWS);
        int rowHeight = Math.max(
                17,
                Math.min(36, (footerTop - listTop - 5) / Math.max(1, count))
        );
        int shown = 0;
        for (int index : ENTRY_SLOTS) {
            if (menu.getSlot(index).getItem().isEmpty()) {
                continue;
            }
            if (shown >= count) {
                break;
            }
            int rowY = listTop + shown * rowHeight;
            if (inside(x, y, 8, rowY, VIRTUAL_WIDTH - 16, rowHeight - 2)) {
                clickButton(index);
                return true;
            }
            shown++;
        }

        int buttonY = VIRTUAL_HEIGHT - 27;
        if (inside(x, y, 8, buttonY, 58, 20)) {
            clickButton(45);
            return true;
        }
        if (inside(x, y, 70, buttonY, 58, 20)) {
            clickButton(47);
            return true;
        }
        if (inside(x, y, 366, buttonY, 64, 20)) {
            clickButton(51);
            return true;
        }
        if (inside(x, y, 434, buttonY, 58, 20)) {
            clickButton(49);
            return true;
        }
        if (inside(x, y, VIRTUAL_WIDTH - 66, 5, 58, 20)) {
            clickButton(53);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            onClose();
            return true;
        }
        hoveredSlot = null;
        return super.keyPressed(event);
    }

    private int entryCount() {
        int count = 0;
        for (int index : ENTRY_SLOTS) {
            if (!menu.getSlot(index).getItem().isEmpty()) {
                count++;
            }
        }
        return count;
    }

    private String pageText() {
        for (Component line : lore(menu.getSlot(4).getItem())) {
            String value = line.getString();
            if (value.startsWith("第 ")) {
                return value;
            }
        }
        return "";
    }

    private void clickButton(int index) {
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
        }
    }

    private void drawActionButton(
            GuiGraphicsExtractor graphics,
            Font font,
            int index,
            int x,
            int y,
            int width,
            int height,
            double mouseX,
            double mouseY
    ) {
        ItemStack stack = menu.getSlot(index).getItem();
        if (stack.isEmpty()) {
            return;
        }
        boolean hover = inside(mouseX, mouseY, x, y, width, height);
        graphics.fill(x, y, x + width, y + height,
                hover ? 0xFF2A8C80 : 0xFF176B63);
        graphics.item(stack, x + 4, y + (height - 16) / 2);
        String label = stack.getHoverName().getString();
        if (index == 49) {
            label = label.contains("返回") ? "返回" : "管理员";
        } else if (index == 51) {
            label = "任务";
        }
        text(graphics, font, trim(font, label, width - 25),
                x + 23, y + 6, 0xFFFFFFFF);
    }

    private float uiScale() {
        float widthScale = Math.max(0.1F, (width - 12.0F) / VIRTUAL_WIDTH);
        float heightScale = Math.max(0.1F, (height - 12.0F) / VIRTUAL_HEIGHT);
        return Math.min(1.35F, Math.min(widthScale, heightScale));
    }

    private float originX(float scale) {
        return (width - VIRTUAL_WIDTH * scale) / 2.0F;
    }

    private float originY(float scale) {
        return (height - VIRTUAL_HEIGHT * scale) / 2.0F;
    }

    private double inverseX(double mouseX) {
        float scale = uiScale();
        return (mouseX - originX(scale)) / scale;
    }

    private double inverseY(double mouseY) {
        float scale = uiScale();
        return (mouseY - originY(scale)) / scale;
    }

    private static List<Component> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private static String trim(Font font, String text, int width) {
        return font.plainSubstrByWidth(text, Math.max(8, width));
    }

    private static void text(
            GuiGraphicsExtractor graphics,
            Font font,
            String value,
            int x,
            int y,
            int color
    ) {
        graphics.text(font, value, x, y, color, false);
    }

    private static boolean inside(double x, double y, int rx, int ry, int rw, int rh) {
        return x >= rx && x < rx + rw && y >= ry && y < ry + rh;
    }
}
