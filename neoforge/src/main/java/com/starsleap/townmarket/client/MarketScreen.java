package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class MarketScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int HEADER = 38;
    private static final int BASE_WIDTH = 560;
    private static final int BASE_HEIGHT = 282;
    private static final int SIDEBAR_WIDTH = 111;
    private static final int DETAILS_WIDTH = 152;
    private static final int DETAILS_CARD_WIDTH = DETAILS_WIDTH - 12;
    private static final int DETAILS_CARD_HEIGHT = 40;
    private static final int CONTROL_HEIGHT = 24;
    private static final int CONTROL_PITCH = 28;
    private static final int INK = 0xFF243B34;
    private static final int MUTED = 0xFF5B6154;
    private static final int TEAL = 0xFF18584E;
    private static final int AMBER = 0xFFE3BA70;
    private static final String[] CATEGORY_IDS = {
            "all", "building", "materials", "furniture", "fish",
            "food", "mods"
    };
    private static final int[][] CARD_POS = {
            {0, 0}, {1, 0}, {2, 0},
            {0, 1}, {1, 1}, {2, 1},
            {0, 2}, {1, 2}, {2, 2},
            {0, 3}, {1, 3}, {2, 3},
            {0, 4}, {1, 4}, {2, 4}
    };
    private final boolean sellMode;
    private final boolean focusSearchOnInit;
    private EditBox searchBox;
    private boolean searchDirty;
    private long searchChangedAt;
    private String lastSubmittedQuery = "";
    private int selectedSellSlot = -1;
    private boolean tradeConfirmOpen;
    private boolean tradeSell;
    private boolean tradeAll;
    private String tradeItemId = "";
    private ItemStack tradeStack = ItemStack.EMPTY;
    private int tradeQuantity = 1;
    private int tradeMaxQuantity = 256;
    private long openedAt;
    private long tradeOpenedAt;

    public MarketScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(
                menu,
                inventory,
                title,
                BASE_WIDTH,
                BASE_HEIGHT
        );
        this.sellMode = title.getString().contains(" · 出售");
        this.focusSearchOnInit = title.getString().contains("|focusSearch");
    }

    @Override
    protected void init() {
        super.init();
        leftPos = 0;
        topPos = 0;
        openedAt = System.currentTimeMillis();
        if (sellMode) {
            return;
        }
        int fieldX = leftPos + sidebarWidth() + 20;
        int fieldY = layoutY() + 10;
        int fieldWidth = searchFieldWidth(fieldX);
        searchBox = new EditBox(
                minecraft.font,
                fieldX,
                fieldY,
                fieldWidth,
                16,
                Component.literal("搜索")
        );
        searchBox.setHint(Component.literal("搜索 / 拼音"));
        searchBox.setMaxLength(40);
        searchBox.setBordered(false);
        searchBox.setTextColor(0xFF2E3F39);
        searchBox.setTextShadow(false);
        String existingQuery = titleQuery(title.getString());
        if (!existingQuery.isBlank()) {
            searchBox.setValue(existingQuery);
            lastSubmittedQuery = existingQuery;
            searchDirty = false;
        }
        searchBox.setResponder(value -> {
            searchDirty = true;
            searchChangedAt = Util.getMillis();
        });
        addRenderableWidget(searchBox);
        if (focusSearchOnInit) {
            searchBox.setFocused(true);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (searchDirty && Util.getMillis() - searchChangedAt >= 420L) {
            submitSearch();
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
        if (sellMode) {
            extractSellContents(graphics, mouseX, mouseY);
            extractTradeConfirmation(graphics, mouseX, mouseY);
            graphics.pose().popMatrix();
            return;
        }
        int x = leftPos;
        int y = layoutY();
        int layoutHeight = layoutHeight();
        int sidebar = sidebarWidth();
        int right = rightWidth();
        int rightX = x + imageWidth - right;
        int contentX = x + sidebar + 6;
        int contentY = y + HEADER + 8;
        int cardWidth = cardWidth();
        int cardHeight = cardHeight();

        drawFrame(graphics, x, y, layoutHeight);
        graphics.fill(x + 1, y + HEADER + 2, x + sidebar, y + layoutHeight - 30, 0xFFE9E2D1);
        graphics.fill(x + sidebar - 1, y + HEADER + 2, x + sidebar, y + layoutHeight - 30, 0xFFD8D2BF);
        graphics.fill(rightX - 2, y + HEADER + 2, x + imageWidth - 1,
                y + layoutHeight - 30, 0xFFEBE4D4);

        int fieldX = x + sidebar + 20;
        int fieldY = y + 10;
        int fieldWidth = searchFieldWidth(fieldX);
        int searchBorder = searchBox.isFocused() ? AMBER : 0xFF92ACA0;
        graphics.fill(fieldX - 5, fieldY - 4, fieldX + fieldWidth + 5, fieldY + 19, searchBorder);
        graphics.fill(fieldX - 4, fieldY - 3, fieldX + fieldWidth + 4, fieldY + 18, 0xFFFFFEFA);
        searchBox.extractRenderState(
                graphics,
                (int) viewport.toVirtualX(mouseX),
                (int) viewport.toVirtualY(mouseY),
                partialTick
        );

        Font font = minecraft.font;
        text(graphics, font, "910 菜市场", x + 11, y + 15, 0xFFFFF4DF);
        text(graphics, font, "商品分类", x + 11, y + HEADER + 6, MUTED);

        boolean hasProducts = false;
        for (int i = 0; i < 15; i++) {
            int cardX = contentX + CARD_POS[i][0] * cardWidth;
            int cardY = contentY + CARD_POS[i][1] * cardHeight;
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.isEmpty()) {
                continue;
            }
            hasProducts = true;
            boolean locked = hasText(stack, "未解锁");
            boolean hovered = canHover(mouseX, mouseY, cardX, cardY, cardWidth - 3, cardHeight - 3);
            int background = locked ? 0xFFEAE8E0 : hovered ? 0xFFF5F9F0 : 0xFFFFFDF6;
            int border = hovered ? 0xFF5D9181 : 0xFFD5CDB9;
            graphics.fill(cardX, cardY, cardX + cardWidth - 3, cardY + cardHeight - 3, border);
            graphics.fill(cardX + 1, cardY + 1, cardX + cardWidth - 4,
                    cardY + cardHeight - 4, background);
            graphics.fill(cardX + 5, cardY + 4, cardX + 23, cardY + 22,
                    locked ? 0xFFDCDAD1 : 0xFFF0EEE2);
            graphics.item(stack, cardX + 6, cardY + 5);
            text(graphics, font, trim(font, stack.getHoverName().getString(), cardWidth - 33),
                    cardX + 27, cardY + 9, locked ? MUTED : INK);
            String buy = priceLabel(stack, "910 买入：", "买 ");
            String sell = priceLabel(stack, "910 卖出：", "卖 ");
            int priceY = cardY + cardHeight - 15;
            int priceWidth = (cardWidth - 14) / 2;
            if (locked) {
                text(graphics, font, "尚未解锁", cardX + 6, priceY, MUTED);
            } else if (buy.isEmpty()) {
                String collectionCount = priceLabel(stack, "已收录 ", "已收录 ");
                if (!collectionCount.isEmpty()) {
                    text(graphics, font, trim(font, collectionCount, cardWidth - 14), cardX + 6, priceY, MUTED);
                } else if (!sell.isEmpty()) {
                    text(graphics, font, trim(font, sell, cardWidth - 14), cardX + 6, priceY, 0xFF855B2F);
                }
            } else {
                text(graphics, font, trim(font, buy, priceWidth), cardX + 6, priceY, TEAL);
                text(graphics, font, trim(font, sell, priceWidth), cardX + 8 + priceWidth, priceY, 0xFF855B2F);
            }
            if (hovered) {
                graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
        }
        if (!hasProducts) {
            int emptyY = contentY + Math.max(20, imageHeight / 3);
            text(graphics, font, "当前筛选没有商品",
                    contentX + Math.max(8, (imageWidth - sidebar - right - 100) / 4),
                    emptyY, 0xFF8D8980);
        }

        for (int i = 35; i < 45; i++) {
            ItemStack tab = menu.getSlot(i).getItem();
            int tabHeight = tabHeight();
            int tabY = categoryY(i);
            if (tab.isEmpty()) {
                continue;
            }
            String rawName = tab.getHoverName().getString();
            boolean selected = rawName.startsWith("▶");
            boolean locked = rawName.startsWith("[锁]") || rawName.startsWith("▶ [锁]");
            String name = rawName.replace("▶", "").replace("[锁]", "").trim();
            boolean hovered = canHover(mouseX, mouseY, x + 5, tabY, sidebar - 11, tabHeight);
            if (selected || hovered) {
                graphics.fill(x + 5, tabY, x + sidebar - 6, tabY + tabHeight - 1,
                        selected ? 0xFFD3E3D7 : 0xFFE1E5D6);
            }
            if (selected) {
                graphics.fill(x + 5, tabY, x + 7, tabY + tabHeight - 1, TEAL);
            }
            graphics.item(tab.getItem().getDefaultInstance(), x + 9, tabY + 2);
            text(graphics, font, trim(font, name, sidebar - 36), x + 30, tabY + 7,
                    locked ? MUTED : selected ? TEAL : INK);
            if (hovered) {
                graphics.setTooltipForNextFrame(font, Component.literal(name), mouseX, mouseY);
            }
        }

        int panelTop = y + HEADER + 8;
        int detailX = rightX + 5;
        drawPanelText(graphics, font, menu.getSlot(48).getItem(), detailX, panelTop, mouseX, mouseY);
        drawPanelText(graphics, font, menu.getSlot(49).getItem(), detailX, panelTop + 42, mouseX, mouseY);
        int filterY = panelTop + 84;
        ItemStack filter = menu.getSlot(52).getItem();
        if (!filter.isEmpty()) {
            String label = filter.getHoverName().getString().contains("仅显示") ? "筛选：已解锁" : "筛选：全部";
            drawCompactButton(graphics, font, filter, detailX, filterY, DETAILS_CARD_WIDTH, mouseX, mouseY, label);
        }
        ItemStack trade = menu.getSlot(34).getItem();
        if (!trade.isEmpty()) {
            String name = trade.getHoverName().getString();
            int colon = name.indexOf('：');
            String label = colon >= 0 ? name.substring(colon + 1) : name;
            drawCompactButton(graphics, font, trade, detailX, filterY + CONTROL_PITCH,
                    DETAILS_CARD_WIDTH, mouseX, mouseY, "交易：" + label);
        }
        int controlY = filterY + CONTROL_PITCH * 2;
        int compactWidth = compactButtonWidth();
        drawCompactButton(graphics, font, menu.getSlot(33).getItem(), detailX, controlY, compactWidth,
                mouseX, mouseY, "团队");
        drawCompactButton(graphics, font, menu.getSlot(32).getItem(), detailX + compactWidth + 2,
                controlY, compactWidth, mouseX, mouseY, "订单");
        drawCompactButton(graphics, font, menu.getSlot(31).getItem(), detailX + 2 * (compactWidth + 2),
                controlY, compactWidth, mouseX, mouseY, "领取");
        int buttonY = y + layoutHeight - 28;
        int pageButtonWidth = Math.max(40, (right - 8) / 2);
        drawActionButton(graphics, font, 46, x + 8, buttonY, 52, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 50, x + 66, buttonY, 52, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 51, x + 124, buttonY, 52, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 30, x + 182, buttonY, 64, 20, mouseX, mouseY);
        String page = priceLabel(menu.getSlot(45).getItem(), "当前 ", "第 ");
        if (!page.isEmpty()) {
            text(graphics, font, page + " 页", rightX - 12 - font.width(page + " 页"), buttonY + 6, MUTED);
        }
        drawActionButton(graphics, font, 45, rightX + 2, buttonY,
                pageButtonWidth - 4, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 47, rightX + pageButtonWidth + 2, buttonY,
                pageButtonWidth - 4, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 53, x + imageWidth - 66, y + 6, 58, 20,
                mouseX, mouseY);
        extractTradeConfirmation(graphics, mouseX, mouseY);
        graphics.pose().popMatrix();
    }

    private void extractSellContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = leftPos;
        int y = layoutY();
        int layoutHeight = layoutHeight();
        drawFrame(graphics, x, y, layoutHeight);
        Font font = minecraft.font;
        text(graphics, font, "910 菜市场 · 出售", x + 11, y + 8, 0xFFFFF4DF);
        text(graphics, font, "选择背包中的物品后确认数量", x + 11, y + 22, 0xFFC5DED0);

        int cellSize = sellCellSize();
        int gridWidth = cellSize * 9;
        int startX = x + (imageWidth - gridWidth) / 2;
        int startY = y + HEADER + 7;
        for (int index = 0; index < 36; index++) {
            int column = index % 9;
            int row = index / 9;
            int slotX = startX + column * cellSize;
            int slotY = startY + row * cellSize;
            ItemStack stack = menu.getSlot(index).getItem();
            boolean hovered = canHover(mouseX, mouseY, slotX, slotY, cellSize - 2, cellSize - 2);
            boolean selected = index == selectedSellSlot;
            graphics.fill(slotX, slotY, slotX + cellSize - 2, slotY + cellSize - 2,
                    selected || hovered ? 0xFF508B78 : 0xFFD6CFBA);
            graphics.fill(slotX + 1, slotY + 1, slotX + cellSize - 3, slotY + cellSize - 3,
                    selected ? 0xFFDAEDDF : stack.isEmpty() ? 0xFFEDE7DA : 0xFFFFFCF5);
            if (!stack.isEmpty()) {
                graphics.item(stack, slotX + (cellSize - 16) / 2, slotY + (cellSize - 16) / 2);
                String count = Integer.toString(stack.getCount());
                text(graphics, font, count, slotX + cellSize - 6 - font.width(count),
                        slotY + cellSize - 13, INK);
                if (hovered) {
                    graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
                }
            }
        }

        String selectedText = selectedSellSlot < 0 ? "尚未选择物品"
                : menu.getSlot(selectedSellSlot).getItem().getHoverName().getString();
        text(graphics, font, trim(font, selectedText, imageWidth - 24),
                x + 10, y + layoutHeight - 45, MUTED);
        int buttonY = y + layoutHeight - 28;
        drawActionButton(graphics, font, 45, x + 8, buttonY, 76, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 46, x + 90, buttonY, 76, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 47, x + 172, buttonY, 76, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 53, x + imageWidth - 66, y + 6, 58, 20,
                mouseX, mouseY);
    }

    private void openTradeConfirmation(
            ItemStack stack,
            String itemId,
            boolean sell,
            int maximum
    ) {
        if (stack.isEmpty()) {
            return;
        }
        cancelPendingSearch();
        tradeConfirmOpen = true;
        tradeOpenedAt = System.currentTimeMillis();
        tradeSell = sell;
        tradeAll = false;
        tradeItemId = itemId;
        tradeStack = stack.copyWithCount(1);
        tradeMaxQuantity = Math.max(1, Math.min(256, maximum));
        tradeQuantity = 1;
    }

    private void openAllSellConfirmation() {
        cancelPendingSearch();
        minecraft.getConnection().sendCommand("910 townmarket prepare-sell-all");
        tradeConfirmOpen = true;
        tradeOpenedAt = System.currentTimeMillis();
        tradeSell = true;
        tradeAll = true;
        tradeItemId = "";
        tradeStack = new ItemStack(Items.HOPPER);
        tradeMaxQuantity = 0;
        tradeQuantity = 0;
    }

    private void extractTradeConfirmation(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY
    ) {
        if (!tradeConfirmOpen || tradeStack.isEmpty()) {
            return;
        }
        int layoutHeight = layoutHeight();
        int layoutY = layoutY();
        float reveal = UiMotion.fadeIn(tradeOpenedAt, 170L);
        graphics.fill(leftPos, layoutY, leftPos + imageWidth, layoutY + layoutHeight,
                UiMotion.alpha(0xFF111E19, 0.72F * reveal));
        int panelWidth = Math.min(340, imageWidth - 20);
        int panelHeight = tradePanelHeight();
        int panelX = leftPos + (imageWidth - panelWidth) / 2;
        int panelY = layoutY + (layoutHeight - panelHeight) / 2;
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight,
                0xFFF8F1E4);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + 26, TEAL);
        graphics.fill(panelX, panelY + 26, panelX + Math.round(panelWidth * reveal), panelY + 28, AMBER);
        Font font = minecraft.font;
        text(graphics, font, tradeAll
                        ? "确认出售全部"
                        : (tradeSell ? "确认出售" : "确认购买"),
                panelX + 10, panelY + 8, 0xFFFFFFFF);
        graphics.item(tradeStack, panelX + 12, panelY + 31);
        String itemLabel = tradeAll ? "背包内全部可回收物品"
                : tradeStack.getHoverName().getString();
        text(graphics, font, trim(font, itemLabel, panelWidth - 60),
                panelX + 34, panelY + 29, 0xFF2E2B27);
        double unitPrice = tradeAll ? -1.0 : tradeUnitPrice();
        String priceLine = tradeAll
                ? "将逐项按服务器实时价格结算"
                : (unitPrice >= 0.0
                ? "单价 " + money(unitPrice) + " · 预计 " + money(unitPrice * tradeQuantity)
                : "最终金额由服务器校验");
        text(graphics, font, trim(font, priceLine, panelWidth - 24),
                panelX + 12, panelY + 46, 0xFF746858);
        if (panelHeight >= 150) {
            text(graphics, font, trim(font, tradeDestination(), panelWidth - 24),
                    panelX + 12, panelY + 60, 0xFF4F6B5B);
        }
        int quantityY = tradeQuantityY(panelY, panelHeight);
        int actionY = tradeActionY(panelY, panelHeight);
        if (tradeAll) {
            int lineY = quantityY;
            for (var line : font.split(Component.literal("按每种商品今日剩余额度结算，跳过终端和不可售物品。"), panelWidth - 24)) {
                graphics.text(font, line, panelX + 12, lineY, MUTED, false);
                lineY += 12;
            }
        } else {
            text(graphics, font, "数量：" + tradeQuantity + " / " + tradeMaxQuantity,
                    panelX + 12, quantityY - 16, 0xFF245D54);
            String[] labels = tradeMaxQuantity >= 64
                    ? new String[]{"-8", "-1", "+1", "+8", "满组", "+64"}
                    : new String[]{"-8", "-1", "+1", "+8"};
            int gap = 3;
            int buttonWidth = Math.max(
                    16,
                    (panelWidth - 24 - gap * (labels.length - 1)) / labels.length
            );
            for (int index = 0; index < labels.length; index++) {
                drawDialogButton(
                        graphics,
                        font,
                        labels[index],
                        panelX + 12 + index * (buttonWidth + gap),
                        quantityY,
                        buttonWidth,
                        20,
                        mouseX,
                        mouseY
                );
            }
        }
        drawDialogButton(graphics, font, "取消",
                panelX + 12, actionY, 80, 22, mouseX, mouseY);
        drawDialogButton(graphics, font, tradeAll ? "确认全部出售"
                        : (tradeSell ? "确认出售" : "确认购买"),
                panelX + panelWidth - 112, actionY,
                100, 22, mouseX, mouseY);
    }

    private boolean tradeConfirmationClicked(MouseButtonEvent event) {
        int panelWidth = Math.min(340, imageWidth - 20);
        int panelHeight = tradePanelHeight();
        int panelX = leftPos + (imageWidth - panelWidth) / 2;
        int layoutHeight = layoutHeight();
        int panelY = layoutY() + (layoutHeight - panelHeight) / 2;
        int quantityY = tradeQuantityY(panelY, panelHeight);
        int actionY = tradeActionY(panelY, panelHeight);
        int quantityButton = !tradeAll
                ? quantityButtonAt(event.x(), event.y(), panelX, panelWidth, quantityY)
                : -1;
        if (quantityButton == 0) {
            adjustTradeQuantity(-8);
        } else if (quantityButton == 1) {
            adjustTradeQuantity(-1);
        } else if (quantityButton == 2) {
            adjustTradeQuantity(1);
        } else if (quantityButton == 3) {
            adjustTradeQuantity(8);
        } else if (quantityButton == 4) {
            tradeQuantity = tradeMaxQuantity;
        } else if (quantityButton == 5) {
            adjustTradeQuantity(64);
        } else if (inside(event.x(), event.y(),
                panelX + 12, actionY, 80, 22)) {
            tradeConfirmOpen = false;
        } else if (inside(event.x(), event.y(),
                panelX + panelWidth - 112, actionY, 100, 22)) {
            confirmTrade();
        } else if (!inside(event.x(), event.y(), panelX, panelY, panelWidth, panelHeight)) {
            tradeConfirmOpen = false;
        }
        return true;
    }

    private int quantityButtonAt(
            double mouseX,
            double mouseY,
            int panelX,
            int panelWidth,
            int quantityY
    ) {
        int buttonCount = tradeMaxQuantity >= 64 ? 6 : 4;
        int gap = 3;
        int buttonWidth = Math.max(
                16,
                (panelWidth - 24 - gap * (buttonCount - 1)) / buttonCount
        );
        for (int index = 0; index < buttonCount; index++) {
            int x = panelX + 12 + index * (buttonWidth + gap);
            if (inside(mouseX, mouseY, x, quantityY, buttonWidth, 20)) {
                return index;
            }
        }
        return -1;
    }

    private int tradePanelHeight() {
        return Math.max(126, Math.min(164, layoutHeight() - 6));
    }

    private static int tradeQuantityY(int panelY, int panelHeight) {
        return panelY + panelHeight - 68;
    }

    private static int tradeActionY(int panelY, int panelHeight) {
        return panelY + panelHeight - 28;
    }

    private void adjustTradeQuantity(int delta) {
        tradeQuantity = Math.max(1, Math.min(tradeMaxQuantity, tradeQuantity + delta));
    }

    private void confirmTrade() {
        if (tradeConfirmOpen && tradeAll) {
            minecraft.getConnection().sendCommand("910 townmarket confirm-sell-all");
            onClose();
        } else if (tradeConfirmOpen && !tradeItemId.isBlank()) {
            minecraft.getConnection().sendCommand(
                    tradeSell
                            ? "910 townmarket confirm-sell " + selectedSellSlot
                            + " " + tradeQuantity
                            : "910 townmarket confirm-buy \""
                            + tradeItemId + "\" " + tradeQuantity
            );
            onClose();
        }
        tradeConfirmOpen = false;
        tradeAll = false;
        if (tradeSell) {
            selectedSellSlot = -1;
        }
    }

    private double tradeUnitPrice() {
        String prefix = tradeSell ? "910 卖出：" : "910 买入：";
        for (Component component : lore(tradeStack)) {
            String line = component.getString();
            if (!line.startsWith(prefix)) {
                continue;
            }
            try {
                return Double.parseDouble(line.substring(prefix.length()).trim());
            } catch (NumberFormatException ignored) {
                return -1.0;
            }
        }
        return -1.0;
    }

    private String tradeDestination() {
        if (tradeSell) {
            if (tradeAll) {
                return "结算：确认后从背包扣除全部可回收物品";
            }
            return "结算：确认后直接从背包扣除";
        }
        for (Component component : lore(tradeStack)) {
            String line = component.getString();
            if (line.startsWith("交付：")) {
                return line;
            }
        }
        return "交付：以服务器订单信息为准";
    }

    private void drawDialogButton(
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
                hover ? 0xFF2A8C80 : 0xFF176B63);
        text(graphics, font, label,
                x + (width - font.width(label)) / 2,
                y + (height - 8) / 2,
                0xFFFFFFFF);
    }

    private boolean sellMouseClicked(MouseButtonEvent event) {
        int cellSize = sellCellSize();
        int gridWidth = cellSize * 9;
        int startX = leftPos + (imageWidth - gridWidth) / 2;
        int startY = layoutY() + HEADER + 7;
        for (int index = 0; index < 36; index++) {
            int column = index % 9;
            int row = index / 9;
            int slotX = startX + column * cellSize;
            int slotY = startY + row * cellSize;
            if (inside(event.x(), event.y(), slotX, slotY, cellSize - 2, cellSize - 2)) {
                ItemStack stack = menu.getSlot(index).getItem();
                if (!stack.isEmpty() && !hasText(stack, "910菜市场不收购")) {
                    selectedSellSlot = index;
                    Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                    if (id != null) {
                        int maximum = Math.min(
                                stack.getCount(),
                                remainingLimit(stack, "今日团队卖出上限：", 0)
                        );
                        if (maximum <= 0) {
                            return true;
                        }
                        minecraft.getConnection().sendCommand(
                                "910 townmarket prepare-sell " + index
                        );
                        openTradeConfirmation(stack, id.toString(), true, maximum);
                    }
                } else {
                    selectedSellSlot = -1;
                }
                return true;
            }
        }
        int buttonY = layoutY() + layoutHeight() - 28;
        if (inside(event.x(), event.y(), leftPos + 8, buttonY, 76, 20)) {
            if (selectedSellSlot >= 0) {
                ItemStack stack = menu.getSlot(selectedSellSlot).getItem();
                Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                if (!stack.isEmpty() && id != null
                        && !hasText(stack, "910菜市场不收购")) {
                    int maximum = Math.min(
                            stack.getCount(),
                            remainingLimit(stack, "今日团队卖出上限：", 0)
                    );
                    if (maximum <= 0) {
                        return true;
                    }
                    minecraft.getConnection().sendCommand(
                            "910 townmarket prepare-sell " + selectedSellSlot
                    );
                    openTradeConfirmation(stack, id.toString(), true, maximum);
                }
            }
            return true;
        }
        if (inside(event.x(), event.y(), leftPos + 90, buttonY, 76, 20)) {
            openAllSellConfirmation();
            return true;
        }
        if (inside(event.x(), event.y(), leftPos + 172, buttonY, 76, 20)) {
            minecraft.getConnection().sendCommand("910 townmarket return-buy");
            return true;
        }
        if (inside(event.x(), event.y(), leftPos + imageWidth - 66,
                layoutY() + 6, 58, 20)) {
            onClose();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (tradeConfirmOpen) {
            return tradeConfirmationClicked(event);
        }
        if (sellMode) {
            return sellMouseClicked(event);
        }
        if (searchBox != null) {
            int searchFieldX = leftPos + sidebarWidth() + 20;
            int searchFieldWidth = searchFieldWidth(searchFieldX);
            boolean clickedSearchField = inside(
                    event.x(),
                    event.y(),
                    searchFieldX - 4,
                    layoutY() + 6,
                    searchFieldWidth + 8,
                    23
            );
            if (searchDirty && !clickedSearchField) {
                submitSearch();
                searchBox.setFocused(false);
            }
            searchBox.setFocused(false);
        }
        int contentX = leftPos + sidebarWidth() + 6;
        int contentY = layoutY() + HEADER + 8;
        int cardWidth = cardWidth();
        int cardHeight = cardHeight();
        for (int i = 0; i < 15; i++) {
            int x = contentX + CARD_POS[i][0] * cardWidth;
            int y = contentY + CARD_POS[i][1] * cardHeight;
            if (inside(event.x(), event.y(), x, y, cardWidth - 3, cardHeight - 3)) {
                clickProduct(i);
                return true;
            }
        }
        for (int i = 35; i < 45; i++) {
            int tabHeight = tabHeight();
            int y = categoryY(i);
            if (inside(event.x(), event.y(), leftPos + 5, y, sidebarWidth() - 11, tabHeight)) {
                int categoryIndex = i - 35;
                if (categoryIndex < CATEGORY_IDS.length) {
                    clearSearch();
                    minecraft.getConnection().sendCommand(
                            "910 townmarket set-category " + CATEGORY_IDS[categoryIndex]
                    );
                }
                return true;
            }
        }
        int right = rightWidth();
        int rightX = leftPos + imageWidth - right;
        int fieldX = leftPos + sidebarWidth() + 20;
        int fieldY = layoutY() + 10;
        int fieldWidth = searchFieldWidth(fieldX);
        if (inside(event.x(), event.y(), fieldX - 4, fieldY - 4, fieldWidth + 8, 23)) {
            searchBox.setFocused(true);
            return searchBox.mouseClicked(viewport().toVirtual(event), doubleClick);
        }
        int panelTop = layoutY() + HEADER + 8;
        int detailX = rightX + 5;
        if (inside(event.x(), event.y(), detailX, panelTop, DETAILS_CARD_WIDTH, DETAILS_CARD_HEIGHT)) {
            clickButton(48);
            return true;
        }
        if (inside(event.x(), event.y(), detailX, panelTop + 42, DETAILS_CARD_WIDTH, DETAILS_CARD_HEIGHT)) {
            clickButton(49);
            return true;
        }
        int filterY = panelTop + 84;
        if (inside(event.x(), event.y(), detailX, filterY, DETAILS_CARD_WIDTH, CONTROL_HEIGHT)) {
            minecraft.getConnection().sendCommand("910 townmarket toggle-filter");
            return true;
        }
        if (inside(event.x(), event.y(), detailX, filterY + CONTROL_PITCH, DETAILS_CARD_WIDTH, CONTROL_HEIGHT)) {
            minecraft.getConnection().sendCommand("910 townmarket cycle-trade-filter");
            return true;
        }
        int compactWidth = compactButtonWidth();
        int controlY = filterY + CONTROL_PITCH * 2;
        if (inside(event.x(), event.y(), detailX, controlY, compactWidth, CONTROL_HEIGHT)) {
            minecraft.getConnection().sendCommand("910 townmarket team-manage");
            return true;
        }
        if (inside(event.x(), event.y(), detailX + compactWidth + 2, controlY, compactWidth, CONTROL_HEIGHT)) {
            minecraft.getConnection().sendCommand("910 townmarket view-orders");
            return true;
        }
        if (inside(event.x(), event.y(), detailX + 2 * (compactWidth + 2), controlY, compactWidth, CONTROL_HEIGHT)) {
            minecraft.getConnection().sendCommand("910 townmarket collect-ui");
            return true;
        }
        int buttonY = layoutY() + layoutHeight() - 28;
        int pageButtonWidth = Math.max(40, (right - 8) / 2);
        if (inside(event.x(), event.y(), leftPos + 8, buttonY, 52, 20)) {
            focusSearch();
            return true;
        }
        if (inside(event.x(), event.y(), leftPos + 66, buttonY, 52, 20)) {
            clickButton(50);
            return true;
        }
        if (inside(event.x(), event.y(), leftPos + 124, buttonY, 52, 20)) {
            clickButton(51);
            return true;
        }
        if (inside(event.x(), event.y(), leftPos + 182, buttonY, 64, 20)) {
            clickButton(30);
            return true;
        }
        if (inside(event.x(), event.y(), rightX + 2, buttonY,
                pageButtonWidth - 4, 20)) {
            clickButton(45);
            return true;
        }
        if (inside(event.x(), event.y(), rightX + pageButtonWidth + 2, buttonY,
                pageButtonWidth - 4, 20)) {
            clickButton(47);
            return true;
        }
        if (inside(event.x(), event.y(), leftPos + imageWidth - 66,
                layoutY() + 6, 58, 20)) {
            clickButton(53);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (tradeConfirmOpen && !tradeAll && vertical != 0) {
            adjustTradeQuantity(vertical > 0 ? 1 : -1);
            return true;
        }
        if (!sellMode && !tradeConfirmOpen && vertical != 0
                && inside(mouseX, mouseY, leftPos + sidebarWidth() + 6, layoutY() + HEADER + 8,
                        cardWidth() * 3, cardHeight() * 5)) {
            clickButton(vertical > 0 ? 45 : 47);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return !tradeConfirmOpen && sellMode && super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return !tradeConfirmOpen && sellMode && super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (tradeConfirmOpen) {
            if (event.isEscape()) {
                tradeConfirmOpen = false;
            } else if (event.isConfirmation()) {
                confirmTrade();
            }
            return true;
        }
        if (sellMode) {
            return super.keyPressed(event);
        }
        if (searchBox != null && searchBox.canConsumeInput()) {
            if (event.isEscape()) {
                searchBox.setFocused(false);
                return true;
            }
            if (event.isConfirmation()) {
                submitSearch();
                searchDirty = false;
                return true;
            }
            searchBox.keyPressed(event);
            return true;
        }
        if (event.isEscape()) {
            onClose();
            return true;
        }
        hoveredSlot = null;
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (tradeConfirmOpen) {
            return true;
        }
        if (searchBox != null && searchBox.canConsumeInput()) {
            searchBox.charTyped(event);
            return true;
        }
        return false;
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        if (tradeConfirmOpen) {
            return true;
        }
        if (searchBox != null && searchBox.canConsumeInput()) {
            searchBox.preeditUpdated(event);
            return true;
        }
        return false;
    }

    private void submitSearch() {
        String query = searchBox == null ? "" : searchBox.getValue().trim();
        query = query.toLowerCase(Locale.ROOT);
        searchDirty = false;
        if (query.equals(lastSubmittedQuery)) {
            return;
        }
        lastSubmittedQuery = query;
        minecraft.getConnection().sendCommand(
                query.isBlank()
                        ? "910 townmarket live-search"
                        : "910 townmarket live-search " + query
        );
    }

    private void clickProduct(int index) {
        cancelPendingSearch();
        ItemStack stack = menu.getSlot(index).getItem();
        if (stack.isEmpty()) {
            return;
        }
        String modId = lore(stack).stream()
                .map(Component::getString)
                .filter(line -> line.startsWith("mod_id="))
                .map(line -> line.substring("mod_id=".length()))
                .findFirst()
                .orElse("");
        if (!modId.isBlank()) {
            clearSearch();
            minecraft.getConnection().sendCommand("910 townmarket set-mod " + modId);
            return;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return;
        }
        if (hasText(stack, "未解锁")) {
            tradeConfirmOpen = false;
            return;
        }
        int maximum = remainingLimit(stack, "今日团队买入上限：", 0);
        if (maximum <= 0) {
            tradeConfirmOpen = false;
            return;
        }
        minecraft.getConnection().sendCommand(
                "910 townmarket prepare-buy \"" + id + "\""
        );
        openTradeConfirmation(stack, id.toString(), false, maximum);
    }

    private static int remainingLimit(ItemStack stack, String prefix, int fallback) {
        for (Component component : lore(stack)) {
            String line = component.getString();
            if (!line.startsWith(prefix)) {
                continue;
            }
            try {
                return Math.max(0, Integer.parseInt(line.substring(prefix.length()).trim()));
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private void clickButton(int index) {
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
        }
    }

    private int cardWidth() {
        return Math.max(28, (imageWidth - sidebarWidth() - rightWidth() - 12) / 3);
    }

    private int cardHeight() {
        return Math.max(18, (imageHeight - HEADER - 38) / 5);
    }

    private int sellCellSize() {
        return Math.max(
                18,
                Math.min(44, Math.min(
                        (imageWidth - 20) / 9,
                        (imageHeight - HEADER - 42) / 4
                ))
        );
    }

    private int layoutHeight() {
        return imageHeight;
    }

    private int layoutY() {
        return topPos;
    }

    private int sidebarWidth() {
        return SIDEBAR_WIDTH;
    }

    private int rightWidth() {
        return DETAILS_WIDTH;
    }

    private int compactButtonWidth() {
        return (DETAILS_CARD_WIDTH - 4) / 3;
    }

    private int categoryY(int slot) {
        return layoutY() + HEADER + 19 + (slot - 35) * tabHeight();
    }

    private int tabHeight() {
        return 19;
    }

    private int searchFieldWidth(int x) {
        return leftPos + imageWidth - rightWidth() - x - 12;
    }

    private void focusSearch() {
        if (searchBox == null) {
            return;
        }
        searchBox.setFocused(true);
    }

    private void clearSearch() {
        if (searchBox == null) {
            return;
        }
        searchBox.setValue("");
        searchBox.setFocused(false);
        searchDirty = false;
        lastSubmittedQuery = "";
    }

    private void cancelPendingSearch() {
        searchDirty = false;
        if (searchBox != null) {
            searchBox.setFocused(false);
        }
    }

    private static String titleQuery(String title) {
        String marker = " · 搜索·";
        int index = title.indexOf(marker);
        return index < 0 ? "" : title.substring(index + marker.length()).trim();
    }

    private void drawCompactButton(
            GuiGraphicsExtractor graphics,
            Font font,
            ItemStack stack,
            int x,
            int y,
            int width,
            int mouseX,
            int mouseY,
            String label
    ) {
        if (stack.isEmpty()) {
            return;
        }
        boolean hover = canHover(mouseX, mouseY, x, y, width, CONTROL_HEIGHT);
        graphics.fill(x, y, x + width, y + CONTROL_HEIGHT, hover ? 0xFFD8E8DC : 0xFFFDF8EB);
        graphics.item(stack.getItem().getDefaultInstance(), x + 3, y + 4);
        text(graphics, font, trim(font, label, width - 24), x + 21, y + 8, INK);
        if (hover) {
            graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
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
        boolean hover = canHover(mouseX, mouseY, x, y, width, height);
        graphics.fill(x, y, x + width, y + height, hover ? 0xFF2B7667 : TEAL);
        graphics.item(stack, x + 4, y + (height - 16) / 2);
        String label = stack.getHoverName().getString();
        if (sellMode && index == 45 && label.contains("再次")) {
            label = "再次确认";
        } else if (sellMode && index == 45) {
            label = "确认出售";
        } else if (index == 46 && sellMode) {
            label = "卖全部";
        } else if (index == 47 && sellMode) {
            label = "返回";
        } else if (!sellMode && index == 46) {
            label = "搜索";
        } else if (!sellMode && index == 50) {
            label = "出售";
        } else if (!sellMode && index == 51) {
            label = "手册";
        } else if (!sellMode && index == 30) {
            label = "管理";
        } else if (index == 53) {
            label = "关闭";
        } else if (!sellMode && index == 45) {
            label = "上页";
        } else if (!sellMode && index == 47) {
            label = "下页";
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

    private void drawPanelText(
            GuiGraphicsExtractor graphics,
            Font font,
            ItemStack stack,
            int x,
            int y,
            int mouseX,
            int mouseY
    ) {
        if (stack.isEmpty()) {
            return;
        }
        int right = DETAILS_CARD_WIDTH;
        boolean hover = canHover(mouseX, mouseY, x, y, right, DETAILS_CARD_HEIGHT);
        graphics.fill(x, y, x + right, y + DETAILS_CARD_HEIGHT, hover ? 0xFFD8E8DC : 0xFFFFFBF0);
        graphics.fill(x, y, x + 2, y + DETAILS_CARD_HEIGHT, 0xFFAB8E59);
        graphics.item(stack, x + 4, y + 3);
        text(graphics, font, trim(font, stack.getHoverName().getString(), right - 29),
                x + 24, y + 5, TEAL);
        List<Component> lore = lore(stack);
        int loreX = x + 24;
        int loreWidth = Math.max(20, right - 32);
        for (int index = 0; index < Math.min(2, lore.size()); index++) {
            text(graphics, font, trim(font, lore.get(index).getString(), loreWidth),
                    loreX, y + 17 + index * 10, MUTED);
        }
        List<Component> tooltip = new ArrayList<>();
        tooltip.add(stack.getHoverName());
        tooltip.addAll(lore);
        if (hover) {
            graphics.setTooltipForNextFrame(
                    font,
                    tooltip,
                    Optional.empty(),
                    mouseX,
                    mouseY
            );
        }
    }

    private void drawFrame(GuiGraphicsExtractor graphics, int x, int y, int panelHeight) {
        float reveal = UiMotion.fadeIn(openedAt, 240L);
        graphics.fill(x + 2, y + 2, x + imageWidth + 2, y + panelHeight + 2,
                UiMotion.alpha(0xFF081714, 0.48F * reveal));
        graphics.fill(x, y, x + imageWidth, y + panelHeight, 0xFFF3EFE2);
        graphics.fillGradient(x, y, x + imageWidth, y + HEADER, 0xFF173D34, 0xFF215448);
        UiMotion.headerGlint(graphics, x, y + HEADER - 2, imageWidth, openedAt);
        graphics.fill(x, y + HEADER, x + imageWidth, y + HEADER + 1, 0xFF8B7754);
        graphics.fill(x, y + HEADER, x + Math.round(imageWidth * reveal), y + HEADER + 1, AMBER);
        graphics.fill(x, y + panelHeight - 30, x + imageWidth, y + panelHeight, 0xFFE5DDC9);
    }

    private boolean canHover(double x, double y, int rx, int ry, int rw, int rh) {
        return !tradeConfirmOpen && inside(x, y, rx, ry, rw, rh);
    }

    private static String priceLabel(ItemStack stack, String prefix, String label) {
        return lore(stack).stream().map(Component::getString)
                .filter(line -> line.startsWith(prefix))
                .map(line -> label + line.substring(prefix.length()))
                .findFirst().orElse("");
    }

    private static List<Component> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private static boolean hasText(ItemStack stack, String needle) {
        if (stack.getHoverName().getString().contains(needle)) {
            return true;
        }
        return lore(stack).stream().anyMatch(line -> line.getString().contains(needle));
    }

    private static String trim(Font font, String text, int width) {
        int available = Math.max(1, width);
        return font.width(text) <= available ? text
                : font.plainSubstrByWidth(text, Math.max(0, available - font.width("…"))) + "…";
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

    private UiViewport viewport() {
        return UiViewport.fit(width, height, BASE_WIDTH, BASE_HEIGHT);
    }

    private boolean inside(double x, double y, int rx, int ry, int rw, int rh) {
        return viewport().inside(x, y, rx, ry, rw, rh);
    }
}

