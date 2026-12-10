package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.IMEPreeditOverlay;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

import static com.starsleap.townmarket.MarketMenu.AJIU_STOCK_LORE;
import static com.starsleap.townmarket.client.TownUi.*;

public final class MarketScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int HEADER = 43;
    private static final int BASE_WIDTH = 560;
    private static final int BASE_HEIGHT = 300;
    private static final int GRID_X = 119;
    private static final int GRID_Y = 68;
    private static final int CARD_PITCH_X = 96;
    private static final int CARD_PITCH_Y = 38;
    private static final int CARD_WIDTH = CARD_PITCH_X - 3;
    private static final int CARD_HEIGHT = CARD_PITCH_Y - 3;
    private static final int CATEGORY_X = 12;
    private static final int CATEGORY_WIDTH = 98;
    private static final int CATEGORY_HEIGHT = 19;
    private static final int DETAILS_X = 418;
    private static final int DETAILS_WIDTH = 130;
    private static final int ACCOUNT_TOP = 68;
    private static final int PROGRESS_TOP = 113;
    private static final int ACCOUNT_HEIGHT = 41;
    private static final int SEARCH_X = GRID_X;
    private static final int SEARCH_Y = 10;
    private static final int SEARCH_WIDTH = 276;
    private static final int SEARCH_HEIGHT = 23;
    private static final int SEARCH_TEXT_X = SEARCH_X + 22;
    private static final int SEARCH_TEXT_Y = SEARCH_Y + 7;
    private static final int SEARCH_TEXT_WIDTH = SEARCH_WIDTH - 29;
    private static final int SELL_X = 12;
    private static final int SELL_PITCH = 43;
    private static final int SELL_SIZE = 39;
    private static final int SELL_DETAILS_X = 409;
    private static final int FOOTER_Y = 266;
    private static final int BUTTON_Y = FOOTER_Y + 6;
    private static final int BUTTON_HEIGHT = 21;
    private static final int CLOSE = 53;
    private static final String BUY_LIMIT = "今日团队买入上限：";
    private static final String SELL_LIMIT = "今日团队卖出上限：";
    private static final List<String> BASE_ADJUSTMENTS = List.of("-8", "-1", "+1", "+8");
    private static final List<String> BULK_ADJUSTMENTS = List.of("-8", "-1", "+1", "+8", "满组", "+64");
    private static final String[] CATEGORY_IDS = {"all", "building", "materials", "furniture", "fish", "food", "mods"};
    private static final MenuControl CLOSE_CONTROL = new MenuControl(CLOSE, 492, 11, 56, 21, "关闭", false, false);
    private static final List<MenuControl> BUY_CONTROLS = List.of(
            new MenuControl(52, DETAILS_X, 161, DETAILS_WIDTH, 23, "", true, false),
            new MenuControl(34, DETAILS_X, 188, DETAILS_WIDTH, 23, "", true, false),
            new MenuControl(33, DETAILS_X, 215, 42, 23, "团队", false, false),
            new MenuControl(32, DETAILS_X + 44, 215, 42, 23, "订单", false, false),
            new MenuControl(31, DETAILS_X + 88, 215, 42, 23, "领取", false, true),
            new MenuControl(46, 12, BUTTON_Y, 54, BUTTON_HEIGHT, "搜索", true, false),
            new MenuControl(50, 71, BUTTON_Y, 61, BUTTON_HEIGHT, "出售", true, true),
            new MenuControl(51, 137, BUTTON_Y, 61, BUTTON_HEIGHT, "手册", true, false),
            new MenuControl(30, 203, BUTTON_Y, 61, BUTTON_HEIGHT, "管理", true, false),
            new MenuControl(43, 269, BUTTON_Y, 62, BUTTON_HEIGHT, "重置货架", false, false),
            new MenuControl(29, 337, BUTTON_Y, 64, BUTTON_HEIGHT, "终端", false, false),
            new MenuControl(45, 410, BUTTON_Y, 65, BUTTON_HEIGHT, "‹ 上页", false, false),
            new MenuControl(47, 481, BUTTON_Y, 67, BUTTON_HEIGHT, "下页 ›", false, false),
            CLOSE_CONTROL
    );
    private static final List<MenuControl> SELL_CONTROLS = List.of(
            new MenuControl(47, 12, BUTTON_Y, 94, BUTTON_HEIGHT, "返回购买", true, false),
            new MenuControl(46, 358, BUTTON_Y, 89, BUTTON_HEIGHT, "卖全部", true, false),
            new MenuControl(45, 452, BUTTON_Y, 96, BUTTON_HEIGHT, "确认出售", true, true),
            CLOSE_CONTROL
    );
    private final boolean sellMode;
    private final boolean focusSearchOnInit;
    private final TradeTicket tradeTicket = new TradeTicket(BASE_WIDTH, BASE_HEIGHT);
    private UiViewport viewport;
    private EditBox searchBox;
    private boolean draggingSearch;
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
    private final long openedAt = System.currentTimeMillis();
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
        updateViewport();
        if (sellMode) {
            return;
        }
        String query = titleQuery(title.getString());
        searchBox = new SearchInput(minecraft.font);
        searchBox.setHint(Component.literal("搜索商品 / 拼音").withColor(MUTED_INK));
        searchBox.setMaxLength(40);
        searchBox.setBordered(false);
        searchBox.setTextColor(INK);
        searchBox.setTextShadow(false);
        searchBox.setValue(query);
        lastSubmittedQuery = query.toLowerCase(Locale.ROOT);
        searchBox.setResponder(value -> {
            searchDirty = true;
            searchChangedAt = Util.getMillis();
        });
        addRenderableWidget(searchBox);
        if (focusSearchOnInit) {
            focusSearch();
        }
    }

    @Override
    protected void repositionElements() {
        // The widget stays in virtual coordinates so native text input can keep its focus on resize.
        updateViewport();
        draggingSearch = false;
    }

    private void updateViewport() {
        leftPos = 0;
        topPos = 0;
        viewport = UiViewport.fit(width, height, BASE_WIDTH, BASE_HEIGHT);
    }

    @Override
    protected void setInitialFocus() {
        if (!tradeConfirmOpen) {
            super.setInitialFocus();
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
        double x = viewport.toVirtualX(mouseX);
        double y = viewport.toVirtualY(mouseY);
        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        frame(graphics, 0, 0, BASE_WIDTH, BASE_HEIGHT, HEADER, false, openedAt);
        graphics.fill(1, FOOTER_Y, BASE_WIDTH - 1, BASE_HEIGHT - 5, PAPER_SHADE);
        graphics.fill(2, FOOTER_Y, BASE_WIDTH - 2, FOOTER_Y + 1, PAPER_LINE);
        seal(graphics, 12, 8, 26);
        Font font = minecraft.font;
        graphics.text(font, sellMode ? "菜市场 · 回收台" : "910 菜市场", 44, 12, TEXT, false);
        graphics.text(font, sellMode ? "选择背包物品，再确认出售数量" : "商品交易", 44, 26, MUTED, false);
        if (sellMode) {
            drawSellContents(graphics, font, x, y, mouseX, mouseY);
        } else {
            drawBuyContents(graphics, font, x, y, mouseX, mouseY, partialTick);
        }
        drawTradeConfirmation(graphics, font, x, y);
        graphics.pose().popMatrix();
    }

    private void drawBuyContents(GuiGraphicsExtractor graphics, Font font, double x, double y,
                                 int mouseX, int mouseY, float partialTick) {
        card(graphics, 8, 48, 106, 211, PAPER_SHADE, PAPER_LINE);
        card(graphics, 414, 48, 138, 211, PAPER_SHADE, PAPER_LINE);
        section(graphics, font, "商品分类", CATEGORY_X, 53, CATEGORY_WIDTH);
        section(graphics, font, "商品货架", GRID_X, 53, CARD_PITCH_X * 3 - 3);
        section(graphics, font, "账户与解锁", DETAILS_X, 53, DETAILS_WIDTH);
        drawSearch(graphics, x, y, partialTick);

        boolean hasProducts = false;
        for (int slot = 0; slot < 15; slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (stack.isEmpty()) {
                continue;
            }
            hasProducts = true;
            int left = productX(slot);
            int top = productY(slot);
            boolean hover = canHover(x, y, left, top, CARD_WIDTH, CARD_HEIGHT);
            drawProduct(graphics, font, stack, left, top, hover);
            if (hover) {
                graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
        }
        if (!hasProducts) {
            int center = GRID_X + (CARD_PITCH_X * 3 - 3) / 2;
            seal(graphics, center - 16, 124, 32);
            String label = "当前筛选没有商品";
            graphics.text(font, label, center - font.width(label) / 2, 164, MUTED_INK, false);
        }

        drawCategories(graphics, font, x, y, mouseX, mouseY);
        drawAccountCard(graphics, font, 48, ACCOUNT_TOP, x, y, mouseX, mouseY);
        drawAccountCard(graphics, font, 49, PROGRESS_TOP, x, y, mouseX, mouseY);
        for (MenuControl control : BUY_CONTROLS) {
            drawControl(graphics, font, control, x, y, mouseX, mouseY);
        }
        ItemStack pagination = menu.getSlot(44).getItem();
        if (!pagination.isEmpty()) {
            String label = trim(font, pagination.getHoverName().getString(), 125);
            String total = lore(pagination).stream().findFirst().map(Component::getString).orElse("");
            graphics.text(font, label, 398 - font.width(label), BUTTON_Y + 2, BRONZE_INK, false);
            graphics.text(font, total, 398 - font.width(total), BUTTON_Y + 13, MUTED_INK, false);
        }
    }

    private void drawSearch(GuiGraphicsExtractor graphics, double x, double y, float partialTick) {
        card(graphics, SEARCH_X, SEARCH_Y, SEARCH_WIDTH, SEARCH_HEIGHT, PAPER_LIGHT,
                searchBox.isFocused() ? GOLD : 0xFF8387A4);
        if (searchBox.isFocused()) {
            int caret = SEARCH_X + 3;
            graphics.fill(caret, SEARCH_Y + SEARCH_HEIGHT - 3, SEARCH_X + SEARCH_WIDTH - 3,
                    SEARCH_Y + SEARCH_HEIGHT - 2, UiMotion.blend(COPPER, GOLD, UiMotion.pulse(1800)));
        }
        int iconX = SEARCH_X + 7;
        int iconY = SEARCH_Y + 7;
        graphics.fill(iconX + 1, iconY, iconX + 6, iconY + 1, BRONZE_INK);
        graphics.fill(iconX, iconY + 1, iconX + 1, iconY + 6, BRONZE_INK);
        graphics.fill(iconX + 6, iconY + 1, iconX + 7, iconY + 6, BRONZE_INK);
        graphics.fill(iconX + 1, iconY + 6, iconX + 6, iconY + 7, BRONZE_INK);
        graphics.fill(iconX + 6, iconY + 6, iconX + 8, iconY + 8, BRONZE_INK);
        graphics.fill(iconX + 8, iconY + 8, iconX + 10, iconY + 10, BRONZE_INK);
        boolean hover = canHover(x, y, SEARCH_X, SEARCH_Y, SEARCH_WIDTH, SEARCH_HEIGHT);
        searchBox.extractRenderState(graphics, hover ? (int) x : -1, hover ? (int) y : -1, partialTick);
        if (hover) {
            graphics.requestCursor(CursorTypes.IBEAM);
        }
    }

    private void drawProduct(GuiGraphicsExtractor graphics, Font font, ItemStack stack, int x, int y, boolean hover) {
        boolean locked = hasText(stack, "未解锁");
        String buy = priceLabel(stack, "910 买入：", "买 ");
        String sell = priceLabel(stack, "910 卖出：", "卖 ");
        String collection = priceLabel(stack, "已收录 ", "已收录 ");
        int ajiuStock = remainingLimit(stack, AJIU_STOCK_LORE, -1);
        boolean available = !locked && (!collection.isEmpty() || remainingLimit(stack, BUY_LIMIT, 0) > 0);
        int body = hover ? (available ? SELECTED : PAPER_SHADE) : locked ? PAPER_SHADE : PAPER_LIGHT;
        card(graphics, x, y, CARD_WIDTH, CARD_HEIGHT, body, hover && available ? COPPER : PAPER_LINE);
        card(graphics, x + 4, y + 3, 19, 19, PAPER_SHADE, PAPER_LINE);
        graphics.item(stack, x + 6, y + 5);
        int nameWidth = CARD_WIDTH - 32;
        String name = trim(font, stack.getHoverName().getString(), nameWidth);
        graphics.text(font, name, x + 27, y + 9, locked ? MUTED_INK : INK, false);
        graphics.fill(x + 5, y + 23, x + CARD_WIDTH - 5, y + 24, PAPER_LINE);
        if (locked) {
            graphics.text(font, "尚未解锁", x + 5, y + 26, MUTED_INK, false);
        } else if (ajiuStock == 0) {
            graphics.text(font, "今日售罄", x + 5, y + 26, MUTED_INK, false);
        } else if (ajiuStock > 0) {
            graphics.text(font, trim(font, buy, 43), x + 5, y + 26, BUY_INK, false);
            graphics.text(font, "余 " + ajiuStock, x + 52, y + 26, BRONZE_INK, false);
        } else if (!collection.isEmpty()) {
            graphics.text(font, trim(font, collection, CARD_WIDTH - 10), x + 5, y + 26, BUY_INK, false);
        } else if (!buy.isEmpty() && !sell.isEmpty()) {
            graphics.text(font, trim(font, buy, 40), x + 5, y + 26, BUY_INK, false);
            graphics.text(font, trim(font, sell, 40), x + 48, y + 26, BRONZE_INK, false);
        } else if (!buy.isEmpty() || !sell.isEmpty()) {
            graphics.text(font, trim(font, buy + sell, CARD_WIDTH - 10), x + 5, y + 26,
                    buy.isEmpty() ? BRONZE_INK : BUY_INK, false);
        }
        if (hover) {
            actionCursor(graphics, available);
        }
    }

    private void drawCategories(GuiGraphicsExtractor graphics, Font font, double x, double y, int mouseX, int mouseY) {
        for (int index = 0; index < CATEGORY_IDS.length; index++) {
            ItemStack tab = menu.getSlot(35 + index).getItem();
            if (tab.isEmpty()) {
                continue;
            }
            int top = categoryY(index);
            String raw = tab.getHoverName().getString();
            boolean selected = raw.startsWith("▶");
            boolean locked = raw.startsWith("[锁]") || raw.startsWith("▶ [锁]");
            boolean hover = canHover(x, y, CATEGORY_X, top, CATEGORY_WIDTH, CATEGORY_HEIGHT - 1);
            if (selected || hover) {
                card(graphics, CATEGORY_X, top, CATEGORY_WIDTH, CATEGORY_HEIGHT - 1,
                        selected ? INDIGO : PAPER_LIGHT, selected ? COPPER : PAPER_LINE);
                if (selected) {
                    graphics.fill(CATEGORY_X + 2, top + 3, CATEGORY_X + 4, top + CATEGORY_HEIGHT - 4, GOLD);
                }
            }
            graphics.item(tab.getItem().getDefaultInstance(), CATEGORY_X + 7, top + 1);
            String name = raw.replace("▶", "").replace("[锁]", "").trim();
            int ink = selected ? TEXT : locked ? MUTED_INK : INK;
            graphics.text(font, trim(font, name, locked ? 58 : 66), CATEGORY_X + 28, top + 5, ink, false);
            if (locked) {
                graphics.text(font, "锁", CATEGORY_X + 85, top + 5, selected ? GOLD : BRONZE_INK, false);
            }
            if (hover) {
                actionCursor(graphics, true);
                graphics.setTooltipForNextFrame(font, tab, mouseX, mouseY);
            }
        }
    }

    private void drawAccountCard(GuiGraphicsExtractor graphics, Font font, int slot, int top,
                                 double x, double y, int mouseX, int mouseY) {
        ItemStack stack = menu.getSlot(slot).getItem();
        if (stack.isEmpty()) {
            return;
        }
        boolean hover = canHover(x, y, DETAILS_X, top, DETAILS_WIDTH, ACCOUNT_HEIGHT);
        card(graphics, DETAILS_X, top, DETAILS_WIDTH, ACCOUNT_HEIGHT, hover ? SELECTED : PAPER_LIGHT, hover ? COPPER : PAPER_LINE);
        graphics.item(stack, DETAILS_X + 4, top + 4);
        graphics.text(font, trim(font, stack.getHoverName().getString(), DETAILS_WIDTH - 30), DETAILS_X + 24,
                top + 5, BUY_INK, false);
        List<Component> lines = lore(stack);
        for (int index = 0; index < Math.min(2, lines.size()); index++) {
            graphics.text(font, trim(font, lines.get(index).getString(), DETAILS_WIDTH - 30), DETAILS_X + 24,
                    top + 17 + 11 * index, MUTED_INK, false);
        }
        if (hover) {
            actionCursor(graphics, true);
            graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
        }
    }

    private void drawSellContents(GuiGraphicsExtractor graphics, Font font, double x, double y, int mouseX, int mouseY) {
        section(graphics, font, "背包物品", SELL_X, 53, 9 * SELL_PITCH - 4);
        section(graphics, font, "当前物品", SELL_DETAILS_X, 53, BASE_WIDTH - SELL_DETAILS_X - 12);
        for (int slot = 0; slot < 36; slot++) {
            int left = sellX(slot);
            int top = sellY(slot);
            ItemStack stack = menu.getSlot(slot).getItem();
            boolean hover = canHover(x, y, left, top, SELL_SIZE, SELL_SIZE);
            itemTile(graphics, stack, font, left, top, SELL_SIZE, hover, slot == selectedSellSlot, canSell(stack));
            if (hover && !stack.isEmpty()) {
                graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
        }
        ItemStack selected = selectedSellStack();
        int detailsWidth = BASE_WIDTH - SELL_DETAILS_X - 12;
        card(graphics, SELL_DETAILS_X, GRID_Y, detailsWidth, 121, DARK_PANEL, DARK_LINE);
        graphics.fill(SELL_DETAILS_X + 3, GRID_Y + 1, SELL_DETAILS_X + detailsWidth - 3, GRID_Y + 2, COPPER);
        if (selected.isEmpty()) {
            seal(graphics, SELL_DETAILS_X + (detailsWidth - 36) / 2, GRID_Y + 14, 36);
            String label = "尚未选择物品";
            graphics.text(font, label, SELL_DETAILS_X + (detailsWidth - font.width(label)) / 2, GRID_Y + 65, MUTED, false);
        } else {
            graphics.item(selected, SELL_DETAILS_X + 11, GRID_Y + 13);
            graphics.text(font, trim(font, selected.getHoverName().getString(), detailsWidth - 43),
                    SELL_DETAILS_X + 33, GRID_Y + 17, TEXT, false);
            String unit = priceLabel(selected, "910 卖出：", "单价 ");
            graphics.text(font, trim(font, unit, detailsWidth - 24), SELL_DETAILS_X + 11, GRID_Y + 46, GOLD, false);
            int available = Math.min(selected.getCount(), remainingLimit(selected, SELL_LIMIT, 0));
            String limit = available > 0 ? "可卖 " + available + " 件" : "今日可卖额度已用尽";
            graphics.text(font, limit, SELL_DETAILS_X + 11, GRID_Y + 65, MUTED, false);
        }
        for (MenuControl control : SELL_CONTROLS) {
            drawControl(graphics, font, control, x, y, mouseX, mouseY);
        }
    }

    private void drawControl(GuiGraphicsExtractor graphics, Font font, MenuControl control,
                             double x, double y, int mouseX, int mouseY) {
        ItemStack stack = menu.getSlot(control.slot()).getItem();
        if (stack.isEmpty()) {
            return;
        }
        String label = control.label();
        if (control.slot() == 52 || control.slot() == 34) {
            String name = stack.getHoverName().getString();
            label = name.replace("筛选：仅显示", "筛选 · ").replace("筛选：显示", "筛选 · ")
                    .replace("交易筛选：", "交易 · ");
        }
        boolean hover = !tradeConfirmOpen && control.contains(x, y);
        boolean enabled = controlEnabled(control);
        if (control.icon()) {
            button(graphics, control.x(), control.y(), control.width(), control.height(), hover, control.primary(), enabled);
            graphics.item(stack, control.x() + 4, control.y() + (control.height() - 16) / 2);
            graphics.text(font, trim(font, label, control.width() - 24), control.x() + 22,
                    control.y() + (control.height() - font.lineHeight) / 2,
                    !enabled ? MUTED : control.primary() ? INK : TEXT, false);
        } else {
            button(graphics, font, label, control.x(), control.y(), control.width(), control.height(), hover, control.primary(), enabled);
        }
        if (hover) {
            graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
        }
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

    private void drawTradeConfirmation(GuiGraphicsExtractor graphics, Font font, double x, double y) {
        if (!tradeConfirmOpen || tradeStack.isEmpty()) {
            return;
        }
        String heading = tradeAll ? "确认出售全部" : tradeSell ? "确认出售" : "确认购买";
        String item = tradeAll ? "背包内全部可回收物品" : tradeStack.getHoverName().getString();
        double unit = tradeUnitPrice();
        String price = tradeAll ? "逐项按服务器实时价格结算"
                : unit >= 0.0 ? "单价 " + money(unit) + " · 预计 " + money(unit * tradeQuantity)
                : "最终金额由服务器校验";
        String detail = tradeAll ? "按每种商品今日剩余额度结算，跳过终端和不可售物品。\n" + tradeDestination()
                : tradeDestination();
        tradeTicket.draw(graphics, font, tradeOpenedAt, tradeStack, item, heading, price, detail,
                tradeQuantity, tradeMaxQuantity, tradeAll ? List.of() : tradeAdjustments(),
                tradeAll ? "确认全部出售" : heading, x, y);
    }

    private List<String> tradeAdjustments() {
        return tradeMaxQuantity >= 64 ? BULK_ADJUSTMENTS : BASE_ADJUSTMENTS;
    }

    private boolean tradeConfirmationClicked(double x, double y) {
        int adjustment = tradeAll ? -1 : tradeTicket.quantityAt(x, y, tradeAdjustments().size());
        switch (adjustment) {
            case 0 -> adjustTradeQuantity(-8);
            case 1 -> adjustTradeQuantity(-1);
            case 2 -> adjustTradeQuantity(1);
            case 3 -> adjustTradeQuantity(8);
            case 4 -> tradeQuantity = tradeMaxQuantity;
            case 5 -> adjustTradeQuantity(64);
            default -> {
                if (tradeTicket.confirmAt(x, y)) {
                    confirmTrade();
                } else if (tradeTicket.cancelAt(x, y) || !tradeTicket.contains(x, y)) {
                    tradeConfirmOpen = false;
                }
            }
        }
        return true;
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
            if (tradeSell || remainingLimit(tradeStack, AJIU_STOCK_LORE, -1) < 0) {
                onClose();
            }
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

    private ItemStack selectedSellStack() {
        return selectedSellSlot < 0 ? ItemStack.EMPTY : menu.getSlot(selectedSellSlot).getItem();
    }

    private static boolean canSell(ItemStack stack) {
        return !stack.isEmpty() && !hasText(stack, "910菜市场不收购") && remainingLimit(stack, SELL_LIMIT, 0) > 0;
    }

    private void selectSellSlot(int slot) {
        ItemStack stack = menu.getSlot(slot).getItem();
        selectedSellSlot = stack.isEmpty() || hasText(stack, "910菜市场不收购") ? -1 : slot;
        if (!canSell(stack)) {
            return;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id != null) {
            int maximum = Math.min(stack.getCount(), remainingLimit(stack, SELL_LIMIT, 0));
            minecraft.getConnection().sendCommand("910 townmarket prepare-sell " + slot);
            openTradeConfirmation(stack, id.toString(), true, maximum);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        double x = viewport.toVirtualX(event.x());
        double y = viewport.toVirtualY(event.y());
        if (tradeConfirmOpen) {
            return tradeConfirmationClicked(x, y);
        }
        if (!sellMode && inside(x, y, SEARCH_X, SEARCH_Y, SEARCH_WIDTH, SEARCH_HEIGHT)) {
            focusSearch();
            draggingSearch = true;
            searchBox.onClick(viewport.toVirtual(event), doubleClick);
            return true;
        }
        if (!sellMode && searchBox.isFocused()) {
            if (searchDirty) {
                var home = BUY_CONTROLS.stream().filter(control -> control.slot() == 43).findFirst().orElseThrow();
                if (!home.contains(x, y)) submitSearch();
            }
            clearFocus();
        }
        for (MenuControl control : sellMode ? SELL_CONTROLS : BUY_CONTROLS) {
            if (control.contains(x, y) && !menu.getSlot(control.slot()).getItem().isEmpty()) {
                if (controlEnabled(control)) {
                    activateControl(control.slot());
                }
                return true;
            }
        }
        if (sellMode) {
            for (int slot = 0; slot < 36; slot++) {
                if (inside(x, y, sellX(slot), sellY(slot), SELL_SIZE, SELL_SIZE)) {
                    selectSellSlot(slot);
                    return true;
                }
            }
            return false;
        }
        int accountSlot = inside(x, y, DETAILS_X, ACCOUNT_TOP, DETAILS_WIDTH, ACCOUNT_HEIGHT) ? 48
                : inside(x, y, DETAILS_X, PROGRESS_TOP, DETAILS_WIDTH, ACCOUNT_HEIGHT) ? 49 : -1;
        if (accountSlot >= 0 && !menu.getSlot(accountSlot).getItem().isEmpty()) {
            clickButton(accountSlot);
            return true;
        }
        for (int slot = 0; slot < 15; slot++) {
            if (inside(x, y, productX(slot), productY(slot), CARD_WIDTH, CARD_HEIGHT)) {
                clickProduct(slot);
                return true;
            }
        }
        for (int index = 0; index < CATEGORY_IDS.length; index++) {
            if (inside(x, y, CATEGORY_X, categoryY(index), CATEGORY_WIDTH, CATEGORY_HEIGHT - 1)
                    && !menu.getSlot(35 + index).getItem().isEmpty()) {
                clearSearch();
                minecraft.getConnection().sendCommand("910 townmarket set-category " + CATEGORY_IDS[index]);
                return true;
            }
        }
        return false;
    }

    private boolean controlEnabled(MenuControl control) {
        if (sellMode) return control.slot() != 45 || canSell(selectedSellStack());
        return switch (control.slot()) {
            case 45, 47 -> hasAdjacentPage(control.slot());
            default -> true;
        };
    }

    private boolean hasAdjacentPage(int slot) {
        ItemStack button = menu.getSlot(slot).getItem();
        return !button.isEmpty() && !hasText(button, slot == 45 ? "没有上一页" : "没有下一页");
    }

    private void activateControl(int slot) {
        if (sellMode) {
            switch (slot) {
                case 45 -> selectSellSlot(selectedSellSlot);
                case 46 -> openAllSellConfirmation();
                case 47 -> minecraft.getConnection().sendCommand("910 townmarket return-buy");
                case CLOSE -> onClose();
                default -> { }
            }
            return;
        }
        switch (slot) {
            case 52 -> minecraft.getConnection().sendCommand("910 townmarket toggle-filter");
            case 34 -> minecraft.getConnection().sendCommand("910 townmarket cycle-trade-filter");
            case 33 -> minecraft.getConnection().sendCommand("910 townmarket team-manage");
            case 32 -> {
                if (menu.getSlot(29).getItem().isEmpty()) minecraft.getConnection().sendCommand("910 townmarket view-orders");
                else clickButton(32);
            }
            case 31 -> minecraft.getConnection().sendCommand("910 townmarket collect-ui");
            case 43 -> {
                clearSearch();
                clickButton(43);
            }
            case 46 -> focusSearch();
            default -> clickButton(slot);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (tradeConfirmOpen && !tradeAll && vertical != 0) {
            adjustTradeQuantity(vertical > 0 ? 1 : -1);
            return true;
        }
        if (!sellMode && !tradeConfirmOpen && vertical != 0
                && viewport.inside(mouseX, mouseY, GRID_X, GRID_Y, 3 * CARD_PITCH_X - 3, 5 * CARD_PITCH_Y - 3)) {
            int slot = vertical > 0 ? 45 : 47;
            if (hasAdjacentPage(slot)) clickButton(slot);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (!tradeConfirmOpen && draggingSearch && searchBox.isFocused()) {
            return searchBox.mouseDragged(viewport.toVirtual(event), dragX / viewport.scale(), dragY / viewport.scale());
        }
        return !tradeConfirmOpen && sellMode && super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingSearch) {
            draggingSearch = false;
            return searchBox.mouseReleased(viewport.toVirtual(event));
        }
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
                clearFocus();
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
    public boolean preeditUpdated(@Nullable PreeditEvent event) {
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
        int maximum = remainingLimit(stack, BUY_LIMIT, 0);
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

    private static int productX(int index) {
        return GRID_X + index % 3 * CARD_PITCH_X;
    }

    private static int productY(int index) {
        return GRID_Y + index / 3 * CARD_PITCH_Y;
    }

    private static int categoryY(int index) {
        return GRID_Y + index * CATEGORY_HEIGHT;
    }

    private static int sellX(int slot) {
        return SELL_X + slot % 9 * SELL_PITCH;
    }

    private static int sellY(int slot) {
        return slot < 9 ? GRID_Y + 3 * SELL_PITCH + 6 : GRID_Y + (slot / 9 - 1) * SELL_PITCH;
    }

    private void focusSearch() {
        if (searchBox == null) {
            return;
        }
        setFocused(searchBox);
    }

    private void clearSearch() {
        if (searchBox == null) {
            return;
        }
        searchBox.setValue("");
        clearFocus();
        searchDirty = false;
        lastSubmittedQuery = "";
    }

    private void cancelPendingSearch() {
        searchDirty = false;
        if (searchBox != null) {
            clearFocus();
        }
    }

    private static String titleQuery(String title) {
        String marker = " · 搜索·";
        int index = title.indexOf(marker);
        return index < 0 ? "" : title.substring(index + marker.length()).trim();
    }

    private boolean canHover(double x, double y, int left, int top, int width, int height) {
        return !tradeConfirmOpen && inside(x, y, left, top, width, height);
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

    private static String money(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private final class SearchInput extends EditBox {
        private final Font font;
        private int visibleFrom = -1;
        private boolean extracting;
        private int preeditInputHeight;
        @Nullable
        private PreeditEvent preeditEvent;
        @Nullable
        private IMEPreeditOverlay preedit;

        private SearchInput(Font font) {
            super(font, SEARCH_TEXT_X, SEARCH_TEXT_Y, SEARCH_TEXT_WIDTH, 12, Component.literal("搜索"));
            this.font = font;
            addFormatter((text, offset) -> {
                if (visibleFrom < 0) {
                    visibleFrom = offset;
                }
                return null;
            });
        }

        @Override
        public boolean preeditUpdated(@Nullable PreeditEvent event) {
            preeditEvent = event;
            preedit = null;
            return true;
        }

        @Override
        public void setFocused(boolean focused) {
            super.setFocused(focused);
            if (!isFocused()) {
                preeditUpdated(null);
            }
        }

        @Override
        public boolean canConsumeInput() {
            return !extracting && super.canConsumeInput();
        }

        @Override
        public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            // Draw the field in virtual coordinates and anchor native text input in screen coordinates.
            extracting = true;
            try {
                visibleFrom = -1;
                super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
            } finally {
                extracting = false;
            }
            if (canConsumeInput()) {
                String value = getValue();
                int start = Math.clamp(visibleFrom, 0, getCursorPosition());
                int caret = Math.min(SEARCH_TEXT_WIDTH, font.width(value.substring(start, getCursorPosition())));
                int x = Math.round(viewport.originX() + (getX() + caret) * viewport.scale());
                int y = Math.round(viewport.originY() + getY() * viewport.scale());
                int inputHeight = Math.max(1, Math.round(10 * viewport.scale()));
                if (preeditEvent == null) {
                    minecraft.textInputManager().setTextInputArea(x, y, x + 1, y + inputHeight);
                } else {
                    if (preedit == null || preeditInputHeight != inputHeight) {
                        preedit = new IMEPreeditOverlay(preeditEvent, font, inputHeight);
                        preeditInputHeight = inputHeight;
                    }
                    preedit.updateInputPosition(x, y);
                    graphics.setPreeditOverlay(preedit);
                }
            }
        }
    }

    private record MenuControl(int slot, int x, int y, int width, int height, String label,
                               boolean icon, boolean primary) {
        boolean contains(double mouseX, double mouseY) {
            return inside(mouseX, mouseY, x, y, width, height);
        }
    }
}

