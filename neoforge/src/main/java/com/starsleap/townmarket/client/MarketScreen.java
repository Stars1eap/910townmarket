package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;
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
    private static final int HEADER = 32;
    private static final int BASE_WIDTH = 520;
    private static final int BASE_HEIGHT = 300;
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
    private int lastLayoutHeight = -1;
    private long openedAt;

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
        int rightX = leftPos + imageWidth - rightWidth();
        int fieldX = leftPos + sidebarWidth() + 20;
        int fieldY = layoutY() + 8;
        int fieldWidth = Math.max(72, rightX - fieldX - 12);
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
        lastLayoutHeight = layoutHeight();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        int currentLayoutHeight = layoutHeight();
        if (searchBox != null && currentLayoutHeight != lastLayoutHeight) {
            searchBox.setY(layoutY() + 8);
            lastLayoutHeight = currentLayoutHeight;
        }
        if (searchDirty && Util.getMillis() - searchChangedAt >= 220L) {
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
        float reveal = UiMotion.fadeIn(openedAt, 220L);
        graphics.pose().translate(0.0F, (1.0F - reveal) * 6.0F);
        if (sellMode) {
            extractSellContents(graphics, mouseX, mouseY, partialTick);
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

        graphics.fill(x, y, x + imageWidth, y + layoutHeight,
                UiMotion.alpha(0xFFF4ECDD, reveal));
        graphics.fill(x, y, x + imageWidth, y + HEADER,
                UiMotion.alpha(0xFF176B63, reveal));
        graphics.fill(x, y + HEADER, x + sidebar, y + layoutHeight - 30, 0xFFEDE2CB);
        graphics.fill(rightX - 4, y + HEADER + 4, x + imageWidth - 4,
                y + layoutHeight - 31, 0xFFFBF8F0);
        graphics.fill(x, y + layoutHeight - 30, x + imageWidth, y + layoutHeight, 0xFFE2D6BF);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + 2, 0xFF2C9B8C);

        int fieldX = x + sidebar + 20;
        int fieldY = y + 8;
        int fieldWidth = Math.max(72, rightX - fieldX - 12);
        graphics.fill(fieldX - 5, fieldY - 4, fieldX + fieldWidth + 5, fieldY + 20, 0xFFB8A98E);
        graphics.fill(fieldX - 3, fieldY - 2, fieldX + fieldWidth + 3, fieldY + 18, 0xFFFFFCF7);
        searchBox.extractRenderState(
                graphics,
                (int) viewport.toVirtualX(mouseX),
                (int) viewport.toVirtualY(mouseY),
                partialTick
        );

        Font font = minecraft.font;
        text(graphics, font, "910菜市场", x + 10, y + 11, 0xFFFFFFFF);
        text(graphics, font, "商品分类", x + 10, y + HEADER + 5, 0xFF7A6B53);

        boolean hasProducts = false;
        for (int i = 0; i < 15; i++) {
            int cardX = contentX + CARD_POS[i][0] * cardWidth;
            int cardY = contentY + CARD_POS[i][1] * cardHeight;
            ItemStack stack = menu.getSlot(i).getItem();
            if (stack.isEmpty()) {
                continue;
            }
            boolean locked = hasText(stack, "未解锁");
            int background = locked ? 0xFFE7E4DD : 0xFFFFFDF8;
            int border = locked ? 0xFFCFCBC1 : 0xFFE4D6BF;
            graphics.fill(cardX, cardY, cardX + cardWidth - 3, cardY + cardHeight - 3, border);
            graphics.fill(cardX + 1, cardY + 1, cardX + cardWidth - 4,
                    cardY + cardHeight - 4, background);
            hasProducts = true;
            boolean compactCard = cardHeight < 38;
            graphics.item(stack, cardX + (compactCard ? 3 : 5),
                    cardY + (compactCard ? Math.max(2, (cardHeight - 18) / 2) : 5));
            if (locked) {
                graphics.fill(cardX + 3, cardY + 3,
                        cardX + 23, cardY + Math.min(cardHeight - 2, 23), 0x668C8C8C);
            }
            int nameColor = locked ? 0xFF77736B : 0xFF2E2B27;
            text(graphics, font, trim(font, stack.getHoverName().getString(), cardWidth - 29),
                    cardX + 24,
                    cardY + (compactCard ? Math.max(2, (cardHeight - 8) / 2) : 5),
                    nameColor);
            if (compactCard) {
                if (inside(mouseX, mouseY, cardX, cardY, cardWidth, cardHeight)) {
                    graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
                }
                continue;
            }
            List<Component> lore = lore(stack);
            String buy = lore.stream()
                    .map(Component::getString)
                    .filter(line -> line.startsWith("910 买入："))
                    .map(line -> "买 " + line.substring("910 买入：".length()))
                    .findFirst()
                    .orElseGet(() -> lore.stream()
                            .map(Component::getString)
                            .filter(line -> line.startsWith("已收录 "))
                            .map(line -> line)
                            .findFirst()
                            .orElse("暂未定价"));
            String sell = lore.stream()
                    .map(Component::getString)
                    .filter(line -> line.startsWith("910 卖出：")
                            || line.equals("910菜市场不收购"))
                    .map(line -> line.startsWith("910 卖出：")
                            ? "卖 " + line.substring("910 卖出：".length())
                            : "卖 不收")
                    .findFirst()
                    .orElse("");
            int priceX = cardHeight >= 44 ? cardX + 5 : cardX + 24;
            int priceY = cardHeight >= 44 ? cardY + 22 : cardY + 17;
            text(graphics, font, trim(font, buy, cardWidth - (priceX - cardX) - 5),
                    priceX, priceY, locked ? 0xFF8D8980 : 0xFF36795F);
            if (!sell.isBlank()) {
                text(graphics, font, trim(font, sell, cardWidth - 10),
                        cardX + 5, cardY + 32, locked ? 0xFF9A958B : 0xFF8B6C3E);
            }
            if (inside(mouseX, mouseY, cardX, cardY, cardWidth, cardHeight)) {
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
            int tabY = y + HEADER + 14 + (i - 35) * tabHeight;
            if (tab.isEmpty()) {
                continue;
            }
            String rawName = tab.getHoverName().getString();
            boolean selected = rawName.startsWith("▶");
            boolean locked = rawName.startsWith("[锁]") || rawName.startsWith("▶ [锁]");
            String name = rawName.replace("▶", "").replace("[锁]", "").trim();
            graphics.fill(x + 5, tabY - 3, x + sidebar - 6, tabY + tabHeight - 2,
                    selected
                            ? UiMotion.blend(0x20518F83, 0x60518F83,
                            UiMotion.pulse(1800L))
                            : 0x00000000);
            graphics.item(tab.getItem().getDefaultInstance(), x + 8, tabY);
            text(graphics, font, trim(font, name, sidebar - 36), x + 30, tabY + 4,
                    locked ? 0xFF8D8980 : (selected ? 0xFF155A52 : 0xFF514536));
            if (inside(mouseX, mouseY, x + 5, tabY - 3, sidebar - 11, tabHeight)) {
                graphics.setTooltipForNextFrame(font, Component.literal(name), mouseX, mouseY);
            }
        }

        int panelTop = y + HEADER + 8;
        drawPanelText(graphics, font, menu.getSlot(48).getItem(), rightX + 5, panelTop,
                mouseX, mouseY);
        drawPanelText(graphics, font, menu.getSlot(49).getItem(), rightX + 5, panelTop + 42,
                mouseX, mouseY);
        ItemStack filter = menu.getSlot(52).getItem();
        int filterX = rightX + 5;
        int filterY = panelTop + 84;
        boolean showFilter = filterY + 24 <= y + layoutHeight - 34;
        boolean filterHover = inside(mouseX, mouseY, filterX, filterY, right - 12, 24);
        if (showFilter) {
            graphics.fill(filterX, filterY, filterX + right - 12, filterY + 24,
                    filterHover ? 0xFFE4D6BF : 0xFFEDE2CB);
        }
        if (showFilter && !filter.isEmpty()) {
            graphics.item(filter.getItem().getDefaultInstance(), filterX + 4, filterY + 4);
            String filterLabel = filter.getHoverName().getString().contains("仅显示")
                    ? "筛选：解锁"
                    : "筛选：全部";
            text(graphics, font, trim(font, filterLabel, right - 44),
                    filterX + 24, filterY + 8, 0xFF4F5E52);
        }
        ItemStack trade = menu.getSlot(34).getItem();
        int tradeY = filterY + 28;
        boolean showTrade = tradeY + 24 <= y + layoutHeight - 34;
        boolean tradeHover = inside(mouseX, mouseY, filterX, tradeY, right - 12, 24);
        if (showTrade) {
            graphics.fill(filterX, tradeY, filterX + right - 12, tradeY + 24,
                    tradeHover ? 0xFFE4D6BF : 0xFFEDE2CB);
        }
        if (showTrade && !trade.isEmpty()) {
            graphics.item(trade.getItem().getDefaultInstance(), filterX + 4, tradeY + 4);
            String tradeName = trade.getHoverName().getString();
            int colon = tradeName.indexOf('：');
            String tradeLabel = colon >= 0 ? tradeName.substring(colon + 1) : tradeName;
            text(graphics, font, trim(font, "交易：" + tradeLabel, right - 44),
                    filterX + 24, tradeY + 8, 0xFF4F5E52);
        }
        ItemStack collectOrders = menu.getSlot(31).getItem();
        ItemStack orderList = menu.getSlot(32).getItem();
        ItemStack teamManage = menu.getSlot(33).getItem();
        int teamY = tradeY + 28;
        int compactWidth = Math.max(40, (right - 18) / 3);
        boolean showTeamButtons = teamY + 22 <= y + layoutHeight - 34;
        if (showTeamButtons) {
            drawCompactButton(graphics, font, teamManage,
                    filterX, teamY, compactWidth, mouseX, mouseY, "团队");
            drawCompactButton(graphics, font, orderList,
                    filterX + compactWidth + 2, teamY,
                    compactWidth, mouseX, mouseY, "订单");
            drawCompactButton(graphics, font, collectOrders,
                    filterX + (compactWidth + 2) * 2, teamY,
                    compactWidth, mouseX, mouseY, "领取");
        }
        int buttonY = y + layoutHeight - 28;
        int pageButtonWidth = Math.max(40, (right - 8) / 2);
        drawActionButton(graphics, font, 46, x + 8, buttonY, 52, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 50, x + 66, buttonY, 52, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 51, x + 124, buttonY, 52, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 30, x + 182, buttonY, 64, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 45, rightX + 2, buttonY,
                pageButtonWidth - 4, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 47, rightX + pageButtonWidth + 2, buttonY,
                pageButtonWidth - 4, 20, mouseX, mouseY);
        drawActionButton(graphics, font, 53, x + imageWidth - 66, y + 6, 58, 20,
                mouseX, mouseY);
        extractTradeConfirmation(graphics, mouseX, mouseY);
        graphics.pose().popMatrix();
    }

    private void extractSellContents(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        int x = leftPos;
        int y = layoutY();
        int layoutHeight = layoutHeight();
        graphics.fill(x, y, x + imageWidth, y + layoutHeight, 0xFFF4ECDD);
        graphics.fill(x, y, x + imageWidth, y + HEADER, 0xFF176B63);
        graphics.fill(x, y + layoutHeight - 30, x + imageWidth, y + layoutHeight, 0xFFE2D6BF);
        Font font = minecraft.font;
        text(graphics, font, "910菜市场 · 出售", x + 10, y + 8, 0xFFFFFFFF);
        text(graphics, font, "点击背包物品选择，再点击确认出售",
                x + 10, y + 17, 0xFFBFE8E1);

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
            if (stack.isEmpty() && index != selectedSellSlot) {
                continue;
            }
            graphics.fill(slotX, slotY, slotX + cellSize - 2, slotY + cellSize - 2, 0xFFE4D6BF);
            graphics.fill(slotX + 1, slotY + 1, slotX + cellSize - 3,
                    slotY + cellSize - 3, 0xFFFFFDF8);
            if (index == selectedSellSlot) {
                graphics.fill(slotX - 1, slotY - 1,
                        slotX + cellSize - 1, slotY + cellSize - 1, 0xFF2A8C80);
            }
            if (!stack.isEmpty()) {
                graphics.item(stack, slotX + (cellSize - 18) / 2, slotY + (cellSize - 18) / 2);
                text(graphics, font, String.valueOf(stack.getCount()),
                        slotX + cellSize - 13, slotY + cellSize - 13, 0xFFFFFFFF);
                if (inside(mouseX, mouseY, slotX, slotY, cellSize - 2, cellSize - 2)) {
                    graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
                }
            }
        }

        String selectedText = selectedSellSlot < 0
                ? "尚未选择物品"
                : "已选择第 " + (selectedSellSlot + 1) + " 格";
        text(graphics, font, selectedText, x + 8, y + layoutHeight - 39, 0xFF514536);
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
        graphics.fill(leftPos, layoutY, leftPos + imageWidth, layoutY + layoutHeight,
                0x99000000);
        int panelWidth = Math.min(320, imageWidth - 20);
        int panelHeight = tradePanelHeight();
        int panelX = leftPos + (imageWidth - panelWidth) / 2;
        int panelY = layoutY + (layoutHeight - panelHeight) / 2;
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight,
                0xFFF8F1E4);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + 26, 0xFF176B63);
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
            text(graphics, font, "终端和不可售物品会跳过，并按每件商品今日剩余额度结算",
                    panelX + 12, quantityY + 4, 0xFF746858);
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
        int panelWidth = Math.min(320, imageWidth - 20);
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

    private boolean sellMouseClicked(MouseButtonEvent event, boolean doubleClick) {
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
        if (tradeConfirmOpen) {
            return tradeConfirmationClicked(event);
        }
        if (sellMode) {
            return sellMouseClicked(event, doubleClick);
        }
        if (searchBox != null) {
            int searchRightX = leftPos + imageWidth - rightWidth();
            int searchFieldX = leftPos + sidebarWidth() + 20;
            int searchFieldWidth = Math.max(72, searchRightX - searchFieldX - 12);
            boolean clickedSearchField = inside(
                    event.x(),
                    event.y(),
                    searchFieldX - 4,
                    layoutY() + 5,
                    searchFieldWidth + 8,
                    22
            );
            if (searchDirty && !clickedSearchField) {
                submitSearch();
                searchBox.setFocused(false);
                return true;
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
                clickProduct(i, event);
                return true;
            }
        }
        for (int i = 35; i < 45; i++) {
            int tabHeight = tabHeight();
            int y = layoutY() + HEADER + 11 + (i - 35) * tabHeight;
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
        int fieldY = layoutY() + 8;
        int fieldWidth = Math.max(72, rightX - fieldX - 12);
        if (inside(event.x(), event.y(), fieldX - 4, fieldY - 3, fieldWidth + 8, 22)) {
            searchBox.setFocused(true);
            return searchBox.mouseClicked(viewport().toVirtual(event), doubleClick);
        }
        int panelTop = layoutY() + HEADER + 8;
        if (inside(event.x(), event.y(), rightX + 1, panelTop, right - 10, 40)) {
            clickButton(48);
            return true;
        }
        if (inside(event.x(), event.y(), rightX + 1, panelTop + 42, right - 10, 40)) {
            clickButton(49);
            return true;
        }
        int filterY = panelTop + 84;
        int layoutBottom = layoutY() + layoutHeight() - 34;
        if (filterY + 24 <= layoutBottom
                && inside(event.x(), event.y(), rightX + 5, filterY, right - 12, 24)) {
            minecraft.getConnection().sendCommand("910 townmarket toggle-filter");
            return true;
        }
        int tradeY = filterY + 28;
        if (tradeY + 24 <= layoutBottom
                && inside(event.x(), event.y(), rightX + 5, tradeY, right - 12, 24)) {
            minecraft.getConnection().sendCommand("910 townmarket cycle-trade-filter");
            return true;
        }
        int compactWidth = Math.max(40, (right - 18) / 3);
        int compactY = tradeY + 28;
        if (compactY + 24 <= layoutBottom
                && inside(event.x(), event.y(), rightX + 5, compactY, compactWidth, 24)) {
            minecraft.getConnection().sendCommand("910 townmarket team-manage");
            return true;
        }
        if (compactY + 24 <= layoutBottom
                && inside(event.x(), event.y(), rightX + compactWidth + 7,
                compactY, compactWidth, 24)) {
            minecraft.getConnection().sendCommand("910 townmarket view-orders");
            return true;
        }
        if (compactY + 24 <= layoutBottom
                && inside(event.x(), event.y(), rightX + (compactWidth + 2) * 2 + 5,
                compactY, compactWidth, 24)) {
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

    private void clickProduct(int index, MouseButtonEvent event) {
        cancelPendingSearch();
        ItemStack stack = menu.getSlot(index).getItem();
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
        if (sellMode) {
            int rows = 1;
            if (minecraft.player != null) {
                for (int slot = 0; slot < 36; slot++) {
                    if (!menu.getSlot(slot).getItem().isEmpty()) {
                        rows = Math.max(rows, slot / 9 + 1);
                    }
                }
            }
            int needed = HEADER + 7 + rows * sellCellSize() + 45;
            return Math.max(180, Math.min(imageHeight, needed));
        }
        int rows = 1;
        for (int slot = 0; slot < 15; slot++) {
            if (!menu.getSlot(slot).getItem().isEmpty()) {
                rows = Math.max(rows, slot / 3 + 1);
            }
        }
        int cardsBottom = HEADER + 8 + rows * cardHeight();
        int panelBottom = HEADER + 8 + 84 + 56 + 24;
        return Math.max(180, Math.min(imageHeight, Math.max(cardsBottom, panelBottom) + 30));
    }

    private int layoutY() {
        return topPos + (imageHeight - layoutHeight()) / 2;
    }

    private int sidebarWidth() {
        return imageWidth < 450 ? Math.max(96, imageWidth * 27 / 100) : 134;
    }

    private int rightWidth() {
        return imageWidth < 450 ? Math.max(104, imageWidth * 26 / 100) : 150;
    }

    private int tabHeight() {
        return Math.max(10, Math.min(20, (layoutHeight() - HEADER - 34) / 10));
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
        boolean hover = inside(mouseX, mouseY, x, y, width, 24);
        graphics.fill(x, y, x + width, y + 24,
                hover ? 0xFFE4D6BF : 0xFFEDE2CB);
        graphics.item(stack.getItem().getDefaultInstance(), x + 3, y + 4);
        text(graphics, font, trim(font, label, width - 22),
                x + 21, y + 8, 0xFF4F5E52);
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
        graphics.fill(x, y, x + width, y + height, hover ? 0xFF2A8C80 : 0xFF176B63);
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
        } else if (!sellMode && index == 53) {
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
        int itemHeight = 40;
        int right = rightWidth();
        boolean hover = inside(mouseX, mouseY, x, y, right - 8, itemHeight);
        graphics.fill(x, y, x + right - 8, y + itemHeight,
                hover ? 0xFFF6EBD9 : 0xFFF8F3EA);
        graphics.fill(x, y, x + 2, y + itemHeight, 0xFFB79D6B);
        graphics.item(stack, x, y);
        text(graphics, font, trim(font, stack.getHoverName().getString(), right - 28),
                x + 20, y + 1, 0xFF2F5C50);
        List<Component> lore = lore(stack);
        int loreX = x + 21;
        int loreWidth = Math.max(20, right - 32);
        List<String> wrapped = new ArrayList<>();
        for (Component line : lore) {
            wrapped.addAll(wrap(font, line.getString(), loreWidth, 2 - wrapped.size()));
            if (wrapped.size() >= 2) {
                break;
            }
        }
        for (int index = 0; index < Math.min(2, wrapped.size()); index++) {
            text(graphics, font, wrapped.get(index),
                    loreX, y + 13 + index * 10, 0xFF746858);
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
        return font.plainSubstrByWidth(text, Math.max(8, width));
    }

    private static String money(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static List<String> wrap(Font font, String text, int width, int maxLines) {
        if (text == null || text.isBlank() || maxLines <= 0) {
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        String remaining = text.trim();
        while (!remaining.isBlank() && lines.size() < maxLines) {
            int end = 0;
            for (int index = 1; index <= remaining.length(); index++) {
                if (font.width(remaining.substring(0, index)) > width) {
                    break;
                }
                end = index;
            }
            if (end <= 0) {
                end = Math.min(1, remaining.length());
            }
            String line = remaining.substring(0, end).trim();
            if (!line.isBlank()) {
                lines.add(line);
            }
            remaining = remaining.substring(end).trim();
        }
        return lines;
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

