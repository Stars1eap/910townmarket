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

import java.util.ArrayList;
import java.util.List;

public final class StageMapScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int[] CHANNEL_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };
    private static final int HEADER = 38;
    private static final int FOOTER = 34;
    private static final int BASE_WIDTH = 720;
    private static final int BASE_HEIGHT = 430;
    private static final int ROW_HEIGHT = 48;
    private int selectedSlot = -1;
    private int scroll;

    public StageMapScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(
                menu,
                inventory,
                title,
                BASE_WIDTH,
                BASE_HEIGHT
        );
    }

    @Override
    protected void init() {
        super.init();
        leftPos = 0;
        topPos = 0;
        if (selectedSlot < 0 || menu.getSlot(selectedSlot).getItem().isEmpty()) {
            selectedSlot = currentTaskSlot();
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiViewport viewport = viewport();
        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        int virtualMouseX = (int) viewport.toVirtualX(mouseX);
        int virtualMouseY = (int) viewport.toVirtualY(mouseY);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFFF4ECDD);
        graphics.fill(x, y, x + imageWidth, y + HEADER, 0xFF176B63);
        graphics.fill(x, y + HEADER, x + imageWidth, y + imageHeight - FOOTER, 0xFFFFFCF5);
        graphics.fill(x, y + imageHeight - FOOTER, x + imageWidth, y + imageHeight, 0xFFE2D6BF);
        graphics.fill(x, y + HEADER, x + imageWidth, y + HEADER + 2, 0xFF2A8C80);

        Font font = minecraft.font;
        text(graphics, font, "910物资任务指引", x + 12, y + 8, 0xFFFFFFFF);
        text(graphics, font, "按阶段顺序解锁基础物资 · 高级成品不进入市场",
                x + 12, y + 22, 0xFFD8F1EC);
        drawStageProgress(graphics, font, x + imageWidth - 116, y + 9);

        List<Integer> slots = channelSlots();
        Layout layout = layout(slots.size());
        drawQuestList(
                graphics,
                font,
                slots,
                layout,
                virtualMouseX,
                virtualMouseY,
                mouseX,
                mouseY
        );
        drawQuestDetail(graphics, font, layout, imageWidth < 560);

        int buttonY = y + imageHeight - 26;
        drawButton(
                graphics, font, 49, x + 8, buttonY, 74, 20,
                virtualMouseX, virtualMouseY, mouseX, mouseY
        );
        drawTextButton(graphics, font, "上一任务", x + 88, buttonY, 52, 20,
                virtualMouseX, virtualMouseY);
        drawTextButton(graphics, font, "下一任务", x + 142, buttonY, 52, 20,
                virtualMouseX, virtualMouseY);
        drawButton(
                graphics, font, 53, x + imageWidth - 66, y + 5, 58, 20,
                virtualMouseX, virtualMouseY, mouseX, mouseY
        );
        graphics.pose().popMatrix();
    }

    private void drawStageProgress(
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int y
    ) {
        List<Integer> slots = channelSlots();
        int completed = 0;
        for (int slot : slots) {
            if (isUnlocked(menu.getSlot(slot).getItem())) {
                completed++;
            }
        }
        String label = "阶段 " + Math.min(completed + 1, slots.size()) + "/" + slots.size();
        text(graphics, font, label, x, y, 0xFFFFFFFF);
        int barY = y + 14;
        int barWidth = 104;
        graphics.fill(x, barY, x + barWidth, barY + 4, 0x553D8178);
        if (!slots.isEmpty()) {
            graphics.fill(x, barY, x + barWidth * completed / slots.size(), barY + 4,
                    0xFFE6C56C);
        }
    }

    private void drawQuestList(
            GuiGraphicsExtractor graphics,
            Font font,
            List<Integer> slots,
            Layout layout,
            int mouseX,
            int mouseY,
            int tooltipX,
            int tooltipY
    ) {
        graphics.fill(layout.x(), layout.y(), layout.x() + layout.width(),
                layout.y() + layout.height(), 0xFFF4EBDD);
        graphics.fill(layout.x(), layout.y(), layout.x() + layout.width(),
                layout.y() + 24, 0xFF2A8C80);
        text(graphics, font, "章节任务", layout.x() + 10, layout.y() + 8, 0xFFFFFFFF);

        clampScroll(slots.size(), layout.capacity());
        int visible = Math.min(layout.capacity(), slots.size() - scroll);
        for (int row = 0; row < visible; row++) {
            int slot = slots.get(scroll + row);
            ItemStack stack = menu.getSlot(slot).getItem();
            int rowY = layout.rowY(row);
            boolean unlocked = isUnlocked(stack);
            boolean selected = slot == selectedSlot;
            int background = selected ? 0xFFE0F0EA : (row % 2 == 0 ? 0xFFFBF6ED : 0xFFFFFCF7);
            graphics.fill(layout.x() + 7, rowY, layout.x() + layout.width() - 7,
                    rowY + layout.rowHeight() - 5, background);
            if (selected) {
                graphics.fill(layout.x() + 7, rowY, layout.x() + 10,
                        rowY + layout.rowHeight() - 5, 0xFF176B63);
            }

            int nodeX = layout.x() + 25;
            int nodeY = rowY + layout.rowHeight() / 2 - 5;
            graphics.fill(nodeX - 6, nodeY - 6, nodeX + 6, nodeY + 6,
                    unlocked ? 0xFF2A8C80 : 0xFFE3CF9B);
            String number = String.valueOf(scroll + row + 1);
            text(graphics, font, number, nodeX - font.width(number) / 2,
                    nodeY - 4, unlocked ? 0xFFFFFFFF : 0xFF5F4E2C);

            int iconX = layout.x() + 47;
            graphics.fill(iconX - 3, rowY + 8, iconX + 23, rowY + 34, 0xFFE4D6BF);
            graphics.item(stack, iconX, rowY + 11);
            String title = stack.getHoverName().getString().replace("[锁]", "").trim();
            text(graphics, font, trim(font, title, layout.width() - 126),
                    layout.x() + 78, rowY + 6, unlocked ? 0xFF245D54 : 0xFF514536);
            text(graphics, font, unlocked ? "已完成" : "进行中",
                    layout.x() + 78, rowY + 18,
                    unlocked ? 0xFF36795F : 0xFF9A6E27);
            text(graphics, font, trim(font, firstCondition(stack), layout.width() - 86),
                    layout.x() + 78, rowY + 30, 0xFF8A7C68);

            if (row > 0) {
                graphics.fill(nodeX, rowY - 5, nodeX + 1,
                        rowY + layout.rowHeight() / 2 - 5, 0xFFB7D2CA);
            }
            if (inside(mouseX, mouseY, layout.x() + 7, rowY,
                    layout.width() - 14, layout.rowHeight() - 5)) {
                graphics.setTooltipForNextFrame(font, stack, tooltipX, tooltipY);
            }
        }
    }

    private void drawQuestDetail(
            GuiGraphicsExtractor graphics,
            Font font,
            Layout layout,
            boolean compact
    ) {
        int detailX = compact ? layout.x() : layout.detailX();
        int detailY = compact ? layout.y() + layout.height() + 7 : layout.y();
        int detailWidth = layout.detailWidth();
        int detailHeight = compact
                ? Math.max(44, imageHeight - HEADER - FOOTER - layout.height() - 13)
                : layout.height() - 7;
        ItemStack selected = selectedSlot < 0
                ? ItemStack.EMPTY
                : menu.getSlot(selectedSlot).getItem();
        graphics.fill(detailX, detailY, detailX + detailWidth, detailY + detailHeight,
                0xFFF8F1E4);
        graphics.fill(detailX, detailY, detailX + detailWidth, detailY + 4, 0xFFB79D6B);
        if (selected.isEmpty()) {
            text(graphics, font, "选择一个章节任务查看详情",
                    detailX + 12, detailY + 16, 0xFF746858);
            return;
        }

        boolean unlocked = isUnlocked(selected);
        graphics.fill(detailX + 12, detailY + 12, detailX + 48, detailY + 48,
                unlocked ? 0xFFE0F0EA : 0xFFF2E3C5);
        graphics.item(selected, detailX + 22, detailY + 22);
        text(graphics, font, trim(font, selected.getHoverName().getString(),
                        detailWidth - 80),
                detailX + 58, detailY + 13, 0xFF245D54);
        text(graphics, font, unlocked ? "已完成 · 基础物资已开放" : "当前阶段任务",
                detailX + 58, detailY + 27,
                unlocked ? 0xFF36795F : 0xFF9A6E27);

        int textY = detailY + 55;
        int lines = 0;
        for (String line : lore(selected)) {
            if (line.startsWith("当前：")) {
                continue;
            }
            String rendered = line.startsWith("• ") ? "☐ " + line.substring(2) : line;
            for (String wrapped : wrap(font, rendered, detailWidth - 24)) {
                if (textY > detailY + detailHeight - 30 || lines >= (compact ? 3 : 7)) {
                    break;
                }
                text(graphics, font, wrapped, detailX + 12, textY,
                        line.startsWith("• ") ? 0xFF746858 : 0xFF4E5B50);
                textY += 12;
                lines++;
            }
        }
        text(graphics, font, "本阶段只开放对应的基础物资", detailX + 12,
                detailY + detailHeight - 18, 0xFF2A8C80);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = inverseX(event.x());
        double mouseY = inverseY(event.y());
        List<Integer> slots = channelSlots();
        Layout layout = layout(slots.size());
        for (int row = 0; row < Math.min(layout.capacity(), slots.size() - scroll); row++) {
            int rowY = layout.rowY(row);
            if (inside(mouseX, mouseY, layout.x() + 7, rowY,
                    layout.width() - 14, layout.rowHeight() - 5)) {
                selectedSlot = slots.get(scroll + row);
                return true;
            }
        }
        int buttonY = topPos + imageHeight - 26;
        if (inside(mouseX, mouseY, leftPos + 8, buttonY, 74, 20)) {
            clickButton(49);
            return true;
        }
        if (inside(mouseX, mouseY, leftPos + 88, buttonY, 52, 20)) {
            selectRelative(-1);
            return true;
        }
        if (inside(mouseX, mouseY, leftPos + 142, buttonY, 52, 20)) {
            selectRelative(1);
            return true;
        }
        if (inside(mouseX, mouseY, leftPos + imageWidth - 66,
                topPos + 5, 58, 20)) {
            clickButton(53);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY,
                                 double scrollX, double scrollY) {
        double virtualMouseX = inverseX(mouseX);
        double virtualMouseY = inverseY(mouseY);
        List<Integer> slots = channelSlots();
        Layout layout = layout(slots.size());
        if (inside(virtualMouseX, virtualMouseY, layout.x(), layout.y(),
                layout.width(), layout.height()) && slots.size() > layout.capacity()) {
            scroll -= (int) Math.signum(scrollY);
            clampScroll(slots.size(), layout.capacity());
            return true;
        }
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

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return false;
    }

    private Layout layout(int totalSlots) {
        int top = topPos + HEADER + 8;
        int availableHeight = Math.max(48, imageHeight - HEADER - FOOTER - 12);
        boolean compact = imageWidth < 560;
        if (compact) {
            int listHeight = Math.max(54, availableHeight * 58 / 100);
            return new Layout(
                    leftPos + 10,
                    top,
                    imageWidth - 20,
                    listHeight,
                    44,
                    Math.max(1, (listHeight - 26) / 44),
                    leftPos + 10,
                    imageWidth - 20
            );
        }
        int listWidth = Math.max(250, Math.min(370, imageWidth * 48 / 100));
        int gap = 10;
        return new Layout(
                leftPos + 10,
                top,
                listWidth,
                availableHeight,
                ROW_HEIGHT,
                Math.max(1, (availableHeight - 28) / ROW_HEIGHT),
                leftPos + 10 + listWidth + gap,
                imageWidth - listWidth - 30
        );
    }

    private void selectRelative(int delta) {
        List<Integer> slots = channelSlots();
        if (slots.isEmpty()) {
            return;
        }
        int index = Math.max(0, slots.indexOf(selectedSlot));
        selectedSlot = slots.get(Math.max(0, Math.min(slots.size() - 1, index + delta)));
        Layout layout = layout(slots.size());
        int selectedIndex = slots.indexOf(selectedSlot);
        if (selectedIndex < scroll) {
            scroll = selectedIndex;
        } else if (selectedIndex >= scroll + layout.capacity()) {
            scroll = selectedIndex - layout.capacity() + 1;
        }
        clampScroll(slots.size(), layout.capacity());
    }

    private int currentTaskSlot() {
        for (int slot : CHANNEL_SLOTS) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (!stack.isEmpty() && !isUnlocked(stack)) {
                return slot;
            }
        }
        List<Integer> slots = channelSlots();
        return slots.isEmpty() ? -1 : slots.getLast();
    }

    private List<Integer> channelSlots() {
        List<Integer> result = new ArrayList<>();
        for (int slot : CHANNEL_SLOTS) {
            if (!menu.getSlot(slot).getItem().isEmpty()) {
                result.add(slot);
            }
        }
        return result;
    }

    private void clampScroll(int total, int capacity) {
        scroll = Math.max(0, Math.min(scroll, Math.max(0, total - capacity)));
        int selectedIndex = channelSlots().indexOf(selectedSlot);
        if (selectedIndex >= 0) {
            if (selectedIndex < scroll) {
                scroll = selectedIndex;
            } else if (selectedIndex >= scroll + capacity) {
                scroll = selectedIndex - capacity + 1;
            }
        }
    }

    private static boolean isUnlocked(ItemStack stack) {
        return lore(stack).stream()
                .anyMatch(line -> line.contains("当前：已解锁"));
    }

    private static String firstCondition(ItemStack stack) {
        return lore(stack).stream()
                .filter(line -> line.startsWith("• "))
                .findFirst()
                .orElse("完成本阶段条件后自动解锁");
    }

    private void drawButton(
            GuiGraphicsExtractor graphics,
            Font font,
            int index,
            int x,
            int y,
            int width,
            int height,
            int mouseX,
            int mouseY,
            int tooltipX,
            int tooltipY
    ) {
        ItemStack stack = menu.getSlot(index).getItem();
        if (stack.isEmpty()) {
            return;
        }
        boolean hover = inside(mouseX, mouseY, x, y, width, height);
        graphics.fill(x, y, x + width, y + height, hover ? 0xFF2A8C80 : 0xFF176B63);
        graphics.item(stack, x + 4, y + (height - 16) / 2);
        text(graphics, font, trim(font, stack.getHoverName().getString(), width - 25),
                x + 23, y + 6, 0xFFFFFFFF);
        if (hover) {
            graphics.setTooltipForNextFrame(font, stack, tooltipX, tooltipY);
        }
    }

    private static void drawTextButton(
            GuiGraphicsExtractor graphics,
            Font font,
            String label,
            int x,
            int y,
            int width,
            int height,
            int mouseX,
            int mouseY
    ) {
        boolean hover = inside(mouseX, mouseY, x, y, width, height);
        graphics.fill(x, y, x + width, y + height, hover ? 0xFFE4D6BF : 0xFFEDE2CB);
        text(graphics, font, label, x + Math.max(3, (width - font.width(label)) / 2),
                y + 6, hover ? 0xFF155A52 : 0xFF514536);
    }

    private void clickButton(int index) {
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
        }
    }

    private static List<String> wrap(Font font, String text, int width) {
        List<String> result = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (int offset = 0; offset < text.length(); ) {
            int codePoint = text.codePointAt(offset);
            String next = new String(Character.toChars(codePoint));
            if (!line.isEmpty() && font.width(line + next) > width) {
                result.add(line.toString());
                line = new StringBuilder();
            }
            line.append(next);
            offset += Character.charCount(codePoint);
        }
        if (!line.isEmpty()) {
            result.add(line.toString());
        }
        return result;
    }

    private static List<String> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null
                ? List.of()
                : lore.lines().stream().map(Component::getString).toList();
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

    private UiViewport viewport() {
        return UiViewport.fit(width, height, BASE_WIDTH, BASE_HEIGHT);
    }

    private double inverseX(double screenX) {
        return viewport().toVirtualX(screenX);
    }

    private double inverseY(double screenY) {
        return viewport().toVirtualY(screenY);
    }

    private record Layout(
            int x,
            int y,
            int width,
            int height,
            int rowHeight,
            int capacity,
            int detailX,
            int detailWidth
    ) {
        int rowY(int row) {
            return y + 27 + row * rowHeight;
        }
    }
}
