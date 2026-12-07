package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

public final class StageMapScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int[] CHANNEL_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };
    private static final int WIDTH = 520;
    private static final int HEIGHT = 288;
    private static final int HEADER_HEIGHT = 39;
    private static final int PANEL_TOP = 51;
    private static final int PANEL_BOTTOM = 246;
    private static final int LIST_X = 12;
    private static final int LIST_WIDTH = 168;
    private static final int ROW_X = LIST_X + 22;
    private static final int ROW_WIDTH = LIST_WIDTH - 32;
    private static final int ROW_TOP = PANEL_TOP + 24;
    private static final int ROW_HEIGHT = 25;
    private static final int ROW_PITCH = 28;
    private static final int LIST_CAPACITY = 6;
    private static final int DETAIL_X = 190;
    private static final int DETAIL_RIGHT = WIDTH - 12;
    private static final int DETAIL_TOP = 117;
    private static final int DETAIL_BOTTOM = PANEL_BOTTOM - 8;
    private static final int DETAIL_LINE_HEIGHT = 13;
    private static final int DETAIL_CAPACITY = (DETAIL_BOTTOM - DETAIL_TOP) / DETAIL_LINE_HEIGHT;
    private static final int DETAIL_TEXT_X = DETAIL_X + 22;
    private static final int DETAIL_TEXT_RIGHT = DETAIL_RIGHT - 14;
    private static final int BUTTON_HEIGHT = 24;
    private static final int CLOSE_SLOT = 53;
    private static final int BACK_SLOT = 49;
    private static final int CLOSE_X = DETAIL_RIGHT - 54;
    private static final int CLOSE_Y = 8;
    private static final int CLOSE_WIDTH = 54;
    private static final int BUTTON_Y = 253;
    private static final int BACK_WIDTH = 90;
    private static final int NAV_WIDTH = 78;
    private static final int NEXT_X = DETAIL_RIGHT - NAV_WIDTH;
    private static final int PREVIOUS_X = NEXT_X - NAV_WIDTH - 6;
    private static final int UNLOCKED = 0xFF3F715E;
    private static final int LOCKED = 0xFF815519;
    private static final TextColor COMPLETE_RULE = TextColor.fromLegacyFormat(ChatFormatting.GREEN);

    private final long openedAt = System.currentTimeMillis();
    private long selectedAt = openedAt;
    private int selectedSlot = -1;
    private int listScroll;
    private int detailScroll;

    public StageMapScreen(TownMarketMenu menu, Inventory inventory, Component title) {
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
        List<Integer> slots = channelSlots();
        alignSelection(slots);

        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        TownUi.frame(graphics, 0, 0, WIDTH, HEIGHT, HEADER_HEIGHT, true, openedAt);
        TownUi.seal(graphics, 13, 6, 27);
        graphics.text(font, "910 团队阶段", 48, 15, TownUi.TEXT, false);
        drawProgress(graphics, font, slots, x, y, mouseX, mouseY);
        drawList(graphics, font, slots, x, y, mouseX, mouseY);
        drawDetail(graphics, font, x, y, mouseX, mouseY);
        drawMenuButton(graphics, font, CLOSE_SLOT, CLOSE_X, CLOSE_Y, CLOSE_WIDTH, x, y, mouseX, mouseY);
        if (!menu.getSlot(BACK_SLOT).getItem().isEmpty()) {
            drawMenuButton(graphics, font, BACK_SLOT, LIST_X, BUTTON_Y, BACK_WIDTH, x, y, mouseX, mouseY);
        }
        int selectedIndex = slots.indexOf(selectedSlot);
        TownUi.button(graphics, font, "上一任务", PREVIOUS_X, BUTTON_Y, NAV_WIDTH, BUTTON_HEIGHT,
                inside(x, y, PREVIOUS_X, BUTTON_Y, NAV_WIDTH, BUTTON_HEIGHT), false, selectedIndex > 0);
        TownUi.button(graphics, font, "下一任务", NEXT_X, BUTTON_Y, NAV_WIDTH, BUTTON_HEIGHT,
                inside(x, y, NEXT_X, BUTTON_Y, NAV_WIDTH, BUTTON_HEIGHT), true,
                selectedIndex >= 0 && selectedIndex + 1 < slots.size());
        graphics.pose().popMatrix();
    }

    private void drawProgress(GuiGraphicsExtractor graphics, Font font, List<Integer> slots,
                              double x, double y, int mouseX, int mouseY) {
        int right = CLOSE_X - 13;
        int left = right - 127;
        long unlocked = slots.stream().filter(slot -> isUnlocked(menu.getSlot(slot).getItem())).count();
        String label = unlocked + " / " + slots.size() + " 个阶段已解锁";
        graphics.text(font, label, right - font.width(label), 9, TownUi.TEXT, false);
        graphics.fill(left, 25, right, 29, TownUi.DARK_LINE);
        if (!slots.isEmpty()) {
            float reveal = UiMotion.fadeIn(openedAt, 350L);
            int fill = Math.round((right - left) * reveal * unlocked / slots.size());
            graphics.fill(left, 25, left + fill, 29, TownUi.GOLD);
        }
        ItemStack overview = menu.getSlot(4).getItem();
        if (!overview.isEmpty()) {
            graphics.item(overview, left - 22, 10);
            if (inside(x, y, left - 24, 6, right - left + 24, 26)) {
                graphics.setTooltipForNextFrame(font, overview, mouseX, mouseY);
            }
        }
    }

    private void drawList(GuiGraphicsExtractor graphics, Font font, List<Integer> slots,
                          double x, double y, int mouseX, int mouseY) {
        TownUi.card(graphics, LIST_X, PANEL_TOP, LIST_WIDTH, PANEL_BOTTOM - PANEL_TOP,
                TownUi.DARK, TownUi.DARK_LINE);
        graphics.text(font, "阶段路线", LIST_X + 11, PANEL_TOP + 8, TownUi.GOLD, false);
        int visible = Math.min(LIST_CAPACITY, slots.size() - listScroll);
        int nodeX = LIST_X + 11;
        if (visible > 1) {
            int start = ROW_TOP + ROW_HEIGHT / 2;
            graphics.fill(nodeX - 1, start, nodeX + 1, start + (visible - 1) * ROW_PITCH, TownUi.DARK_LINE);
        }
        for (int row = 0; row < visible; row++) {
            int slot = slots.get(listScroll + row);
            ItemStack stack = menu.getSlot(slot).getItem();
            int top = rowY(row);
            boolean selected = slot == selectedSlot;
            boolean hover = inRow(x, y, row);
            boolean unlocked = isUnlocked(stack);
            int background = selected ? TownUi.PAPER : hover ? TownUi.INDIGO_HOVER : TownUi.INDIGO;
            TownUi.card(graphics, ROW_X, top, ROW_WIDTH, ROW_HEIGHT, background,
                    selected || hover ? TownUi.COPPER : TownUi.DARK_LINE);
            drawRouteNode(graphics, nodeX, top + ROW_HEIGHT / 2, unlocked, selected, hover);
            graphics.item(stack, ROW_X + 5, top + 4);
            String label = stageName(stack);
            int textWidth = ROW_WIDTH - 31;
            graphics.text(font, font.plainSubstrByWidth(label, textWidth), ROW_X + 26, top + 3,
                    selected ? TownUi.INK : TownUi.TEXT, false);
            graphics.text(font, unlocked ? "已解锁" : "待解锁", ROW_X + 26, top + 13,
                    selected ? (unlocked ? UNLOCKED : LOCKED) : (unlocked ? 0xFFB5DFC8 : TownUi.MUTED), false);
            if (hover && font.width(label) > textWidth) {
                graphics.setTooltipForNextFrame(Component.literal(label), mouseX, mouseY);
            }
        }
        drawScrollbar(graphics, LIST_X + LIST_WIDTH - 6, ROW_TOP,
                LIST_CAPACITY * ROW_PITCH - (ROW_PITCH - ROW_HEIGHT),
                slots.size(), LIST_CAPACITY, listScroll, TownUi.DARK_LINE);
    }

    private static void drawRouteNode(GuiGraphicsExtractor graphics, int x, int y, boolean unlocked,
                                      boolean selected, boolean hover) {
        int border = selected || hover ? TownUi.GOLD : unlocked ? 0xFF95BEA8 : TownUi.MUTED;
        int inside = unlocked ? 0xFF71A98D : TownUi.DARK_PANEL;
        TownUi.card(graphics, x - 4, y - 4, 9, 9, inside, border);
        if (selected) {
            graphics.fill(x - 1, y - 1, x + 2, y + 2, UiMotion.blend(border, TownUi.PAPER_LIGHT, UiMotion.pulse(950L)));
        }
    }

    private void drawDetail(GuiGraphicsExtractor graphics, Font font, double x, double y, int mouseX, int mouseY) {
        TownUi.card(graphics, DETAIL_X, PANEL_TOP, DETAIL_RIGHT - DETAIL_X, PANEL_BOTTOM - PANEL_TOP,
                TownUi.PAPER_LIGHT, TownUi.PAPER_LINE);
        if (selectedSlot < 0) {
            graphics.text(font, "选择阶段查看解锁条件", DETAIL_TEXT_X, PANEL_TOP + 16, TownUi.MUTED_INK, false);
            return;
        }
        ItemStack selected = menu.getSlot(selectedSlot).getItem();
        boolean unlocked = isUnlocked(selected);
        float reveal = UiMotion.fadeIn(selectedAt, 175L);
        drawDetailTitle(graphics, font, selected, unlocked, reveal, x, y, mouseX, mouseY);
        List<DetailLine> lines = detailLines(font, selected);
        detailScroll = Math.clamp(detailScroll, 0, Math.max(0, lines.size() - DETAIL_CAPACITY));
        graphics.enableScissor(DETAIL_X + 8, DETAIL_TOP, DETAIL_TEXT_RIGHT, DETAIL_BOTTOM);
        int top = DETAIL_TOP + Math.round((1 - reveal) * 4);
        int visible = Math.min(DETAIL_CAPACITY, lines.size() - detailScroll);
        for (int index = 0; index < visible; index++) {
            DetailLine line = lines.get(detailScroll + index);
            int yLine = top + index * DETAIL_LINE_HEIGHT;
            if (line.marker() != 0) {
                graphics.fill(DETAIL_TEXT_X - 9, yLine + 2, DETAIL_TEXT_X - 4, yLine + 7, line.marker());
            }
            graphics.text(font, line.text(), DETAIL_TEXT_X, yLine,
                    UiMotion.blend(TownUi.MUTED_INK, line.color(), reveal), false);
        }
        graphics.disableScissor();
        drawScrollbar(graphics, DETAIL_RIGHT - 8, DETAIL_TOP, DETAIL_BOTTOM - DETAIL_TOP,
                lines.size(), DETAIL_CAPACITY, detailScroll, TownUi.PAPER_LINE);
    }

    private static void drawDetailTitle(GuiGraphicsExtractor graphics, Font font, ItemStack selected, boolean unlocked,
                                        float reveal, double x, double y, int mouseX, int mouseY) {
        int titleY = PANEL_TOP + 9;
        TownUi.card(graphics, DETAIL_X + 10, titleY, 30, 30, TownUi.INDIGO, TownUi.COPPER);
        graphics.item(selected, DETAIL_X + 17, titleY + 7);
        int badgeX = DETAIL_RIGHT - 62;
        TownUi.card(graphics, badgeX, titleY + 5, 51, 20,
                unlocked ? 0xFFE1EDE4 : TownUi.PAPER_SHADE, unlocked ? 0xFF8DB09C : TownUi.PAPER_LINE);
        String badge = unlocked ? "已解锁" : "未解锁";
        graphics.text(font, badge, badgeX + (51 - font.width(badge)) / 2, titleY + 10,
                unlocked ? UNLOCKED : LOCKED, false);
        int titleX = DETAIL_X + 48;
        int titleWidth = badgeX - titleX - 6;
        String title = stageName(selected);
        List<FormattedCharSequence> heading = font.split(Component.literal(title), titleWidth);
        int shown = Math.min(2, heading.size());
        for (int line = 0; line < shown; line++) {
            graphics.text(font, heading.get(line), titleX, titleY + (30 - shown * 12) / 2 + line * 12 + 1,
                    TownUi.INK, false);
        }
        if (heading.size() > shown && inside(x, y, titleX, titleY, titleWidth, 30)) {
            graphics.setTooltipForNextFrame(Component.literal(title), mouseX, mouseY);
        }
        int dividerY = titleY + 37;
        graphics.fill(DETAIL_X + 10, dividerY, DETAIL_RIGHT - 10, dividerY + 1, TownUi.PAPER_LINE);
        int width = Math.round((DETAIL_RIGHT - DETAIL_X - 20) * reveal);
        graphics.fill(DETAIL_X + 10, dividerY, DETAIL_X + 10 + width, dividerY + 1, TownUi.COPPER);
        graphics.text(font, "解锁条件", DETAIL_TEXT_X, dividerY + 7, TownUi.INK, false);
    }

    private static List<DetailLine> detailLines(Font font, ItemStack selected) {
        List<DetailLine> result = new ArrayList<>();
        for (Component line : lore(selected)) {
            String text = line.getString();
            if (text.startsWith("当前：")) {
                continue;
            }
            boolean rule = text.startsWith("• ");
            int color = rule && COMPLETE_RULE.equals(line.getStyle().getColor()) ? UNLOCKED : TownUi.MUTED_INK;
            int marker = rule ? color : 0;
            String body = rule ? text.substring(2) : text;
            for (FormattedCharSequence wrapped : font.split(Component.literal(body), DETAIL_TEXT_RIGHT - DETAIL_TEXT_X)) {
                result.add(new DetailLine(wrapped, color, marker));
                marker = 0;
            }
        }
        return result;
    }

    private static void drawScrollbar(GuiGraphicsExtractor graphics, int x, int y, int height,
                                      int total, int visible, int offset, int track) {
        if (total <= visible) {
            return;
        }
        int thumb = Math.max(15, height * visible / total);
        int thumbY = y + (height - thumb) * offset / (total - visible);
        graphics.fill(x, y, x + 3, y + height, track);
        graphics.fill(x, thumbY, x + 3, thumbY + thumb, TownUi.COPPER);
    }

    private void drawMenuButton(GuiGraphicsExtractor graphics, Font font, int slot, int left, int top,
                                int width, double x, double y, int mouseX, int mouseY) {
        ItemStack stack = menu.getSlot(slot).getItem();
        boolean enabled = !stack.isEmpty();
        boolean hover = inside(x, y, left, top, width, BUTTON_HEIGHT);
        String label = enabled ? stack.getHoverName().getString() : "关闭";
        TownUi.button(graphics, font, label, left, top, width, BUTTON_HEIGHT, hover, false, enabled);
        if (enabled && hover) {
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
        List<Integer> slots = channelSlots();
        alignSelection(slots);
        for (int row = 0; row < Math.min(LIST_CAPACITY, slots.size() - listScroll); row++) {
            if (inRow(x, y, row)) {
                select(slots.get(listScroll + row));
                return true;
            }
        }
        if (inside(x, y, LIST_X, BUTTON_Y, BACK_WIDTH, BUTTON_HEIGHT)) {
            return click(BACK_SLOT);
        }
        if (inside(x, y, PREVIOUS_X, BUTTON_Y, NAV_WIDTH, BUTTON_HEIGHT)) {
            return selectRelative(-1);
        }
        if (inside(x, y, NEXT_X, BUTTON_Y, NAV_WIDTH, BUTTON_HEIGHT)) {
            return selectRelative(1);
        }
        return inside(x, y, CLOSE_X, CLOSE_Y, CLOSE_WIDTH, BUTTON_HEIGHT) && click(CLOSE_SLOT);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0) {
            return false;
        }
        UiViewport viewport = viewport();
        int direction = scrollY > 0 ? -1 : 1;
        if (viewport.inside(mouseX, mouseY, LIST_X, PANEL_TOP, LIST_WIDTH, PANEL_BOTTOM - PANEL_TOP)) {
            int maxScroll = Math.max(0, channelSlots().size() - LIST_CAPACITY);
            listScroll = Math.clamp(listScroll + direction, 0, maxScroll);
            return true;
        }
        if (viewport.inside(mouseX, mouseY, DETAIL_X, PANEL_TOP, DETAIL_RIGHT - DETAIL_X, PANEL_BOTTOM - PANEL_TOP)) {
            return scrollDetail(direction * 3);
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            onClose();
            return true;
        }
        if (event.isUp() || event.isDown()) {
            return selectRelative(event.isUp() ? -1 : 1);
        }
        if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN) {
            return scrollDetail(event.key() == InputConstants.KEY_PAGEUP ? -DETAIL_CAPACITY : DETAIL_CAPACITY);
        }
        return super.keyPressed(event);
    }

    private boolean scrollDetail(int delta) {
        if (selectedSlot < 0) {
            return false;
        }
        ItemStack selected = menu.getSlot(selectedSlot).getItem();
        int maxScroll = Math.max(0, detailLines(minecraft.font, selected).size() - DETAIL_CAPACITY);
        detailScroll = Math.clamp(detailScroll + delta, 0, maxScroll);
        return true;
    }

    private void alignSelection(List<Integer> slots) {
        if (slots.contains(selectedSlot)) {
            return;
        }
        int current = slots.stream().filter(slot -> !isUnlocked(menu.getSlot(slot).getItem()))
                .findFirst().orElse(slots.isEmpty() ? -1 : slots.getLast());
        select(current);
        showSelected(slots);
    }

    private boolean selectRelative(int delta) {
        List<Integer> slots = channelSlots();
        alignSelection(slots);
        int next = slots.indexOf(selectedSlot) + delta;
        if (next < 0 || next >= slots.size()) {
            return false;
        }
        select(slots.get(next));
        showSelected(slots);
        return true;
    }

    private void select(int slot) {
        if (slot != selectedSlot) {
            selectedSlot = slot;
            selectedAt = System.currentTimeMillis();
            detailScroll = 0;
        }
    }

    private void showSelected(List<Integer> slots) {
        int index = slots.indexOf(selectedSlot);
        if (index < listScroll) {
            listScroll = index;
        } else if (index >= listScroll + LIST_CAPACITY) {
            listScroll = index - LIST_CAPACITY + 1;
        }
        listScroll = Math.clamp(listScroll, 0, Math.max(0, slots.size() - LIST_CAPACITY));
    }

    private List<Integer> channelSlots() {
        List<Integer> result = new ArrayList<>();
        for (int slot : CHANNEL_SLOTS) {
            if (!menu.getSlot(slot).getItem().isEmpty()) {
                result.add(slot);
            }
        }
        listScroll = Math.clamp(listScroll, 0, Math.max(0, result.size() - LIST_CAPACITY));
        return result;
    }

    private boolean click(int slot) {
        if (minecraft.gameMode == null || menu.getSlot(slot).getItem().isEmpty()) {
            return false;
        }
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, slot);
        return true;
    }

    private static String stageName(ItemStack stack) {
        return stack.getHoverName().getString().replace("[锁]", "").trim();
    }

    private static boolean isUnlocked(ItemStack stack) {
        return lore(stack).stream().anyMatch(line -> line.getString().contains("当前：已解锁"));
    }

    private static List<Component> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private static int rowY(int row) {
        return ROW_TOP + row * ROW_PITCH;
    }

    private static boolean inRow(double x, double y, int row) {
        return inside(x, y, LIST_X + 4, rowY(row), LIST_WIDTH - 14, ROW_HEIGHT);
    }

    private static boolean inside(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, WIDTH, HEIGHT);
    }

    private record DetailLine(FormattedCharSequence text, int color, int marker) {
    }
}
