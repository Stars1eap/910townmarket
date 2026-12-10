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

import java.util.List;

final class TownJournalScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int WIDTH = 470;
    private static final int HEIGHT = 272;
    private static final int HEADER_HEIGHT = 39;
    private static final int FIRST_PAGE = 10;
    private static final int LAST_PAGE = 18;
    private static final int CLAIM = 19;
    private static final int LAST_ACTION = 22;
    private static final int CLOSE_X = WIDTH - 66;
    private static final int CLOSE_Y = 8;
    private static final int CLOSE_WIDTH = 54;
    private static final int CLOSE_HEIGHT = 24;
    private static final int PAGE_X = 12;
    private static final int PAGE_RIGHT = WIDTH - 12;
    private static final int PAGE_TOP = 117;
    private static final int PAGE_BOTTOM = HEIGHT - 12;
    private static final int NAV_Y = 51;
    private static final int NAV_GAP = 6;
    private static final int NAV_HEIGHT = 32;
    private static final int NAV_COLUMNS = 6;
    private static final int NAV_WIDTH = (PAGE_RIGHT - PAGE_X - (NAV_COLUMNS - 1) * NAV_GAP) / NAV_COLUMNS;
    private static int buttonY(int slot) {
        return NAV_Y + (slot - FIRST_PAGE) / NAV_COLUMNS * (NAV_HEIGHT + 1);
    }
    private static final int TEXT_LEFT = PAGE_X + 24;
    private static final int TEXT_RIGHT = PAGE_RIGHT - 19;
    private static final int TEXT_TOP = 161;
    private static final int TEXT_BOTTOM = PAGE_BOTTOM - 12;
    private static final int TEXT_HEIGHT = TEXT_BOTTOM - TEXT_TOP;
    private static final int LINE_PITCH = 13;
    private static final int PARAGRAPH_GAP = 8;
    private final long openedAt = System.currentTimeMillis();
    private long closedAt;
    private long pageChangedAt;
    private long hoverChangedAt;
    private int renderedPage;
    private int focusedPage = FIRST_PAGE;
    private int hoveredPage = -1;
    private int scroll;
    private int contentHeight;

    TownJournalScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiViewport layout = viewport();
        Font font = minecraft.font;
        ItemStack page = menu.getSlot(4).getItem();
        int activePage = activePage(page);
        if (activePage != renderedPage) {
            renderedPage = activePage;
            focusedPage = activePage;
            scroll = 0;
            pageChangedAt = System.currentTimeMillis();
        }
        int hovered = tabAt(layout, mouseX, mouseY);
        if (hovered != hoveredPage) {
            hoveredPage = hovered;
            hoverChangedAt = System.currentTimeMillis();
        }

        graphics.pose().pushMatrix();
        graphics.pose().translate(layout.originX(), layout.originY());
        graphics.pose().scale(layout.scale(), layout.scale());
        TownUi.frame(graphics, 0, 0, WIDTH, HEIGHT, HEADER_HEIGHT, true, openedAt);
        TownUi.seal(graphics, 13, 6, 27);
        graphics.text(font, title.getString().equals("townmarket910:terminal_home") ? "910 菜市场 · 终端" : "910 镇务手册",
                48, 15, TownUi.TEXT, false);
        boolean closeHover = layout.inside(mouseX, mouseY, CLOSE_X, CLOSE_Y, CLOSE_WIDTH, CLOSE_HEIGHT);
        TownUi.button(graphics, font, "关闭", CLOSE_X, CLOSE_Y, CLOSE_WIDTH, CLOSE_HEIGHT,
                closeHover, false, closedAt == 0);
        drawPage(graphics, font, page, layout, mouseX, mouseY);
        drawTabs(graphics, font, activePage, mouseX, mouseY);

        float reveal = UiMotion.fadeIn(openedAt, 230L);
        float exit = closedAt == 0 ? 0.0F : UiMotion.fadeIn(closedAt, 145L);
        if (reveal < 1 || exit > 0) {
            graphics.nextStratum();
            graphics.fill(0, 0, WIDTH, HEIGHT, UiMotion.alpha(TownUi.DARK,
                    Math.min(0.86F, (1 - reveal) * 0.65F + exit * 0.86F)));
        }
        graphics.pose().popMatrix();
    }

    private void drawTabs(GuiGraphicsExtractor graphics, Font font, int activePage, int mouseX, int mouseY) {
        float hoverProgress = UiMotion.fadeIn(hoverChangedAt, 140L);
        for (int slot = FIRST_PAGE; slot <= LAST_ACTION; slot++) {
            ItemStack option = menu.getSlot(slot).getItem();
            if (option.isEmpty()) {
                continue;
            }
            int x = buttonX(slot);
            int y = buttonY(slot);
            boolean selected = slot == activePage;
            boolean hover = slot == hoveredPage && closedAt == 0;
            int background = selected ? TownUi.PAPER_LIGHT : TownUi.INDIGO;
            if (hover && !selected) {
                background = UiMotion.blend(background, TownUi.INDIGO_HOVER, hoverProgress);
            }
            TownUi.card(graphics, x, y, NAV_WIDTH, NAV_HEIGHT, background,
                    selected || hover ? TownUi.COPPER : TownUi.DARK_LINE);
            if (selected) {
                float reveal = UiMotion.fadeIn(pageChangedAt, 175L);
                graphics.fill(x + 2, y + 1, x + 2 + Math.round((NAV_WIDTH - 4) * reveal), y + 3,
                        TownUi.GOLD);
                graphics.fill(x + 1, y + NAV_HEIGHT - 1, x + NAV_WIDTH - 1, y + NAV_HEIGHT + 1,
                        TownUi.PAPER_LIGHT);
            }
            graphics.item(option, x + 6, y + 8);
            String label = option.getHoverName().getString();
            int textWidth = NAV_WIDTH - 31;
            List<FormattedCharSequence> lines = font.split(Component.literal(label), textWidth);
            int count = Math.min(2, lines.size());
            int top = y + (NAV_HEIGHT - count * LINE_PITCH) / 2 + 2;
            for (int line = 0; line < count; line++) {
                graphics.text(font, lines.get(line), x + 26, top + line * LINE_PITCH,
                        selected ? TownUi.INK : TownUi.TEXT, false);
            }
            if (hover && lines.size() > count) {
                graphics.setTooltipForNextFrame(Component.literal(label), mouseX, mouseY);
            }
        }
    }

    private void drawPage(GuiGraphicsExtractor graphics, Font font, ItemStack page,
                          UiViewport layout, int mouseX, int mouseY) {
        TownUi.card(graphics, PAGE_X, PAGE_TOP, PAGE_RIGHT - PAGE_X, PAGE_BOTTOM - PAGE_TOP,
                TownUi.PAPER_LIGHT, TownUi.PAPER_LINE);
        int bindingX = PAGE_X + 10;
        graphics.fillGradient(PAGE_X + 1, PAGE_TOP + 1, bindingX, PAGE_BOTTOM - 1,
                TownUi.PAPER_SHADE, TownUi.PAPER_LINE);
        graphics.fill(bindingX, PAGE_TOP + 1, bindingX + 1, PAGE_BOTTOM - 1, TownUi.PAPER_LINE);
        if (page.isEmpty()) {
            contentHeight = 0;
            scroll = 0;
            return;
        }
        drawPageTitle(graphics, font, page, layout, mouseX, mouseY);
        ItemLore lore = page.get(DataComponents.LORE);
        List<List<FormattedCharSequence>> paragraphs = lore == null ? List.of() : lore.lines().stream()
                .map(paragraph -> font.split(paragraph, TEXT_RIGHT - TEXT_LEFT)).toList();
        contentHeight = paragraphs.stream().mapToInt(lines -> lines.size() * LINE_PITCH + PARAGRAPH_GAP).sum();
        contentHeight = Math.max(0, contentHeight - PARAGRAPH_GAP);
        scroll = Math.clamp(scroll, 0, maxScroll());

        float turn = UiMotion.fadeIn(pageChangedAt, 175L);
        int lineY = TEXT_TOP - scroll + Math.round((1 - turn) * 5);
        int color = UiMotion.alpha(TownUi.INK, turn);
        graphics.enableScissor(TEXT_LEFT - 7, TEXT_TOP, TEXT_RIGHT, TEXT_BOTTOM);
        for (List<FormattedCharSequence> paragraph : paragraphs) {
            if (!paragraph.isEmpty()) {
                graphics.fill(TEXT_LEFT - 6, lineY + 3, TEXT_LEFT - 4, lineY + 6,
                        UiMotion.alpha(TownUi.COPPER, turn));
            }
            for (FormattedCharSequence line : paragraph) {
                if (lineY + LINE_PITCH > TEXT_TOP && lineY < TEXT_BOTTOM) {
                    graphics.text(font, line, TEXT_LEFT, lineY, color, false);
                }
                lineY += LINE_PITCH;
            }
            lineY += PARAGRAPH_GAP;
        }
        graphics.disableScissor();
        if (maxScroll() > 0) {
            int thumb = Math.max(16, TEXT_HEIGHT * TEXT_HEIGHT / contentHeight);
            int top = TEXT_TOP + (TEXT_HEIGHT - thumb) * scroll / maxScroll();
            graphics.fill(PAGE_RIGHT - 10, TEXT_TOP, PAGE_RIGHT - 7, TEXT_BOTTOM, TownUi.PAPER_LINE);
            graphics.fill(PAGE_RIGHT - 10, top, PAGE_RIGHT - 7, top + thumb, TownUi.COPPER);
        }
    }

    private static void drawPageTitle(GuiGraphicsExtractor graphics, Font font, ItemStack page,
                                      UiViewport layout, int mouseX, int mouseY) {
        int top = PAGE_TOP + 9;
        TownUi.card(graphics, TEXT_LEFT - 1, top, 28, 28, TownUi.INDIGO, TownUi.COPPER);
        graphics.item(page, TEXT_LEFT + 5, top + 6);
        String heading = page.getHoverName().getString();
        int headingX = TEXT_LEFT + 36;
        List<FormattedCharSequence> lines = font.split(Component.literal(heading), TEXT_RIGHT - headingX);
        int count = Math.min(2, lines.size());
        int y = top + (28 - count * LINE_PITCH) / 2 + 2;
        for (int line = 0; line < count; line++) {
            graphics.text(font, lines.get(line), headingX, y + line * LINE_PITCH, TownUi.INK, false);
        }
        graphics.fill(TEXT_LEFT - 1, TEXT_TOP - 9, TEXT_RIGHT, TEXT_TOP - 8, TownUi.PAPER_LINE);
        if (lines.size() > count && layout.inside(mouseX, mouseY, headingX, top, TEXT_RIGHT - headingX, 28)) {
            graphics.setTooltipForNextFrame(Component.literal(heading), mouseX, mouseY);
        }
    }

    private int maxScroll() {
        return Math.max(0, contentHeight - TEXT_HEIGHT);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || closedAt != 0) {
            return false;
        }
        UiViewport layout = viewport();
        if (layout.inside(event.x(), event.y(), CLOSE_X, CLOSE_Y, CLOSE_WIDTH, CLOSE_HEIGHT)) {
            onClose();
            return true;
        }
        int tab = tabAt(layout, event.x(), event.y());
        return tab >= FIRST_PAGE && choosePage(tab);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (closedAt != 0 || maxScroll() == 0 || scrollY == 0
                || !viewport().inside(mouseX, mouseY, PAGE_X, TEXT_TOP, PAGE_RIGHT - PAGE_X, TEXT_HEIGHT)) {
            return false;
        }
        scroll = Math.clamp(scroll - (int) Math.round(scrollY * 3 * LINE_PITCH), 0, maxScroll());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            onClose();
            return true;
        }
        if (event.isLeft() || event.isUp()) {
            return moveFocus(-1);
        }
        if (event.isRight() || event.isDown()) {
            return moveFocus(1);
        }
        if (focusedPage == 17 && event.isConfirmation() && choosePage(CLAIM)) return true;
        return switch (event.key()) {
            case InputConstants.KEY_PAGEUP -> scrollBy(-1);
            case InputConstants.KEY_PAGEDOWN -> scrollBy(1);
            default -> super.keyPressed(event);
        };
    }

    private boolean scrollBy(int direction) {
        if (closedAt != 0 || maxScroll() == 0) {
            return false;
        }
        scroll = Math.clamp(scroll + direction * (TEXT_HEIGHT - LINE_PITCH), 0, maxScroll());
        return true;
    }

    @Override
    public void onClose() {
        if (!UiMotion.enabled()) {
            super.onClose();
        } else if (closedAt == 0) {
            closedAt = System.currentTimeMillis();
        }
    }

    @Override
    protected void containerTick() {
        if (closedAt != 0 && System.currentTimeMillis() - closedAt >= 145L) {
            super.onClose();
        }
    }

    private boolean choosePage(int slot) {
        if (closedAt != 0 || minecraft.gameMode == null || menu.getSlot(slot).getItem().isEmpty()) {
            return false;
        }
        focusedPage = slot;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, slot);
        return true;
    }

    private boolean moveFocus(int step) {
        int count = LAST_PAGE - FIRST_PAGE + 1;
        for (int i = 1; i <= count; i++) {
            int slot = FIRST_PAGE + Math.floorMod(focusedPage - FIRST_PAGE + i * step, count);
            if (!menu.getSlot(slot).getItem().isEmpty()) return choosePage(slot);
        }
        return false;
    }
    private int activePage(ItemStack page) {
        Component heading = page.getHoverName();
        for (int slot = FIRST_PAGE + 1; slot <= LAST_PAGE; slot++) {
            ItemStack option = menu.getSlot(slot).getItem();
            if (!option.isEmpty() && (heading.equals(option.getHoverName())
                    || specialPageMatches(heading, slot))) {
                return slot;
            }
        }
        return FIRST_PAGE;
    }

    private static boolean specialPageMatches(Component heading, int slot) {
        String key = switch (slot) {
            case 16 -> "story";
            case 17 -> "orders";
            case 18 -> "people";
            default -> null;
        };
        return key != null && heading.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents translated
                && translated.getKey().equals("townmarket910.special.journal.page." + key);
    }
    private static int tabAt(UiViewport viewport, double mouseX, double mouseY) {
        for (int slot = FIRST_PAGE; slot <= LAST_ACTION; slot++) {
            if (viewport.inside(mouseX, mouseY, buttonX(slot), buttonY(slot), NAV_WIDTH, NAV_HEIGHT)) {
                return slot;
            }
        }
        return -1;
    }

    private static int buttonX(int slot) {
        return PAGE_X + (slot - FIRST_PAGE) % NAV_COLUMNS * (NAV_WIDTH + NAV_GAP);
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, WIDTH, HEIGHT);
    }
}
