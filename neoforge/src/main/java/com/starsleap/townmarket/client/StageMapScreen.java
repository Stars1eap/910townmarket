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

public final class StageMapScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int[] CHANNEL_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };
    private static final int BASE_WIDTH = 600;
    private static final int BASE_HEIGHT = 336;
    private static final int LIST_TOP = 53;
    private static final int LIST_X = 12;
    private static final int LIST_WIDTH = 225;
    private static final int ROW_TOP = LIST_TOP + 25;
    private static final int ROW_HEIGHT = 33;
    private static final int LIST_CAPACITY = 6;
    private static final int DETAIL_X = 249;
    private static final int DETAIL_RIGHT = BASE_WIDTH - 12;
    private static final int PANEL_BOTTOM = 282;
    private static final int DETAIL_TOP = 65;
    private static final int DETAIL_BOTTOM = PANEL_BOTTOM - 8;
    private static final int DETAIL_LINE_HEIGHT = 13;
    private static final int BUTTON_Y = 299;

    private int selectedSlot = -1;
    private int listScroll;
    private int detailScroll;
    private final long openedAt = System.currentTimeMillis();
    private long selectedAt = openedAt;

    public StageMapScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, BASE_WIDTH, BASE_HEIGHT);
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
        float reveal = UiMotion.fadeIn(openedAt, 190L);
        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        graphics.fill(2, 3, BASE_WIDTH + 2, BASE_HEIGHT + 3, UiMotion.alpha(0xFF071411, 0.56F * reveal));
        graphics.fill(0, 0, BASE_WIDTH, BASE_HEIGHT, UiMotion.blend(0xFF162522, 0xFFF1E9DB, reveal));
        graphics.fillGradient(0, 0, BASE_WIDTH, 43, 0xFF1C4038, 0xFF142F29);
        UiMotion.headerGlint(graphics, 0, 42, BASE_WIDTH, openedAt);
        graphics.fill(0, 43, BASE_WIDTH, 44, 0xFFC29D5E);
        ItemStack overview = menu.getSlot(4).getItem();
        if (!overview.isEmpty()) {
            graphics.item(overview, 14, 13);
        }
        graphics.text(font, "910 · 团队阶段", 38, 17, 0xFFF8F6EF, false);
        drawProgress(graphics, font, slots, reveal);
        drawButton(graphics, font, "关闭", 530, 11, 58, x, y, true, true);
        drawList(graphics, font, slots, x, y, mouseX, mouseY);
        drawDetail(graphics, font);

        int index = slots.indexOf(selectedSlot);
        ItemStack back = menu.getSlot(49).getItem();
        if (!back.isEmpty()) {
            drawButton(graphics, font, back.getHoverName().getString(), 12, BUTTON_Y, 80, x, y, true, false);
        }
        drawButton(graphics, font, "上一任务", 104, BUTTON_Y, 64, x, y, index > 0, false);
        drawButton(graphics, font, "下一任务", 174, BUTTON_Y, 64, x, y,
                index >= 0 && index + 1 < slots.size(), false);
        graphics.pose().popMatrix();
    }

    private void drawProgress(GuiGraphicsExtractor graphics, Font font, List<Integer> slots, float reveal) {
        long unlocked = slots.stream().filter(slot -> isUnlocked(menu.getSlot(slot).getItem())).count();
        String label = unlocked + "/" + slots.size() + " 个阶段已解锁";
        graphics.text(font, label, 512 - font.width(label), 9, 0xFFEDDEBB, false);
        graphics.fill(392, 25, 512, 29, 0xFF375449);
        if (unlocked > 0) {
            int width = Math.round(120.0F * unlocked / slots.size() * reveal);
            graphics.fill(392, 25, 392 + width, 29, 0xFFD4AE70);
        }
    }

    private void drawList(GuiGraphicsExtractor graphics, Font font, List<Integer> slots,
                          double x, double y, int mouseX, int mouseY) {
        graphics.fill(LIST_X, LIST_TOP, LIST_X + LIST_WIDTH, PANEL_BOTTOM, 0xFFF8F1E5);
        graphics.text(font, "阶段任务", LIST_X + 9, LIST_TOP + 8, 0xFF32594A, false);
        graphics.fill(LIST_X + 9, LIST_TOP + 20, LIST_X + LIST_WIDTH - 9, LIST_TOP + 21, 0xFFE0D5C1);
        for (int index = 0; index < Math.min(LIST_CAPACITY, slots.size() - listScroll); index++) {
            int slot = slots.get(listScroll + index);
            ItemStack stack = menu.getSlot(slot).getItem();
            int top = ROW_TOP + index * ROW_HEIGHT;
            boolean hover = inside(x, y, LIST_X + 5, top, LIST_WIDTH - 16, ROW_HEIGHT - 3);
            boolean selected = slot == selectedSlot;
            boolean unlocked = isUnlocked(stack);
            int background = selected ? 0xFFE4EDDF : hover ? 0xFFF1E9D9 : 0xFFFBF7ED;
            graphics.fill(LIST_X + 5, top, LIST_X + LIST_WIDTH - 11, top + ROW_HEIGHT - 3, background);
            if (selected) {
                graphics.fill(LIST_X + 5, top, LIST_X + 7, top + ROW_HEIGHT - 3, 0xFF507A62);
            }
            graphics.item(stack, LIST_X + 12, top + 7);
            String title = font.plainSubstrByWidth(stageName(stack), LIST_WIDTH - 54);
            graphics.text(font, title, LIST_X + 34, top + 5, 0xFF214B40, false);
            graphics.text(font, unlocked ? "已解锁" : "待解锁", LIST_X + 34, top + 17,
                    unlocked ? 0xFF366F55 : 0xFF845D2C, false);
            if (hover && font.width(stageName(stack)) > LIST_WIDTH - 54) {
                graphics.setTooltipForNextFrame(Component.literal(stageName(stack)), mouseX, mouseY);
            }
        }
        drawScrollbar(graphics, LIST_X + LIST_WIDTH - 8, ROW_TOP, LIST_CAPACITY * ROW_HEIGHT - 3,
                slots.size(), LIST_CAPACITY, listScroll);
    }

    private void drawDetail(GuiGraphicsExtractor graphics, Font font) {
        graphics.fill(DETAIL_X, LIST_TOP, DETAIL_RIGHT, PANEL_BOTTOM, 0xFFFCF8EE);
        if (selectedSlot < 0) {
            graphics.text(font, "选择阶段查看解锁条件", DETAIL_X + 13, DETAIL_TOP, 0xFF514A3F, false);
            return;
        }
        List<DetailLine> lines = detailLines(font);
        int capacity = (DETAIL_BOTTOM - DETAIL_TOP) / DETAIL_LINE_HEIGHT;
        detailScroll = Math.clamp(detailScroll, 0, Math.max(0, lines.size() - capacity));
        float reveal = UiMotion.fadeIn(selectedAt, 150L);
        for (int index = 0; index < Math.min(capacity, lines.size() - detailScroll); index++) {
            DetailLine line = lines.get(detailScroll + index);
            int color = UiMotion.blend(0xFF999A85, line.color(), reveal);
            graphics.text(font, line.text(), DETAIL_X + 13, DETAIL_TOP + index * DETAIL_LINE_HEIGHT, color, false);
        }
        drawScrollbar(graphics, DETAIL_RIGHT - 8, DETAIL_TOP, DETAIL_BOTTOM - DETAIL_TOP,
                lines.size(), capacity, detailScroll);
    }

    private List<DetailLine> detailLines(Font font) {
        ItemStack selected = menu.getSlot(selectedSlot).getItem();
        List<DetailLine> result = new ArrayList<>();
        addDetailLines(font, result, stageName(selected), 0xFF204F40);
        for (Component line : lore(selected)) {
            boolean status = line.getString().startsWith("当前：");
            int color = status ? (isUnlocked(selected) ? 0xFF377255 : 0xFF885F2F) : 0xFF514A3F;
            addDetailLines(font, result, line.getString(), color);
        }
        return result;
    }

    private static void addDetailLines(Font font, List<DetailLine> lines, String text, int color) {
        for (FormattedCharSequence line : font.split(Component.literal(text), DETAIL_RIGHT - DETAIL_X - 29)) {
            lines.add(new DetailLine(line, color));
        }
    }

    private static void drawScrollbar(GuiGraphicsExtractor graphics, int x, int y, int height,
                                      int total, int visible, int offset) {
        if (total <= visible) {
            return;
        }
        int thumb = Math.max(15, height * visible / total);
        int thumbY = y + (height - thumb) * offset / (total - visible);
        graphics.fill(x, y, x + 4, y + height, 0xFFE7DCCC);
        graphics.fill(x, thumbY, x + 4, thumbY + thumb, 0xFF927652);
    }

    private static void drawButton(GuiGraphicsExtractor graphics, Font font, String label, int x,
                                   int y, int width, double mouseX, double mouseY, boolean enabled,
                                   boolean header) {
        boolean hover = enabled && inside(mouseX, mouseY, x, y, width, 22);
        int background = header ? (hover ? 0xFF46695A : 0xFF2D4F43)
                : enabled ? (hover ? 0xFF345F51 : 0xFF244B40) : 0xFFE5DAC8;
        String visible = font.plainSubstrByWidth(label, width - 8);
        graphics.fill(x, y, x + width, y + 22, background);
        graphics.text(font, visible, x + (width - font.width(visible)) / 2, y + 7,
                enabled ? 0xFFF6F0E2 : 0xFF625746, false);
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
            if (inside(x, y, LIST_X + 5, ROW_TOP + row * ROW_HEIGHT, LIST_WIDTH - 16, ROW_HEIGHT - 3)) {
                select(slots.get(listScroll + row));
                return true;
            }
        }
        if (inside(x, y, 12, BUTTON_Y, 80, 22)) {
            return click(49);
        }
        if (inside(x, y, 104, BUTTON_Y, 64, 22)) {
            return selectRelative(-1);
        }
        if (inside(x, y, 174, BUTTON_Y, 64, 22)) {
            return selectRelative(1);
        }
        return inside(x, y, 530, 11, 58, 22) && click(53);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0) {
            return false;
        }
        UiViewport viewport = viewport();
        double x = viewport.toVirtualX(mouseX);
        double y = viewport.toVirtualY(mouseY);
        int direction = scrollY > 0 ? -1 : 1;
        if (inside(x, y, LIST_X, LIST_TOP, LIST_WIDTH, PANEL_BOTTOM - LIST_TOP)) {
            listScroll = Math.clamp(listScroll + direction, 0, Math.max(0, channelSlots().size() - LIST_CAPACITY));
            return true;
        }
        if (inside(x, y, DETAIL_X, LIST_TOP, DETAIL_RIGHT - DETAIL_X, PANEL_BOTTOM - LIST_TOP)) {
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
            int capacity = (DETAIL_BOTTOM - DETAIL_TOP) / DETAIL_LINE_HEIGHT;
            return scrollDetail(event.key() == InputConstants.KEY_PAGEUP ? -capacity : capacity);
        }
        return super.keyPressed(event);
    }

    private boolean scrollDetail(int delta) {
        if (selectedSlot < 0) {
            return false;
        }
        int capacity = (DETAIL_BOTTOM - DETAIL_TOP) / DETAIL_LINE_HEIGHT;
        detailScroll = Math.clamp(detailScroll + delta, 0, Math.max(0, detailLines(minecraft.font).size() - capacity));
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

    private static boolean inside(double x, double y, int rx, int ry, int rw, int rh) {
        return x >= rx && x < rx + rw && y >= ry && y < ry + rh;
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, BASE_WIDTH, BASE_HEIGHT);
    }

    private record DetailLine(FormattedCharSequence text, int color) {
    }
}
