package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;
import java.util.Locale;

public final class VendorScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int HEADER = 36;
    private static final int FOOTER = 30;
    private int selectedSlot = -1;
    private ItemStack selectedStack = ItemStack.EMPTY;
    private boolean confirmOpen;
    private boolean shopPurchase;
    private int shopIndex = -1;
    private int quantity = 1;
    private int maximum = 1;

    public VendorScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(
                menu,
                inventory,
                title,
                fitWidth(620, 16),
                fitHeight(350, 16)
        );
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFFF4ECDD);
        graphics.fill(x, y, x + imageWidth, y + HEADER, 0xFF5B3A1F);
        graphics.fill(x, y + yOffset(), x + imageWidth, y + imageHeight - FOOTER, 0xFFFFFCF5);
        graphics.fill(x, y + imageHeight - FOOTER, x + imageWidth, y + imageHeight, 0xFFE2D6BF);
        graphics.fill(x, y + HEADER, x + imageWidth, y + HEADER + 2, 0xFFD49A45);

        Font font = minecraft.font;
        text(graphics, font, "910黑市小摊", x + 12, y + 8, 0xFFFFF4D6);
        text(graphics, font, "把基础物资交给掮客，按当前市场卖出价累计贡献",
                x + 12, y + 21, 0xFFE9D5AD);
        drawClose(graphics, font, mouseX, mouseY);

        int cell = cellSize();
        int gridWidth = cell * 9;
        int gridHeight = cell * 4;
        int panelWidth = Math.max(120, Math.min(180, imageWidth / 3));
        int gridX = x + Math.max(10, (imageWidth - panelWidth - gridWidth) / 2);
        int gridY = y + yOffset();
        for (int slot = 0; slot < 36; slot++) {
            int column = slot % 9;
            int row = slot / 9;
            int slotX = gridX + column * cell;
            int slotY = gridY + row * cell;
            ItemStack stack = menu.getSlot(slot).getItem();
            graphics.fill(slotX, slotY, slotX + cell - 2, slotY + cell - 2, 0xFFE4D6BF);
            graphics.fill(slotX + 1, slotY + 1, slotX + cell - 3, slotY + cell - 3,
                    stack.isEmpty() ? 0x66FFFFFF : 0xFFFFFDF8);
            if (slot == selectedSlot) {
                graphics.fill(slotX - 1, slotY - 1,
                        slotX + cell - 1, slotY + cell - 1, 0xFFD49A45);
            }
            if (!stack.isEmpty()) {
                graphics.item(stack, slotX + (cell - 18) / 2, slotY + (cell - 18) / 2);
                text(graphics, font, String.valueOf(stack.getCount()),
                        slotX + cell - 13, slotY + cell - 13, 0xFFFFFFFF);
                if (inside(mouseX, mouseY, slotX, slotY, cell - 2, cell - 2)) {
                    graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
                }
            }
        }
        int shopY = gridY + gridHeight + 20;
        text(graphics, font, "掮客货架 · 第一阶段物资",
                gridX, shopY - 11, 0xFF5B3A1F);
        for (int index = 0; index < 9; index++) {
            int slotX = gridX + index * cell;
            ItemStack stack = menu.getSlot(36 + index).getItem();
            graphics.fill(slotX, shopY, slotX + cell - 2, shopY + cell - 2, 0xFFD49A45);
            graphics.fill(slotX + 1, shopY + 1, slotX + cell - 3, shopY + cell - 3,
                    0xFFFFFDF8);
            if (!stack.isEmpty()) {
                graphics.item(stack, slotX + (cell - 18) / 2, shopY + (cell - 18) / 2);
                if (inside(mouseX, mouseY, slotX, shopY, cell - 2, cell - 2)) {
                    graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
                }
            }
        }
        drawProgress(graphics, font, x + imageWidth - panelWidth - 8, gridY, panelWidth);
        drawConfirmation(graphics, font, mouseX, mouseY);
    }

    private void drawProgress(
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int y,
            int width
    ) {
        graphics.fill(x, y, x + width, y + 142, 0xFFF8F1E4);
        graphics.fill(x, y, x + width, y + 4, 0xFFD49A45);
        graphics.item(new ItemStack(Items.EMERALD), x + 10, y + 12);
        String progressLine = progressLine();
        text(graphics, font, trim(font, progressLine, width - 36),
                x + 32, y + 14, 0xFF5B3A1F);
        double progress = progress();
        text(graphics, font, rewarded() ? "奖励：已领取" : "奖励：910菜市场终端",
                x + 10, y + 37, 0xFF9A6E27);
        graphics.fill(x + 10, y + 54, x + width - 10, y + 62, 0xFFE2D6BF);
        graphics.fill(x + 10, y + 54,
                x + 10 + (int) ((width - 20) * Math.min(1.0, progress / 100.0)),
                y + 62, rewarded() ? 0xFF36795F : 0xFFD49A45);
        text(graphics, font, "只接收基础物资与装饰", x + 10, y + 72, 0xFF746858);
        text(graphics, font, "点击物品查看实时估价", x + 10, y + 86, 0xFF746858);
        text(graphics, font, "再次确认后才扣除物品", x + 10, y + 100, 0xFF746858);
        if (rewarded()) {
            text(graphics, font, "已完成一次终端获取", x + 10, y + 118, 0xFF36795F);
        } else {
            text(graphics, font, "达到 100 后自动赠送并授权", x + 10, y + 118, 0xFF9A6E27);
        }
    }

    private void drawConfirmation(
            GuiGraphicsExtractor graphics,
            Font font,
            int mouseX,
            int mouseY
    ) {
        if (!confirmOpen || selectedStack.isEmpty()) {
            return;
        }
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0x99000000);
        int panelWidth = Math.min(330, imageWidth - 20);
        int panelHeight = 154;
        int panelX = leftPos + (imageWidth - panelWidth) / 2;
        int panelY = topPos + (imageHeight - panelHeight) / 2;
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xFFF8F1E4);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + 26, 0xFF5B3A1F);
        text(graphics, font, shopPurchase ? "确认购买" : "确认交给黑市",
                panelX + 10, panelY + 8, 0xFFFFF4D6);
        graphics.item(selectedStack, panelX + 12, panelY + 31);
        text(graphics, font, trim(font, selectedStack.getHoverName().getString(),
                        panelWidth - 60),
                panelX + 34, panelY + 30, 0xFF2E2B27);
        double unit = unitPrice();
        text(graphics, font, "单价 " + money(unit) + " · 预计贡献 "
                        + money(unit * quantity),
                panelX + 12, panelY + 50, 0xFF746858);
        text(graphics, font, "数量：" + quantity + " / " + maximum,
                panelX + 12, panelY + 67, 0xFF5B3A1F);
        drawDialogButton(graphics, font, "-8", panelX + 12, panelY + 82,
                36, 20, mouseX, mouseY);
        drawDialogButton(graphics, font, "-1", panelX + 52, panelY + 82,
                36, 20, mouseX, mouseY);
        drawDialogButton(graphics, font, "+1", panelX + 92, panelY + 82,
                36, 20, mouseX, mouseY);
        drawDialogButton(graphics, font, "+8", panelX + 132, panelY + 82,
                36, 20, mouseX, mouseY);
        drawDialogButton(graphics, font, "整组", panelX + 172, panelY + 82,
                44, 20, mouseX, mouseY);
        drawDialogButton(graphics, font, "取消", panelX + 12, panelY + 122,
                80, 22, mouseX, mouseY);
        drawDialogButton(graphics, font, shopPurchase ? "确认购买" : "确认交付",
                panelX + panelWidth - 112, panelY + 122, 100, 22, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (confirmOpen) {
            return confirmationClicked(event);
        }
        int cell = cellSize();
        int gridWidth = cell * 9;
        int panelWidth = Math.max(120, Math.min(180, imageWidth / 3));
        int gridX = leftPos + Math.max(10, (imageWidth - panelWidth - gridWidth) / 2);
        int gridY = topPos + yOffset();
        for (int slot = 0; slot < 36; slot++) {
            int column = slot % 9;
            int row = slot / 9;
            int slotX = gridX + column * cell;
            int slotY = gridY + row * cell;
            if (inside(event.x(), event.y(), slotX, slotY, cell - 2, cell - 2)) {
                ItemStack stack = menu.getSlot(slot).getItem();
                if (!stack.isEmpty() && !rewarded() && !hasText(stack, "黑市不接收")) {
                    selectedSlot = slot;
                    shopPurchase = false;
                    shopIndex = -1;
                    selectedStack = stack.copyWithCount(1);
                    maximum = stack.getCount();
                    quantity = 1;
                    confirmOpen = true;
                    minecraft.getConnection().sendCommand("910 townmarket vendor prepare " + slot);
                }
                return true;
            }
        }
        int shopY = gridY + cell * 4 + 20;
        for (int index = 0; index < 9; index++) {
            int slotX = gridX + index * cell;
            if (inside(event.x(), event.y(), slotX, shopY, cell - 2, cell - 2)) {
                ItemStack stack = menu.getSlot(36 + index).getItem();
                if (!stack.isEmpty()) {
                    shopPurchase = true;
                    shopIndex = index;
                    selectedSlot = -1;
                    selectedStack = stack.copyWithCount(1);
                    maximum = Math.min(64, remainingLimit(stack, "今日可买："));
                    if (maximum <= 0) {
                        return true;
                    }
                    quantity = 1;
                    confirmOpen = true;
                    minecraft.getConnection().sendCommand(
                            "910 townmarket vendor buy-prepare " + index
                    );
                }
                return true;
            }
        }
        if (inside(event.x(), event.y(), leftPos + imageWidth - 60,
                topPos + 5, 52, 18)) {
            onClose();
            return true;
        }
        return false;
    }

    private boolean confirmationClicked(MouseButtonEvent event) {
        int panelWidth = Math.min(330, imageWidth - 20);
        int panelHeight = 154;
        int panelX = leftPos + (imageWidth - panelWidth) / 2;
        int panelY = topPos + (imageHeight - panelHeight) / 2;
        if (inside(event.x(), event.y(), panelX + 12, panelY + 82, 36, 20)) {
            adjust(-8);
        } else if (inside(event.x(), event.y(), panelX + 52, panelY + 82, 36, 20)) {
            adjust(-1);
        } else if (inside(event.x(), event.y(), panelX + 92, panelY + 82, 36, 20)) {
            adjust(1);
        } else if (inside(event.x(), event.y(), panelX + 132, panelY + 82, 36, 20)) {
            adjust(8);
        } else if (inside(event.x(), event.y(), panelX + 172, panelY + 82, 44, 20)) {
            quantity = maximum;
        } else if (inside(event.x(), event.y(), panelX + 12, panelY + 122, 80, 22)) {
            confirmOpen = false;
        } else if (inside(event.x(), event.y(), panelX + panelWidth - 112,
                panelY + 122, 100, 22)) {
            minecraft.getConnection().sendCommand(
                    shopPurchase
                            ? "910 townmarket vendor buy-confirm " + shopIndex
                            + " " + quantity
                            : "910 townmarket vendor confirm "
                            + selectedSlot + " " + quantity
            );
            onClose();
        }
        return true;
    }

    private void adjust(int delta) {
        quantity = Math.max(1, Math.min(maximum, quantity + delta));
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
        if (confirmOpen) {
            if (event.isEscape()) {
                confirmOpen = false;
            } else if (event.isConfirmation()) {
                minecraft.getConnection().sendCommand(
                        shopPurchase
                                ? "910 townmarket vendor buy-confirm " + shopIndex
                                + " " + quantity
                                : "910 townmarket vendor confirm "
                                + selectedSlot + " " + quantity
                );
                onClose();
            }
            return true;
        }
        if (event.isEscape()) {
            onClose();
            return true;
        }
        hoveredSlot = null;
        return super.keyPressed(event);
    }

    private int yOffset() {
        return HEADER + 8;
    }

    private int cellSize() {
        int availableWidth = imageWidth - Math.max(120, Math.min(180, imageWidth / 3)) - 30;
        return Math.max(20, Math.min(40, Math.min(availableWidth / 9,
                (imageHeight - HEADER - FOOTER - 40) / 5)));
    }

    private String progressLine() {
        for (Component component : lore(menu.getSlot(45).getItem())) {
            String value = component.getString();
            if (value.startsWith("黑市贡献：")) {
                return value;
            }
        }
        return "黑市贡献：0.00 / 100";
    }

    private double progress() {
        String value = progressLine().replace("黑市贡献：", "").split("/")[0].trim();
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException ignored) {
            return 0.0;
        }
    }

    private boolean rewarded() {
        return lore(menu.getSlot(45).getItem()).stream()
                .anyMatch(line -> line.getString().contains("领取过"));
    }

    private double unitPrice() {
        String prefix = shopPurchase ? "910 黑市售价：" : "910 黑市价：";
        for (Component component : lore(selectedStack)) {
            String line = component.getString();
            if (line.startsWith(prefix)) {
                try {
                    return Double.parseDouble(line.substring(prefix.length()).trim());
                } catch (NumberFormatException ignored) {
                    return 0.0;
                }
            }
        }
        return 0.0;
    }

    private static int remainingLimit(ItemStack stack, String prefix) {
        for (Component component : lore(stack)) {
            String line = component.getString();
            if (line.startsWith(prefix)) {
                try {
                    return Integer.parseInt(line.substring(prefix.length()).trim());
                } catch (NumberFormatException ignored) {
                    return 1;
                }
            }
        }
        return 1;
    }

    private void drawClose(
            GuiGraphicsExtractor graphics,
            Font font,
            int mouseX,
            int mouseY
    ) {
        int x = leftPos + imageWidth - 60;
        int y = topPos + 5;
        boolean hover = inside(mouseX, mouseY, x, y, 52, 18);
        graphics.fill(x, y, x + 52, y + 18,
                hover ? 0xFF8B5A32 : 0xFF744829);
        text(graphics, font, "关闭", x + 14, y + 5, 0xFFFFF4D6);
    }

    private static void drawDialogButton(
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
        graphics.fill(x, y, x + width, y + height,
                hover ? 0xFF8B5A32 : 0xFF5B3A1F);
        text(graphics, font, label,
                x + (width - font.width(label)) / 2,
                y + (height - 8) / 2, 0xFFFFF4D6);
    }

    private static List<Component> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private static boolean hasText(ItemStack stack, String text) {
        return lore(stack).stream().anyMatch(line -> line.getString().contains(text));
    }

    private static String trim(Font font, String value, int width) {
        return font.plainSubstrByWidth(value, Math.max(8, width));
    }

    private static String money(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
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

    private static int fitWidth(int preferred, int margin) {
        var window = Minecraft.getInstance().getWindow();
        return ResponsiveLayout.size(
                window.getGuiScaledWidth() - margin,
                preferred,
                760,
                88
        );
    }

    private static int fitHeight(int preferred, int margin) {
        var window = Minecraft.getInstance().getWindow();
        return ResponsiveLayout.size(
                window.getGuiScaledHeight() - margin,
                preferred,
                430,
                84
        );
    }
}
