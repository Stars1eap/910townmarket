package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.starsleap.townmarket.ModItems;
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

final class TownJournalScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int WIDTH = 440;
    private static final int HEIGHT = 270;
    private static final int FIRST_PAGE = 10;
    private static final int LAST_PAGE = 13;
    private static final int NAV_X = 14;
    private static final int NAV_Y = 57;
    private static final int NAV_WIDTH = 128;
    private static final int NAV_HEIGHT = 34;
    private static final int NAV_PITCH = 43;
    private static final int CLOSE_X = WIDTH - 60;
    private static final int CLOSE_Y = 12;
    private static final int CLOSE_WIDTH = 46;
    private static final int CLOSE_HEIGHT = 22;
    private static final int PAGE_X = 154;
    private static final int PAGE_RIGHT = WIDTH - 14;
    private static final int TEXT_TOP = 101;
    private static final int TEXT_BOTTOM = HEIGHT - 28;
    private static final int LINE_PITCH = 14;
    private static final int PARAGRAPH_GAP = 8;
    private static final int INK = 0xFF27332F;
    private static final int LABEL = 0xFFFAECD2;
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
        graphics.pose().pushMatrix();
        graphics.pose().translate(layout.originX(), layout.originY());
        graphics.pose().scale(layout.scale(), layout.scale());
        Font font = minecraft.font;
        ItemStack page = menu.getSlot(4).getItem();
        int activePage = activePage(page);
        if (activePage != renderedPage) {
            renderedPage = activePage;
            focusedPage = activePage;
            scroll = 0;
            pageChangedAt = System.currentTimeMillis();
        }
        int hovered = -1;
        for (int slot = FIRST_PAGE; slot <= LAST_PAGE; slot++) {
            if (layout.inside(mouseX, mouseY, NAV_X, buttonY(slot), NAV_WIDTH, NAV_HEIGHT)) {
                hovered = slot;
                break;
            }
        }
        if (hovered != hoveredPage) {
            hoveredPage = hovered;
            hoverChangedAt = System.currentTimeMillis();
        }

        graphics.fill(3, 4, WIDTH + 3, HEIGHT + 4, 0x50060E0C);
        graphics.fill(0, 0, WIDTH, HEIGHT, 0xFF31483E);
        graphics.fillGradient(1, 1, WIDTH - 1, HEIGHT - 1, 0xFF1F332D, 0xFF131D1B);
        graphics.fillGradient(1, 1, WIDTH - 1, 45, 0xFF25493E, 0xFF1D352E);
        graphics.fill(14, 45, WIDTH - 14, 46, 0xFFAA8951);
        UiMotion.headerGlint(graphics, 14, 45, WIDTH - 28, openedAt);
        graphics.item(ModItems.TOWN_JOURNAL.get().getDefaultInstance(), 15, 14);
        graphics.text(font, "910 镇务手册", 38, 17, LABEL, false);
        boolean closeHover = layout.inside(mouseX, mouseY, CLOSE_X, CLOSE_Y, CLOSE_WIDTH, CLOSE_HEIGHT);
        graphics.fill(CLOSE_X, CLOSE_Y, CLOSE_X + CLOSE_WIDTH, CLOSE_Y + CLOSE_HEIGHT,
                closeHover ? 0xFF426258 : 0xFF2D4940);
        graphics.text(font, "关闭", CLOSE_X + (CLOSE_WIDTH - font.width("关闭")) / 2, 19, LABEL, false);

        float hoverProgress = UiMotion.fadeIn(hoverChangedAt, 140L);
        for (int slot = FIRST_PAGE; slot <= LAST_PAGE; slot++) {
            ItemStack option = menu.getSlot(slot).getItem();
            if (option.isEmpty()) {
                continue;
            }
            int y = buttonY(slot);
            boolean selected = slot == activePage;
            int background = selected ? 0xFF34594C : 0xFF273B35;
            if (slot == hoveredPage) {
                background = UiMotion.blend(background, 0xFF416458, hoverProgress);
            }
            graphics.fill(NAV_X, y, NAV_X + NAV_WIDTH, y + NAV_HEIGHT, background);
            if (selected) {
                graphics.fill(NAV_X, y, NAV_X + 2, y + NAV_HEIGHT, 0xFFE2BE79);
            }
            graphics.item(option, NAV_X + 8, y + 9);
            graphics.text(font, option.getHoverName().getString(), NAV_X + 31, y + 13, LABEL, false);
        }
        drawPage(graphics, font, page);
        float reveal = UiMotion.fadeIn(openedAt, 230L);
        float exit = closedAt == 0 ? 0.0F : UiMotion.fadeIn(closedAt, 145L);
        if (reveal < 1 || exit > 0) {
            graphics.nextStratum();
            graphics.fill(0, 0, WIDTH, HEIGHT, UiMotion.alpha(0xFF121D19,
                    Math.min(0.86F, (1 - reveal) * 0.65F + exit * 0.86F)));
        }
        graphics.pose().popMatrix();
    }

    private void drawPage(GuiGraphicsExtractor graphics, Font font, ItemStack page) {
        graphics.fillGradient(PAGE_X, NAV_Y, PAGE_RIGHT, HEIGHT - 14, 0xFFF9EFDA, 0xFFE9D8B5);
        graphics.fill(PAGE_X, NAV_Y, PAGE_X + 4, HEIGHT - 14, 0xFFDBC69C);
        if (page.isEmpty()) {
            return;
        }
        graphics.item(page, PAGE_X + 12, 65);
        graphics.text(font, page.getHoverName().getString(), PAGE_X + 36, 70, INK, false);
        graphics.fill(PAGE_X + 13, 88, PAGE_RIGHT - 12, 89, 0xFFC9B888);
        ItemLore lore = page.get(DataComponents.LORE);
        if (lore == null) {
            contentHeight = 0;
            return;
        }
        var wrapped = lore.lines().stream()
                .map(paragraph -> font.split(paragraph, PAGE_RIGHT - PAGE_X - 36)).toList();
        contentHeight = wrapped.stream().mapToInt(lines -> lines.size() * LINE_PITCH + PARAGRAPH_GAP).sum();
        scroll = Math.clamp(scroll, 0, maxScroll());
        float turn = UiMotion.fadeIn(pageChangedAt, 175L);
        graphics.enableScissor(PAGE_X + 12, TEXT_TOP, PAGE_RIGHT - 15, TEXT_BOTTOM);
        int y = TEXT_TOP - scroll + Math.round((1 - turn) * 5);
        for (var lines : wrapped) {
            for (var line : lines) {
                graphics.text(font, line, PAGE_X + 13, y, UiMotion.alpha(INK, turn), false);
                y += LINE_PITCH;
            }
            y += PARAGRAPH_GAP;
        }
        graphics.disableScissor();
        if (maxScroll() > 0) {
            int track = TEXT_BOTTOM - TEXT_TOP;
            int thumb = Math.max(16, track * track / contentHeight);
            int top = TEXT_TOP + (track - thumb) * scroll / maxScroll();
            graphics.fill(PAGE_RIGHT - 8, TEXT_TOP, PAGE_RIGHT - 6, TEXT_BOTTOM, 0xFFCFBD95);
            graphics.fill(PAGE_RIGHT - 8, top, PAGE_RIGHT - 6, top + thumb, 0xFF67583E);
        }
    }

    private int maxScroll() {
        return Math.max(0, contentHeight - (TEXT_BOTTOM - TEXT_TOP));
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
        for (int slot = FIRST_PAGE; slot <= LAST_PAGE; slot++) {
            if (layout.inside(event.x(), event.y(), NAV_X, buttonY(slot), NAV_WIDTH, NAV_HEIGHT)
                    && choosePage(slot)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScroll() == 0 || !viewport().inside(mouseX, mouseY, PAGE_X, TEXT_TOP,
                PAGE_RIGHT - PAGE_X, TEXT_BOTTOM - TEXT_TOP)) {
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
        return switch (event.key()) {
            case InputConstants.KEY_UP -> choosePage(focusedPage == FIRST_PAGE ? LAST_PAGE : focusedPage - 1);
            case InputConstants.KEY_DOWN -> choosePage(focusedPage == LAST_PAGE ? FIRST_PAGE : focusedPage + 1);
            case InputConstants.KEY_PAGEUP -> scrollBy(-1);
            case InputConstants.KEY_PAGEDOWN -> scrollBy(1);
            default -> super.keyPressed(event);
        };
    }

    private boolean scrollBy(int direction) {
        if (maxScroll() == 0) {
            return false;
        }
        scroll = Math.clamp(scroll + direction * (TEXT_BOTTOM - TEXT_TOP - LINE_PITCH), 0, maxScroll());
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

    private int activePage(ItemStack page) {
        Component heading = page.getHoverName();
        for (int slot = FIRST_PAGE + 1; slot <= LAST_PAGE; slot++) {
            ItemStack option = menu.getSlot(slot).getItem();
            if (!option.isEmpty() && heading.equals(option.getHoverName())) {
                return slot;
            }
        }
        return FIRST_PAGE;
    }

    private static int buttonY(int slot) {
        return NAV_Y + (slot - FIRST_PAGE) * NAV_PITCH;
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, WIDTH, HEIGHT);
    }
}
