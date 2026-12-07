package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.starsleap.townmarket.TownMarketMenu;
import com.starsleap.townmarket.TownMarketMod;
import com.starsleap.townmarket.VendorShop;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;
import java.util.Locale;

import static com.starsleap.townmarket.client.TownUi.*;

public final class VendorScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int WIDTH = 552;
    private static final int HEIGHT = 298;
    private static final int HEADER = 43;
    private static final int GRID_X = 12;
    private static final int GRID_Y = 70;
    private static final int INVENTORY_CELL = 37;
    private static final int SHOP_COLUMNS = 5;
    private static final int SHOP_CARD_WIDTH = 68;
    private static final int SHOP_CARD_HEIGHT = 54;
    private static final int DETAILS_X = 364;
    private static final int DETAILS_WIDTH = WIDTH - DETAILS_X - 12;
    private static final int DETAILS_HEIGHT = 183;
    private static final int FOOTER_Y = 261;
    private static final int CLOSE_X = WIDTH - 64;
    private static final int CLOSE_WIDTH = 52;
    private static final int TALK_X = CLOSE_X - 91;
    private static final int TALK_WIDTH = 85;
    private static final int HEADER_BUTTON_Y = 11;
    private static final int HEADER_BUTTON_HEIGHT = 21;
    private static final String PRICE_PREFIX = "910 黑市售价：";
    private static final String STOCK_PREFIX = "今日可买：";
    private static final String PROGRESS_PREFIX = "菜市场贡献：";
    private static final Identifier PORTRAIT = Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID,
            "textures/gui/portraits/vendor.png");
    private static final List<String> ADJUSTMENTS = List.of("-8", "-1", "+1", "+8", "整组");
    private final boolean contributionMode;
    private final boolean salvageMode;
    private final boolean shopMode;
    private final TradeTicket ticket = new TradeTicket(WIDTH, HEIGHT);
    private UiViewport viewport;
    private int selectedSlot = -1;
    private ItemStack selectedStack = ItemStack.EMPTY;
    private boolean confirmOpen;
    private boolean shopPurchase;
    private int shopIndex = -1;
    private int quantity = 1;
    private int maximum = 1;
    private final long openedAt = System.currentTimeMillis();
    private long confirmOpenedAt;

    public VendorScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(
                menu,
                inventory,
                title,
                WIDTH,
                HEIGHT
        );
        this.contributionMode = title.getString().contains("contribute");
        this.salvageMode = title.getString().contains("salvage");
        this.shopMode = title.getString().contains("shop");
    }

    @Override
    protected void init() {
        super.init();
        leftPos = 0;
        topPos = 0;
        viewport = UiViewport.fit(width, height, WIDTH, HEIGHT);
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
        frame(graphics, 0, 0, WIDTH, HEIGHT, HEADER, false, openedAt);
        graphics.fill(1, FOOTER_Y, WIDTH - 1, HEIGHT - 5, PAPER_SHADE);
        graphics.fill(2, FOOTER_Y, WIDTH - 2, FOOTER_Y + 1, PAPER_LINE);
        seal(graphics, 12, 8, 26);

        Font font = minecraft.font;
        String heading = shopMode ? "阿玖 · 进货货架" : salvageMode ? "阿玖 · 普通物资回收" : "阿玖 · 菜市场贡献";
        String subheading = shopMode ? "使用团队余额购买" : salvageMode ? "回收收益计入团队余额" : "贡献稀缺货物以提升关系";
        graphics.text(font, heading, 44, 12, TEXT, false);
        graphics.text(font, subheading, 44, 26, MUTED, false);
        button(graphics, font, "与阿玖交谈", TALK_X, HEADER_BUTTON_Y, TALK_WIDTH, HEADER_BUTTON_HEIGHT,
                headerHover(x, y, TALK_X, TALK_WIDTH), false, true);
        button(graphics, font, "关闭", CLOSE_X, HEADER_BUTTON_Y, CLOSE_WIDTH, HEADER_BUTTON_HEIGHT,
                headerHover(x, y, CLOSE_X, CLOSE_WIDTH), false, true);

        boolean collected = rewarded();
        double progress = progress();
        if (shopMode) {
            drawShop(graphics, font, x, y, mouseX, mouseY);
        } else {
            drawInventory(graphics, font, x, y, mouseX, mouseY, collected);
        }
        drawLedger(graphics, font, progress, collected);
        String status = shopMode ? "货物会直接放入背包" : salvageMode ? "请选择需要回收的物品数量"
                : collected ? "终端奖励已领取" : "请选择需要贡献的物品数量";
        graphics.text(font, status, 12, FOOTER_Y + 13, MUTED_INK, false);
        if (shopMode || salvageMode) {
            String contribution = collected ? "终端奖励已领取" : "贡献 " + String.format(Locale.ROOT, "%.1f / 100", progress);
            graphics.text(font, contribution, WIDTH - 12 - font.width(contribution), FOOTER_Y + 13, BRONZE_INK, false);
        }
        drawConfirmation(graphics, font, x, y);
        graphics.pose().popMatrix();
    }

    private void drawInventory(GuiGraphicsExtractor graphics, Font font, double x, double y,
                               int mouseX, int mouseY, boolean collected) {
        section(graphics, font, salvageMode ? "可回收的背包物资" : "可贡献的背包物资", GRID_X, 54, 9 * INVENTORY_CELL - 3);
        boolean hasItems = false;
        for (int slot = 0; slot < 36; slot++) {
            int left = inventoryX(slot);
            int top = inventoryY(slot);
            int size = INVENTORY_CELL - 3;
            boolean hover = canHover(x, y, left, top, size, size);
            ItemStack stack = menu.getSlot(slot).getItem();
            hasItems |= !stack.isEmpty();
            itemTile(graphics, stack, font, left, top, size, hover, slot == selectedSlot, !contributionMode || !collected);
            if (hover && !stack.isEmpty()) {
                graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
        }
        if (!hasItems) {
            graphics.text(font, "背包里没有可交付的物品", GRID_X + 1, 234, MUTED_INK, false);
        }
    }

    private void drawShop(GuiGraphicsExtractor graphics, Font font, double x, double y, int mouseX, int mouseY) {
        section(graphics, font, "今日货架", GRID_X, 54, SHOP_COLUMNS * SHOP_CARD_WIDTH - 3);
        boolean hasGoods = false;
        for (int index = 0; index < VendorShop.size(); index++) {
            int left = shopX(index);
            int top = shopY(index);
            ItemStack stack = menu.getSlot(36 + index).getItem();
            if (stack.isEmpty()) {
                continue;
            }
            hasGoods = true;
            boolean hover = canHover(x, y, left, top, SHOP_CARD_WIDTH - 3, SHOP_CARD_HEIGHT - 3);
            int available = remainingLimit(stack, STOCK_PREFIX);
            card(graphics, left, top, SHOP_CARD_WIDTH - 3, SHOP_CARD_HEIGHT - 3,
                    hover && available > 0 ? SELECTED : available > 0 ? PAPER_LIGHT : PAPER_SHADE,
                    hover && available > 0 ? COPPER : PAPER_LINE);
            card(graphics, left + 4, top + 4, 20, 19, PAPER_SHADE, PAPER_LINE);
            graphics.item(stack, left + 6, top + 6);
            String stock = available > 0 ? "×" + available : "售罄";
            graphics.text(font, stock, left + SHOP_CARD_WIDTH - 8 - font.width(stock), top + 10, MUTED_INK, false);
            String name = trim(font, stack.getHoverName().getString(), SHOP_CARD_WIDTH - 13);
            graphics.text(font, name, left + 5, top + 25, INK, false);
            graphics.fill(left + 5, top + 36, left + SHOP_CARD_WIDTH - 8, top + 37, PAPER_LINE);
            String price = valueAfter(stack, PRICE_PREFIX);
            graphics.text(font, trim(font, price, SHOP_CARD_WIDTH - 13), left + 5, top + 40, BRONZE_INK, false);
            if (hover) {
                actionCursor(graphics, available > 0);
                graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
        }
        if (!hasGoods) {
            int center = GRID_X + (SHOP_COLUMNS * SHOP_CARD_WIDTH - 3) / 2;
            seal(graphics, center - 16, 127, 32);
            String label = "今日没有可购买的商品";
            graphics.text(font, label, center - font.width(label) / 2, 167, MUTED_INK, false);
        }
    }

    private boolean headerHover(double x, double y, int left, int width) {
        return canHover(x, y, left, HEADER_BUTTON_Y, width, HEADER_BUTTON_HEIGHT);
    }

    private void drawLedger(GuiGraphicsExtractor graphics, Font font, double progress, boolean collected) {
        String heading = shopMode ? "商队库存" : salvageMode ? "回收规则" : "贡献进度";
        section(graphics, font, heading, DETAILS_X, 54, DETAILS_WIDTH);
        card(graphics, DETAILS_X, GRID_Y, DETAILS_WIDTH, DETAILS_HEIGHT, DARK_PANEL, DARK_LINE);
        graphics.fill(DETAILS_X + 3, GRID_Y + 1, DETAILS_X + DETAILS_WIDTH - 3, GRID_Y + 2, COPPER);
        int x = DETAILS_X + 11;
        int y = GRID_Y + 12;
        int portraitX = DETAILS_X + DETAILS_WIDTH - 53;
        card(graphics, portraitX - 2, y - 2, 46, 77, INDIGO, COPPER);
        graphics.blit(PORTRAIT, portraitX, y, portraitX + 42, y + 73, 0, 1, 0, 1);

        graphics.text(font, "阿玖", x, y + 4, GOLD, false);
        graphics.text(font, "关系 · " + reputationTier(progress), x, y + 19, TEXT, false);
        if (shopMode) {
            graphics.text(font, "点击商品可选购数量", x, y + 44, MUTED, false);
            graphics.text(font, "每天刷新库存与额度", x, y + 60, MUTED, false);
        } else if (salvageMode) {
            graphics.text(font, "高价值货物可用于贡献", x, y + 44, MUTED, false);
            graphics.text(font, "关系等级会提高回收价", x, y + 60, MUTED, false);
        } else {
            graphics.text(font, String.format(Locale.ROOT, "%.1f / 100", progress), x, y + 48, GOLD, false);
        }

        int barX = x;
        int barY = GRID_Y + 99;
        int barWidth = DETAILS_WIDTH - 22;
        graphics.fill(barX, barY, barX + barWidth, barY + 8, DARK_LINE);
        double fraction = Math.clamp(progress / 100.0, 0.0, 1.0) * UiMotion.fadeIn(openedAt, 460L);
        if (fraction > 0) {
            graphics.fillGradient(barX, barY, barX + (int) (barWidth * fraction), barY + 8, GOLD, COPPER);
        }
        drawMilestone(graphics, font, barX, barY, "熟客", 20, progress, 20, barWidth);
        drawMilestone(graphics, font, barX, barY, "常客", 60, progress, 75, barWidth);
        drawMilestone(graphics, font, barX, barY, "内圈客人", 90, progress, barWidth - 24, barWidth);
        graphics.fill(x, GRID_Y + 148, DETAILS_X + DETAILS_WIDTH - 11, GRID_Y + 149, DARK_LINE);
        String terminal = collected ? "终端奖励已领取" : "100 · 终局凭证";
        graphics.text(font, terminal, x, GRID_Y + 159, collected ? 0xFFBDDECC : GOLD, false);
    }

    private static void drawMilestone(GuiGraphicsExtractor graphics, Font font, int x, int y,
                                      String title, int mark, double progress, int labelCenter, int barWidth) {
        int tick = x + barWidth * mark / 100;
        int color = progress >= mark ? GOLD : MUTED;
        graphics.fill(tick, y - 2, tick + 1, y + 11, color);
        String number = Integer.toString(mark);
        graphics.text(font, number, x + labelCenter - font.width(number) / 2, y + 17, color, false);
        graphics.text(font, title, x + labelCenter - font.width(title) / 2, y + 30, color, false);
    }

    private void drawConfirmation(GuiGraphicsExtractor graphics, Font font, double x, double y) {
        if (!confirmOpen || selectedStack.isEmpty()) {
            return;
        }
        double unit = unitPrice();
        String heading = shopPurchase ? "确认购买" : salvageMode ? "确认普通回收" : "确认交付贡献";
        String price = "单价 " + money(unit) + (shopPurchase ? " · 预计花费 "
                : salvageMode ? " · 预计回收 " : " · 物资估价 ") + money(unit * quantity);
        String detail = shopPurchase ? "从团队余额扣款，货物直接放入背包。"
                : salvageMode ? "从背包扣除物品，收益计入团队余额。" : "从背包扣除物品并计入菜市场贡献。";
        ticket.draw(graphics, font, confirmOpenedAt, selectedStack, selectedStack.getHoverName().getString(),
                heading, price, detail, quantity, maximum, ADJUSTMENTS,
                shopPurchase ? "确认购买" : salvageMode ? "确认回收" : "确认交付", x, y);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        double x = viewport.toVirtualX(event.x());
        double y = viewport.toVirtualY(event.y());
        if (confirmOpen) {
            return confirmationClicked(x, y);
        }
        if (headerHover(x, y, CLOSE_X, CLOSE_WIDTH)) {
            onClose();
            return true;
        }
        if (headerHover(x, y, TALK_X, TALK_WIDTH)) {
            minecraft.getConnection().sendCommand("910 townmarket vendor dialogue");
            return true;
        }
        if (shopMode) {
            for (int index = 0; index < VendorShop.size(); index++) {
                if (inside(x, y, shopX(index), shopY(index), SHOP_CARD_WIDTH - 3, SHOP_CARD_HEIGHT - 3)) {
                    ItemStack stack = menu.getSlot(36 + index).getItem();
                    int available = remainingLimit(stack, STOCK_PREFIX);
                    if (!stack.isEmpty() && available > 0) {
                        shopIndex = index;
                        selectedSlot = -1;
                        openConfirmation(stack, Math.min(64, available), true);
                        minecraft.getConnection().sendCommand("910 townmarket vendor buy-prepare " + index);
                    }
                    return true;
                }
            }
        } else {
            for (int slot = 0; slot < 36; slot++) {
                if (inside(x, y, inventoryX(slot), inventoryY(slot), INVENTORY_CELL - 3, INVENTORY_CELL - 3)) {
                    ItemStack stack = menu.getSlot(slot).getItem();
                    if (!stack.isEmpty() && (!contributionMode || !rewarded())) {
                        selectedSlot = slot;
                        shopIndex = -1;
                        openConfirmation(stack, stack.getCount(), false);
                        minecraft.getConnection().sendCommand("910 townmarket vendor prepare " + slot);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    private void openConfirmation(ItemStack stack, int count, boolean purchase) {
        selectedStack = stack.copyWithCount(1);
        shopPurchase = purchase;
        maximum = count;
        quantity = 1;
        confirmOpen = true;
        confirmOpenedAt = System.currentTimeMillis();
    }

    private boolean confirmationClicked(double x, double y) {
        switch (ticket.quantityAt(x, y, ADJUSTMENTS.size())) {
            case 0 -> adjust(-8);
            case 1 -> adjust(-1);
            case 2 -> adjust(1);
            case 3 -> adjust(8);
            case 4 -> quantity = maximum;
            default -> {
                if (ticket.cancelAt(x, y)) {
                    confirmOpen = false;
                } else if (ticket.confirmAt(x, y)) {
                    confirmTrade();
                }
            }
        }
        return true;
    }

    private void confirmTrade() {
        minecraft.getConnection().sendCommand(shopPurchase
                ? "910 townmarket vendor buy-confirm " + shopIndex + " " + quantity
                : "910 townmarket vendor confirm " + selectedSlot + " " + quantity);
        onClose();
    }

    private void adjust(int delta) {
        quantity = Math.max(1, Math.min(maximum, quantity + delta));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (confirmOpen && vertical != 0) {
            adjust(vertical > 0 ? 1 : -1);
            return true;
        }
        return false;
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
                confirmTrade();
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

    private static int inventoryX(int slot) {
        return GRID_X + slot % 9 * INVENTORY_CELL;
    }

    private static int inventoryY(int slot) {
        return slot < 9 ? GRID_Y + 3 * INVENTORY_CELL + 6 : GRID_Y + (slot / 9 - 1) * INVENTORY_CELL;
    }

    private static int shopX(int index) {
        return GRID_X + index % SHOP_COLUMNS * SHOP_CARD_WIDTH;
    }

    private static int shopY(int index) {
        return GRID_Y + index / SHOP_COLUMNS * SHOP_CARD_HEIGHT;
    }

    private double progress() {
        ItemStack status = menu.getSlot(51).getItem();
        String label = status.getHoverName().getString();
        String progress = label.startsWith(PROGRESS_PREFIX) ? label.substring(PROGRESS_PREFIX.length())
                : valueAfter(status, PROGRESS_PREFIX);
        String value = progress.split("/", 2)[0].trim();
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException ignored) {
            return 0.0;
        }
    }

    private static String reputationTier(double value) {
        if (value >= 90.0) {
            return "内圈客人";
        }
        if (value >= 60.0) {
            return "常客";
        }
        if (value >= 20.0) {
            return "熟客";
        }
        return "陌生商客";
    }

    private boolean rewarded() {
        return lore(menu.getSlot(51).getItem()).stream()
                .anyMatch(line -> line.getString().contains("领取过"));
    }

    private double unitPrice() {
        String prefix = shopPurchase ? "910 黑市售价：" : "910 菜市场价：";
        for (Component component : lore(selectedStack)) {
            String line = component.getString();
            String activePrefix = line.startsWith("普通回收：")
                    ? "普通回收："
                    : prefix;
            if (line.startsWith(activePrefix)) {
                try {
                    return Double.parseDouble(line.substring(activePrefix.length()).trim());
                } catch (NumberFormatException ignored) {
                    return 0.0;
                }
            }
        }
        return 0.0;
    }

    private static int remainingLimit(ItemStack stack, String prefix) {
        try {
            return Integer.parseInt(valueAfter(stack, prefix));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static String valueAfter(ItemStack stack, String prefix) {
        for (Component component : lore(stack)) {
            String line = component.getString();
            if (line.startsWith(prefix)) {
                return line.substring(prefix.length()).trim();
            }
        }
        return "";
    }

    private static List<Component> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private static String money(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private boolean canHover(double x, double y, int left, int top, int width, int height) {
        return !confirmOpen && inside(x, y, left, top, width, height);
    }

}
