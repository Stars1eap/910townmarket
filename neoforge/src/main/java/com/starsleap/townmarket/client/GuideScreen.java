package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

public final class GuideScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int[] ENTRY_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };
    private static final int WIDTH = 520;
    private static final int HEIGHT = 296;
    private static final int LIST_TOP = 57;
    private static final int LIST_BOTTOM = 254;
    private static final int LIST_HEIGHT = LIST_BOTTOM - LIST_TOP;
    private static final int TEXT_X = 43;
    private static final int LINE_HEIGHT = 12;
    private static final int SCROLL_STEP = 36;
    private static final List<Button> BUTTONS = List.of(
            new Button(45, 12, 263, 86), new Button(47, 104, 263, 78),
            new Button(51, 332, 263, 80), new Button(49, 418, 263, 90),
            new Button(53, 443, 13, 65)
    );
    private ItemStack lastChapter = ItemStack.EMPTY;
    private long openedAt = System.currentTimeMillis();
    private long changedAt = openedAt;
    private int scroll;

    public GuideScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiViewport viewport = viewport();
        double x = viewport.toVirtualX(mouseX);
        double y = viewport.toVirtualY(mouseY);
        Font font = minecraft.font;
        ItemStack chapter = chapter();
        List<Row> rows = rows(font);
        float reveal = UiMotion.fadeIn(openedAt, 190L);
        float chapterReveal = UiMotion.fadeIn(changedAt, 175L);

        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        graphics.fill(2, 3, WIDTH + 2, HEIGHT + 3, UiMotion.alpha(0xFF071411, 0.56F * reveal));
        graphics.fill(0, 0, WIDTH, HEIGHT, UiMotion.blend(0xFF162522, 0xFFF1E9DB, reveal));
        graphics.fillGradient(0, 0, WIDTH, 48, 0xFF1C4038, 0xFF142F29);
        UiMotion.headerGlint(graphics, 0, 47, WIDTH, openedAt);
        graphics.fill(0, 48, WIDTH, 49, 0xFFC29D5E);
        if (!chapter.isEmpty()) {
            graphics.item(chapter, 14, 15);
        }
        graphics.text(font, "910 菜市场手册", 39, 10, 0xFFECDBB3, false);
        String heading = chapter.isEmpty() ? "" : chapter.getHoverName().getString();
        graphics.text(font, font.plainSubstrByWidth(heading, 292), 39, 26, 0xFFF8F6EF, false);
        if (inside(x, y, 39, 23, 295, 14) && font.width(heading) > 292) {
            graphics.setTooltipForNextFrame(Component.literal(heading), mouseX, mouseY);
        }
        String page = pageLabel(chapter);
        graphics.text(font, page, 427 - font.width(page), 20, 0xFFC9D9CF, false);
        graphics.fill(11, LIST_TOP, WIDTH - 11, LIST_BOTTOM, 0xFFFCF8EE);

        graphics.enableScissor(11, LIST_TOP, WIDTH - 11, LIST_BOTTOM);
        int rowY = LIST_TOP - scroll;
        for (Row row : rows) {
            if (rowY + row.height() > LIST_TOP && rowY < LIST_BOTTOM) {
                boolean hover = inside(x, y, 14, LIST_TOP, WIDTH - 35, LIST_HEIGHT)
                        && inside(x, y, 14, rowY, WIDTH - 35, row.height() - 2);
                drawRow(graphics, font, row, rowY, hover, chapterReveal);
            }
            rowY += row.height();
        }
        graphics.disableScissor();
        drawScrollbar(graphics, totalHeight(rows));
        for (Button button : BUTTONS) {
            drawButton(graphics, font, button, x, y, mouseX, mouseY);
        }
        graphics.pose().popMatrix();
    }

    private static void drawRow(GuiGraphicsExtractor graphics, Font font, Row row, int y,
                                boolean hover, float reveal) {
        int end = y + row.height() - 2;
        graphics.fill(14, y, WIDTH - 21, end, hover ? 0xFFEAEFE5 : 0xFFFCF8EE);
        graphics.fill(14, end, WIDTH - 21, end + 1, 0xFFE7DCCC);
        if (hover) {
            graphics.fill(14, y, 16, end, 0xFFAA8450);
        }
        graphics.item(row.stack(), 20, y + 6);
        int lineY = y + 6;
        for (FormattedCharSequence line : row.title()) {
            graphics.text(font, line, TEXT_X, lineY, UiMotion.blend(0xFFA6AB96, 0xFF1A4137, reveal), false);
            lineY += LINE_HEIGHT;
        }
        for (FormattedCharSequence line : row.description()) {
            graphics.text(font, line, TEXT_X, lineY + 2, UiMotion.blend(0xFFB3AE9B, 0xFF534C41, reveal), false);
            lineY += LINE_HEIGHT;
        }
    }

    private void drawScrollbar(GuiGraphicsExtractor graphics, int totalHeight) {
        if (totalHeight <= LIST_HEIGHT) {
            return;
        }
        int thumb = Math.max(16, LIST_HEIGHT * LIST_HEIGHT / totalHeight);
        int thumbY = LIST_TOP + scroll * (LIST_HEIGHT - thumb) / (totalHeight - LIST_HEIGHT);
        graphics.fill(WIDTH - 18, LIST_TOP, WIDTH - 14, LIST_BOTTOM, 0xFFE7DCCC);
        graphics.fill(WIDTH - 18, thumbY, WIDTH - 14, thumbY + thumb, 0xFF927652);
    }

    private void drawButton(GuiGraphicsExtractor graphics, Font font, Button button, double x, double y,
                            int mouseX, int mouseY) {
        ItemStack stack = menu.getSlot(button.slot()).getItem();
        if (stack.isEmpty()) {
            return;
        }
        boolean hover = button.contains(x, y);
        boolean headerButton = button.slot() == 53;
        int fill = headerButton ? (hover ? 0xFF46695A : 0xFF2D4F43) : (hover ? 0xFF345F51 : 0xFF244B40);
        graphics.fill(button.x(), button.y(), button.x() + button.width(), button.y() + 22, fill);
        graphics.item(stack, button.x() + 4, button.y() + 3);
        graphics.text(font, font.plainSubstrByWidth(stack.getHoverName().getString(), button.width() - 27),
                button.x() + 23, button.y() + 7, 0xFFF6F0E2, false);
        if (hover) {
            graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        UiViewport viewport = viewport();
        double x = viewport.toVirtualX(event.x());
        double y = viewport.toVirtualY(event.y());
        for (Button button : BUTTONS) {
            if (button.contains(x, y)) {
                return click(button.slot());
            }
        }
        if (inside(x, y, 14, LIST_TOP, WIDTH - 35, LIST_HEIGHT)) {
            int rowY = LIST_TOP - scroll;
            for (Row row : rows(minecraft.font)) {
                if (inside(x, y, 14, rowY, WIDTH - 35, row.height() - 2)) {
                    return click(row.slot());
                }
                rowY += row.height();
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        UiViewport viewport = viewport();
        if (scrollY == 0 || !inside(viewport.toVirtualX(mouseX), viewport.toVirtualY(mouseY),
                11, LIST_TOP, WIDTH - 22, LIST_HEIGHT)) {
            return false;
        }
        scrollBy(scrollY > 0 ? -SCROLL_STEP : SCROLL_STEP);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            onClose();
            return true;
        }
        if (event.isLeft() || event.isRight()) {
            return click(event.isLeft() ? 45 : 47);
        }
        if (event.isUp() || event.isDown()) {
            scrollBy(event.isUp() ? -SCROLL_STEP : SCROLL_STEP);
            return true;
        }
        if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN) {
            scrollBy(event.key() == InputConstants.KEY_PAGEUP ? -LIST_HEIGHT : LIST_HEIGHT);
            return true;
        }
        return super.keyPressed(event);
    }

    private ItemStack chapter() {
        ItemStack chapter = menu.getSlot(4).getItem();
        if (!ItemStack.matches(lastChapter, chapter)) {
            lastChapter = chapter.copy();
            changedAt = System.currentTimeMillis();
            scroll = 0;
        }
        return chapter;
    }

    private List<Row> rows(Font font) {
        List<Row> rows = new ArrayList<>();
        for (int slot : ENTRY_SLOTS) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (stack.isEmpty()) {
                continue;
            }
            int textWidth = WIDTH - TEXT_X - 29;
            List<FormattedCharSequence> title = font.split(Component.literal(stack.getHoverName().getString()), textWidth);
            List<FormattedCharSequence> details = new ArrayList<>();
            for (Component line : lore(stack)) {
                details.addAll(font.split(Component.literal(line.getString()), textWidth));
            }
            rows.add(new Row(slot, stack, title, details, Math.max(28, 12 + (title.size() + details.size()) * LINE_HEIGHT)));
        }
        clampScroll(totalHeight(rows));
        return rows;
    }

    private static int totalHeight(List<Row> rows) {
        return rows.stream().mapToInt(Row::height).sum();
    }

    private void scrollBy(int amount) {
        int total = totalHeight(rows(minecraft.font));
        scroll += amount;
        clampScroll(total);
    }

    private void clampScroll(int total) {
        scroll = Math.clamp(scroll, 0, Math.max(0, total - LIST_HEIGHT));
    }

    private boolean click(int slot) {
        if (minecraft.gameMode == null || menu.getSlot(slot).getItem().isEmpty()) {
            return false;
        }
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, slot);
        return true;
    }

    private static String pageLabel(ItemStack stack) {
        return lore(stack).stream().map(Component::getString).filter(line -> line.startsWith("第 "))
                .findFirst().orElse("");
    }

    private static List<Component> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private static boolean inside(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, WIDTH, HEIGHT);
    }

    private record Button(int slot, int x, int y, int width) {
        boolean contains(double mouseX, double mouseY) {
            return inside(mouseX, mouseY, x, y, width, 22);
        }
    }

    private record Row(int slot, ItemStack stack, List<FormattedCharSequence> title,
                       List<FormattedCharSequence> description, int height) {
    }
}
