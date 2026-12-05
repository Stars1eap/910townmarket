package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;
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
    private static final int BASE_WIDTH = 620;
    private static final int MAX_HEIGHT = 360;
    private static final int HEADER = 46;
    private static final int FOOTER = 32;
    private static final int MAX_ROWS = 10;

    public GuideScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(
                menu,
                inventory,
                title,
                fitWidth(BASE_WIDTH, 16),
                fitHeight(guideHeight(menu, title), 16)
        );
    }

    @Override
    protected void init() {
        super.init();
    }

    private static int fitWidth(int preferred, int margin) {
        var window = Minecraft.getInstance().getWindow();
        return ResponsiveLayout.size(
                window.getGuiScaledWidth() - margin,
                preferred,
                680,
                84
        );
    }

    private static int fitHeight(int preferred, int margin) {
        var window = Minecraft.getInstance().getWindow();
        return Math.min(
                preferred,
                Math.max(1, window.getGuiScaledHeight() - margin)
        );
    }

    private static int guideHeight(TownMarketMenu menu, Component title) {
        int titleRows = titleRows(title);
        int rows = titleRows > 0 ? Math.min(titleRows, MAX_ROWS)
                : Math.min(entryCount(menu), MAX_ROWS);
        int content = Math.max(72, rows * 24 + 8);
        return Math.min(MAX_HEIGHT, HEADER + content + FOOTER);
    }

    private static int titleRows(Component title) {
        String value = title.getString();
        String marker = "|rows=";
        int index = value.indexOf(marker);
        if (index < 0) {
            return 0;
        }
        try {
            return Integer.parseInt(value.substring(index + marker.length()).trim());
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = leftPos;
        int y = layoutY();
        int layoutHeight = layoutHeight();
        int listTop = y + HEADER + 5;
        int footerTop = y + layoutHeight - FOOTER;
        graphics.fill(x, y, x + imageWidth, y + layoutHeight, 0xFFF5EDDE);
        graphics.fill(x, y, x + imageWidth, y + HEADER, 0xFF176B63);
        graphics.fill(x, y + HEADER, x + imageWidth, footerTop, 0xFFFFFCF5);
        graphics.fill(x, y + footerTop, x + imageWidth, y + imageHeight, 0xFFE4D8C0);
        graphics.fill(x, y + HEADER, x + imageWidth, y + HEADER + 2, 0xFF2A8C80);

        Font font = minecraft.font;
        text(graphics, font, "910菜市场手册", x + 10, y + 7, 0xFFFFFFFF);
        String chapter = menu.getSlot(4).getItem().isEmpty()
                ? ""
                : menu.getSlot(4).getItem().getHoverName().getString();
        text(graphics, font, trim(font, chapter, Math.max(80, imageWidth - 190)),
                x + 96, y + 7, 0xFFE7F7F3);
        String summary = summaryText();
        if (!summary.isBlank()) {
            text(graphics, font, trim(font, summary, imageWidth - 24),
                    x + 10, y + 27, 0xFFD8F1EC);
        }

        int count = Math.min(entryCount(), MAX_ROWS);
        int rowHeight = Math.max(
                17,
                Math.min(22, (footerTop - listTop - 4) / Math.max(1, count))
        );
        int shown = 0;
        int commandX = x + 34;
        int descriptionX = x + Math.max(180, imageWidth * 55 / 100);
        int commandWidth = Math.max(90, descriptionX - commandX - 8);
        int descriptionWidth = Math.max(60, x + imageWidth - 12 - descriptionX);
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
            graphics.fill(x + 8, rowY, x + imageWidth - 8, rowY + rowHeight - 2, background);
            graphics.fill(x + 8, rowY, x + 10, rowY + rowHeight - 2, 0xFFB79D6B);
            int stepX = x + 19;
            int stepY = rowY + rowHeight / 2 - 6;
            graphics.fill(stepX - 6, stepY - 5, stepX + 6, stepY + 7, 0xFF2A8C80);
            String step = String.valueOf(shown + 1);
            text(graphics, font, step, stepX - font.width(step) / 2, stepY,
                    0xFFFFFFFF);
            graphics.item(stack, x + 30, rowY + Math.max(0, (rowHeight - 17) / 2));
            String command = trim(font, stack.getHoverName().getString(), commandWidth);
            String description = "";
            List<Component> lore = lore(stack);
            if (!lore.isEmpty()) {
                description = trim(font, lore.getFirst().getString(), descriptionWidth);
            }
            text(graphics, font, command, commandX + 17, rowY + 6, 0xFF164E48);
            text(graphics, font, description, descriptionX, rowY + 6, 0xFF746858);
            if (shown + 1 < count) {
                graphics.fill(x + 19, rowY + rowHeight - 7, x + 20,
                        rowY + rowHeight, 0xFFB7D2CA);
            }
            if (inside(mouseX, mouseY, x + 8, rowY, imageWidth - 16, rowHeight - 2)) {
                graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
            shown++;
        }

        String page = pageText();
        if (!page.isBlank()) {
            int pageX = x + imageWidth - 172;
            text(graphics, font, trim(font, page, 76), pageX, y + 10, 0xFFD8F1EC);
        }

        int buttonY = y + layoutHeight - 26;
        drawActionButton(graphics, font, 45, x + 8, buttonY, 54, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 47, x + 66, buttonY, 54, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 51, x + imageWidth - 116, buttonY, 54, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 49, x + imageWidth - 58, buttonY, 54, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 53, x + imageWidth - 80, y + 4, 72, 20, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int layoutY = layoutY();
        int listTop = layoutY + HEADER + 5;
        int footerTop = layoutY + layoutHeight() - FOOTER;
        int count = Math.min(entryCount(), MAX_ROWS);
        int rowHeight = Math.max(
                17,
                Math.min(22, (footerTop - listTop - 4) / Math.max(1, count))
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
            if (inside(event.x(), event.y(), leftPos + 8, rowY,
                    imageWidth - 16, rowHeight - 2)) {
                clickButton(index);
                return true;
            }
            shown++;
        }

        int buttonY = layoutY + layoutHeight() - 26;
        if (inside(event.x(), event.y(), leftPos + 8, buttonY, 54, 20)) {
            clickButton(45);
            return true;
        }
        if (inside(event.x(), event.y(), leftPos + 66, buttonY, 54, 20)) {
            clickButton(47);
            return true;
        }
        if (inside(event.x(), event.y(), leftPos + imageWidth - 116, buttonY, 54, 20)) {
            clickButton(51);
            return true;
        }
        if (inside(event.x(), event.y(), leftPos + imageWidth - 58, buttonY, 54, 20)) {
            clickButton(49);
            return true;
        }
        if (inside(event.x(), event.y(), leftPos + imageWidth - 80, layoutY + 4, 72, 20)) {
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
        return entryCount(menu);
    }

    private int layoutHeight() {
        int content = Math.max(72, Math.min(entryCount(), MAX_ROWS) * 24 + 8);
        return Math.max(150, Math.min(imageHeight, HEADER + content + FOOTER));
    }

    private int layoutY() {
        return topPos + (imageHeight - layoutHeight()) / 2;
    }

    private static int entryCount(TownMarketMenu menu) {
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

    private String summaryText() {
        List<Component> lore = lore(menu.getSlot(4).getItem());
        for (Component line : lore) {
            String value = line.getString();
            if (!value.startsWith("第 ") && !value.startsWith("按从上到下")
                    && !value.startsWith("仅服务器")) {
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
            int mouseX,
            int mouseY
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
        text(
                graphics,
                font,
                trim(font, label, width - 25),
                x + 23,
                y + (height - 8) / 2,
                0xFFFFFFFF
        );
        if (hover) {
            graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
        }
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
