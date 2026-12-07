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
    private static final int WIDTH = 484;
    private static final int HEIGHT = 282;
    private static final int HEADER_HEIGHT = 39;
    private static final int RAIL_X = 12;
    private static final int RAIL_WIDTH = 108;
    private static final int PANEL_TOP = 50;
    private static final int PANEL_BOTTOM = HEIGHT - 12;
    private static final int LIST_X = 131;
    private static final int LIST_RIGHT = WIDTH - 12;
    private static final int LIST_TOP = PANEL_TOP + 43;
    private static final int LIST_HEIGHT = PANEL_BOTTOM - LIST_TOP;
    private static final int ROW_RIGHT = LIST_RIGHT - 9;
    private static final int TEXT_X = LIST_X + 31;
    private static final int TEXT_WIDTH = ROW_RIGHT - TEXT_X - 16;
    private static final int LINE_HEIGHT = 12;
    private static final int ROW_GAP = 4;
    private static final int BUTTON_HEIGHT = 24;
    private static final int SCROLL_STEP = 36;
    private static final int ACTION_INK = 0xFF326856;
    private static final int ADMIN_INK = 0xFF88531F;
    private static final List<Button> BUTTONS = List.of(
            new Button(45, RAIL_X + 7, 81, RAIL_WIDTH - 14),
            new Button(47, RAIL_X + 7, 110, RAIL_WIDTH - 14),
            new Button(51, RAIL_X + 7, 179, RAIL_WIDTH - 14),
            new Button(49, RAIL_X + 7, 208, RAIL_WIDTH - 14),
            new Button(53, WIDTH - 66, 8, 54)
    );
    private final long openedAt = System.currentTimeMillis();
    private ItemStack lastChapter = ItemStack.EMPTY;
    private long changedAt = openedAt;
    private int scroll;
    private int pressedSlot = -1;
    private long pressedAt;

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
        String page = pageLabel(chapter);
        boolean admin = !chapter.isEmpty() && page.isEmpty();
        float chapterReveal = UiMotion.fadeIn(changedAt, 175L);

        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        TownUi.frame(graphics, 0, 0, WIDTH, HEIGHT, HEADER_HEIGHT, false, openedAt);
        TownUi.seal(graphics, 13, 6, 27);
        graphics.text(font, "910 菜市场手册", 48, 15, TownUi.TEXT, false);
        drawNavigation(graphics, font, page, admin);
        drawChapter(graphics, font, chapter, chapterReveal, viewport, mouseX, mouseY);
        drawRows(graphics, font, rows, x, y, chapterReveal, mouseX, mouseY);
        for (Button button : BUTTONS) {
            drawButton(graphics, font, button, x, y, mouseX, mouseY);
        }
        graphics.pose().popMatrix();
    }

    private static void drawNavigation(GuiGraphicsExtractor graphics, Font font, String page, boolean admin) {
        TownUi.card(graphics, RAIL_X, PANEL_TOP, RAIL_WIDTH, PANEL_BOTTOM - PANEL_TOP,
                TownUi.DARK_PANEL, TownUi.DARK_LINE);
        graphics.text(font, admin ? "管理导航" : "章节导航", RAIL_X + 12, 62, TownUi.GOLD, false);
        if (!page.isEmpty()) {
            graphics.text(font, page, RAIL_X + (RAIL_WIDTH - font.width(page)) / 2, 141, TownUi.MUTED, false);
        }
        graphics.fill(RAIL_X + 9, 157, RAIL_X + RAIL_WIDTH - 9, 158, TownUi.DARK_LINE);
        graphics.text(font, "快捷入口", RAIL_X + 12, 164, TownUi.GOLD, false);
    }

    private static void drawChapter(GuiGraphicsExtractor graphics, Font font, ItemStack chapter,
                                    float reveal, UiViewport viewport, int mouseX, int mouseY) {
        int width = LIST_RIGHT - LIST_X;
        TownUi.card(graphics, LIST_X, PANEL_TOP, width, 35, TownUi.PAPER_SHADE, TownUi.PAPER_LINE);
        if (chapter.isEmpty()) {
            return;
        }
        TownUi.card(graphics, LIST_X + 7, PANEL_TOP + 6, 23, 23, TownUi.INDIGO, TownUi.COPPER);
        graphics.item(chapter, LIST_X + 10, PANEL_TOP + 9);
        graphics.fill(LIST_X + 37, PANEL_TOP + 32, LIST_X + 37 + Math.round((width - 45) * reveal),
                PANEL_TOP + 33, TownUi.COPPER);
        String heading = chapter.getHoverName().getString();
        List<FormattedCharSequence> title = font.split(Component.literal(heading), width - 45);
        int shown = Math.min(2, title.size());
        int y = PANEL_TOP + (32 - shown * LINE_HEIGHT) / 2 + 1;
        for (int line = 0; line < shown; line++) {
            graphics.text(font, title.get(line), LIST_X + 37, y + line * LINE_HEIGHT, TownUi.INK, false);
        }
        if (title.size() > shown && viewport.inside(mouseX, mouseY, LIST_X + 34, PANEL_TOP, width - 34, 35)) {
            graphics.setTooltipForNextFrame(Component.literal(heading), mouseX, mouseY);
        }
    }

    private void drawRows(GuiGraphicsExtractor graphics, Font font, List<Row> rows, double x, double y,
                          float reveal, int mouseX, int mouseY) {
        graphics.enableScissor(LIST_X, LIST_TOP, ROW_RIGHT, PANEL_BOTTOM);
        int top = LIST_TOP - scroll;
        boolean overList = inside(x, y, LIST_X, LIST_TOP, ROW_RIGHT - LIST_X, LIST_HEIGHT);
        float press = 1 - UiMotion.fadeIn(pressedAt, 220L);
        for (Row row : rows) {
            int cardHeight = row.height() - ROW_GAP;
            if (top + cardHeight > LIST_TOP && top < PANEL_BOTTOM) {
                boolean hover = overList && inside(x, y, LIST_X, top, ROW_RIGHT - LIST_X, cardHeight);
                drawRow(graphics, font, row, top, hover, reveal, row.slot() == pressedSlot ? press : 0);
                if (hover && inside(x, y, LIST_X + 5, top + 4, 21, 22)) {
                    graphics.setTooltipForNextFrame(font, row.stack(), mouseX, mouseY);
                }
            }
            top += row.height();
        }
        graphics.disableScissor();
        drawScrollbar(graphics, totalHeight(rows));
    }

    private static void drawRow(GuiGraphicsExtractor graphics, Font font, Row row, int y,
                                boolean hover, float reveal, float press) {
        int cardHeight = row.height() - ROW_GAP;
        int paper = hover ? TownUi.SELECTED : TownUi.PAPER_LIGHT;
        TownUi.card(graphics, LIST_X, y, ROW_RIGHT - LIST_X, cardHeight,
                UiMotion.blend(paper, TownUi.GOLD, 0.55F * press),
                hover || press > 0 ? TownUi.COPPER : TownUi.PAPER_LINE);
        graphics.fill(LIST_X + 1, y + 2, LIST_X + (hover ? 4 : 3), y + cardHeight - 2, row.accent());
        graphics.item(row.stack(), LIST_X + 8, y + 6);
        int lineY = y + 6;
        for (FormattedCharSequence line : row.title()) {
            graphics.text(font, line, TEXT_X, lineY, UiMotion.blend(TownUi.MUTED_INK, TownUi.INK, reveal), false);
            lineY += LINE_HEIGHT;
        }
        for (FormattedCharSequence line : row.description()) {
            graphics.text(font, line, TEXT_X, lineY + 2, TownUi.MUTED_INK, false);
            lineY += LINE_HEIGHT;
        }
        if (row.accent() != TownUi.PAPER_LINE) {
            int right = ROW_RIGHT - 8;
            int center = y + 12;
            graphics.fill(right - 3, center - 3, right - 2, center + 4, row.accent());
            graphics.fill(right - 2, center - 2, right - 1, center + 3, row.accent());
            graphics.fill(right - 1, center - 1, right, center + 2, row.accent());
        }
    }

    private void drawScrollbar(GuiGraphicsExtractor graphics, int totalHeight) {
        if (totalHeight <= LIST_HEIGHT) {
            return;
        }
        int thumb = Math.max(16, LIST_HEIGHT * LIST_HEIGHT / totalHeight);
        int thumbY = LIST_TOP + scroll * (LIST_HEIGHT - thumb) / (totalHeight - LIST_HEIGHT);
        graphics.fill(LIST_RIGHT - 4, LIST_TOP, LIST_RIGHT - 1, PANEL_BOTTOM, TownUi.PAPER_LINE);
        graphics.fill(LIST_RIGHT - 4, thumbY, LIST_RIGHT - 1, thumbY + thumb, TownUi.COPPER);
    }

    private void drawButton(GuiGraphicsExtractor graphics, Font font, Button button, double x, double y,
                            int mouseX, int mouseY) {
        ItemStack stack = menu.getSlot(button.slot()).getItem();
        if (stack.isEmpty()) {
            return;
        }
        boolean hover = button.contains(x, y);
        boolean primary = button.slot() == 47;
        TownUi.button(graphics, button.x(), button.y(), button.width(), BUTTON_HEIGHT, hover, primary, true);
        String label = stack.getHoverName().getString();
        if (button.slot() == 53) {
            graphics.text(font, label, button.x() + (button.width() - font.width(label)) / 2,
                    button.y() + (BUTTON_HEIGHT - font.lineHeight) / 2, TownUi.TEXT, false);
        } else {
            graphics.item(stack, button.x() + 5, button.y() + 4);
            graphics.text(font, font.plainSubstrByWidth(label, button.width() - 30), button.x() + 24,
                    button.y() + (BUTTON_HEIGHT - font.lineHeight) / 2, primary ? TownUi.INK : TownUi.TEXT, false);
        }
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
        if (inside(x, y, LIST_X, LIST_TOP, ROW_RIGHT - LIST_X, LIST_HEIGHT)) {
            chapter();
            List<Row> rows = rows(minecraft.font);
            int top = LIST_TOP - scroll;
            for (Row row : rows) {
                if (inside(x, y, LIST_X, top, ROW_RIGHT - LIST_X, row.height() - ROW_GAP)) {
                    if (!click(row.slot())) {
                        return false;
                    }
                    pressedSlot = row.slot();
                    pressedAt = System.currentTimeMillis();
                    return true;
                }
                top += row.height();
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0 || !viewport().inside(mouseX, mouseY, LIST_X, LIST_TOP, LIST_RIGHT - LIST_X, LIST_HEIGHT)) {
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
            int pageStep = LIST_HEIGHT - LINE_HEIGHT;
            scrollBy(event.key() == InputConstants.KEY_PAGEUP ? -pageStep : pageStep);
            return true;
        }
        return super.keyPressed(event);
    }

    private ItemStack chapter() {
        ItemStack chapter = menu.getSlot(4).getItem();
        if (!ItemStack.matches(lastChapter, chapter)) {
            lastChapter = chapter.copy();
            changedAt = System.currentTimeMillis();
            pressedSlot = -1;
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
            List<FormattedCharSequence> title = font.split(Component.literal(stack.getHoverName().getString()), TEXT_WIDTH);
            List<Component> lore = lore(stack);
            List<FormattedCharSequence> details = new ArrayList<>();
            for (Component line : lore) {
                details.addAll(font.split(Component.literal(line.getString()), TEXT_WIDTH));
            }
            int height = Math.max(28, 12 + (title.size() + details.size()) * LINE_HEIGHT) + ROW_GAP;
            rows.add(new Row(slot, stack, title, details, height, rowAccent(lore)));
        }
        clampScroll(totalHeight(rows));
        return rows;
    }

    private static int rowAccent(List<Component> lore) {
        String hint = lore.isEmpty() ? "" : lore.getLast().getString();
        if (hint.startsWith("管理员按钮")) {
            return ADMIN_INK;
        }
        return hint.startsWith("左键执行") ? ACTION_INK : TownUi.PAPER_LINE;
    }

    private static int totalHeight(List<Row> rows) {
        return rows.stream().mapToInt(Row::height).sum();
    }

    private void scrollBy(int amount) {
        chapter();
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
            return inside(mouseX, mouseY, x, y, width, BUTTON_HEIGHT);
        }
    }

    private record Row(int slot, ItemStack stack, List<FormattedCharSequence> title,
                       List<FormattedCharSequence> description, int height, int accent) {
    }
}
