package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.starsleap.townmarket.VendorShop;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;
import java.util.Locale;

public final class VendorScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int VIRTUAL_WIDTH = 552;
    private static final int VIRTUAL_HEIGHT = 282;
    private static final int HEADER = 38;
    private static final int GRID_X = 12;
    private static final int GRID_Y = 67;
    private static final int INVENTORY_CELL = 37;
    private static final int SHOP_COLUMNS = 5;
    private static final int SHOP_CARD_WIDTH = 67;
    private static final int SHOP_CARD_HEIGHT = 52;
    private static final int DETAILS_X = 363;
    private static final int DETAILS_WIDTH = VIRTUAL_WIDTH - DETAILS_X - 12;
    private static final int CONFIRM_WIDTH = 332;
    private static final int CONFIRM_HEIGHT = 164;
    private static final int CONFIRM_X = (VIRTUAL_WIDTH - CONFIRM_WIDTH) / 2;
    private static final int CONFIRM_Y = (VIRTUAL_HEIGHT - CONFIRM_HEIGHT) / 2;
    private static final int AMBER = 0xFFE3BA70;
    private static final int TEXT = 0xFFF7E9CD;
    private static final int MUTED = 0xFFB8C9BD;
    private final boolean contributionMode;
    private final boolean salvageMode;
    private final boolean shopMode;
    private int selectedSlot = -1;
    private ItemStack selectedStack = ItemStack.EMPTY;
    private boolean confirmOpen;
    private boolean shopPurchase;
    private int shopIndex = -1;
    private int quantity = 1;
    private int maximum = 1;
    private long openedAt;
    private long confirmOpenedAt;

    public VendorScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(
                menu,
                inventory,
                title,
                VIRTUAL_WIDTH,
                VIRTUAL_HEIGHT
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
        openedAt = System.currentTimeMillis();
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
        float reveal = UiMotion.fadeIn(openedAt, 240L);
        graphics.fill(2, 2, imageWidth + 2, imageHeight + 2, UiMotion.alpha(0xFF081611, 0.5F * reveal));
        graphics.fill(0, 0, imageWidth, imageHeight, 0xFFF2EBDD);
        graphics.fillGradient(0, 0, imageWidth, HEADER, 0xFF15392F, 0xFF245146);
        UiMotion.headerGlint(graphics, 0, HEADER - 2, imageWidth, openedAt);
        graphics.fill(0, HEADER, imageWidth, HEADER + 1, 0xFF8F7855);
        graphics.fill(0, HEADER, Math.round(imageWidth * reveal), HEADER + 1, AMBER);
        graphics.fill(0, imageHeight - 27, imageWidth, imageHeight, 0xFFE5DBC8);

        Font font = minecraft.font;
        String heading = shopMode ? "阿玖 · 进货货架" : salvageMode ? "阿玖 · 普通物资回收" : "阿玖 · 菜市场贡献";
        String subheading = shopMode ? "使用团队余额购买" : salvageMode ? "回收收益计入团队余额" : "贡献稀缺货物以提升关系";
        text(graphics, font, heading, 12, 8, TEXT);
        text(graphics, font, subheading, 12, 22, MUTED);
        drawHeaderButton(graphics, font, "与阿玖交谈", imageWidth - 126, 65, mouseX, mouseY);
        drawHeaderButton(graphics, font, "关闭", imageWidth - 53, 41, mouseX, mouseY);

        if (shopMode) {
            drawShop(graphics, font, mouseX, mouseY);
            drawShopInfo(graphics, font, DETAILS_X, GRID_Y, DETAILS_WIDTH);
        } else {
            drawInventory(graphics, font, mouseX, mouseY);
            if (contributionMode) {
                drawProgress(graphics, font, DETAILS_X, GRID_Y, DETAILS_WIDTH);
            } else {
                drawSalvageInfo(graphics, font, DETAILS_X, GRID_Y, DETAILS_WIDTH);
            }
        }
        text(graphics, font, "关系 " + reputationTier() + " · " + rewardedDescription(),
                12, imageHeight - 17, 0xFF3C5C50);
        drawConfirmation(graphics, font, mouseX, mouseY);
        graphics.pose().popMatrix();
    }

    private void drawInventory(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {
        String heading = salvageMode ? "可回收的背包物资" : "可贡献的背包物资";
        text(graphics, font, heading, GRID_X, GRID_Y - 16, 0xFF34483C);
        boolean hasItems = false;
        for (int slot = 0; slot < 36; slot++) {
            int x = inventoryX(slot);
            int y = inventoryY(slot);
            boolean hovered = canHover(mouseX, mouseY, x, y, INVENTORY_CELL - 3, INVENTORY_CELL - 3);
            boolean selected = slot == selectedSlot;
            ItemStack stack = menu.getSlot(slot).getItem();
            drawTile(graphics, x, y, INVENTORY_CELL - 3, INVENTORY_CELL - 3,
                    stack.isEmpty(), hovered || selected);
            if (!stack.isEmpty()) {
                hasItems = true;
                graphics.item(stack, x + 9, y + 7);
                String count = Integer.toString(stack.getCount());
                text(graphics, font, count, x + INVENTORY_CELL - 8 - font.width(count),
                        y + INVENTORY_CELL - 14, 0xFF30453A);
                if (hovered) {
                    graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
                }
            }
        }
        if (!hasItems) {
            text(graphics, font, "背包里没有可交付的物品", GRID_X, GRID_Y + 4 * INVENTORY_CELL + 7, 0xFF665F51);
        }
    }

    private void drawShop(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {
        text(graphics, font, "今日货架", GRID_X, GRID_Y - 16, 0xFF34483C);
        boolean hasGoods = false;
        for (int index = 0; index < VendorShop.size(); index++) {
            int x = shopX(index);
            int y = shopY(index);
            ItemStack stack = menu.getSlot(36 + index).getItem();
            boolean hovered = canHover(mouseX, mouseY, x, y, SHOP_CARD_WIDTH - 3, SHOP_CARD_HEIGHT - 3);
            drawTile(graphics, x, y, SHOP_CARD_WIDTH - 3, SHOP_CARD_HEIGHT - 3, stack.isEmpty(), hovered);
            if (stack.isEmpty()) {
                continue;
            }
            hasGoods = true;
            graphics.item(stack, x + 6, y + 6);
            text(graphics, font, trim(font, stack.getHoverName().getString(), SHOP_CARD_WIDTH - 13),
                    x + 6, y + 23, 0xFF30453A);
            String price = lore(stack).stream().map(Component::getString)
                    .filter(line -> line.startsWith("910 黑市售价："))
                    .map(line -> line.substring("910 黑市售价：".length()))
                    .findFirst().orElse("");
            if (!price.isEmpty()) {
                text(graphics, font, trim(font, price, SHOP_CARD_WIDTH - 13), x + 6, y + 36, 0xFF28705B);
            }
            if (hovered) {
                graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
        }
        if (!hasGoods) {
            text(graphics, font, "今日没有可购买的商品", GRID_X,
                    GRID_Y + 3 * SHOP_CARD_HEIGHT + 5, 0xFF665F51);
        }
    }

    private static void drawTile(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
                                 boolean empty, boolean hovered) {
        graphics.fill(x, y, x + width, y + height, hovered && !empty ? 0xFF699685 : 0xFFD4CBB7);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1,
                empty ? 0xFFEAE3D4 : hovered ? 0xFFE4F0E3 : 0xFFFFFBF2);
    }

    private void drawHeaderButton(GuiGraphicsExtractor graphics, Font font, String label, int x, int width,
                                  int mouseX, int mouseY) {
        boolean hovered = canHover(mouseX, mouseY, x, 9, width, 20);
        graphics.fill(x, 9, x + width, 29, hovered ? 0xFF498171 : 0xFF315D51);
        text(graphics, font, label, x + (width - font.width(label)) / 2, 15, TEXT);
    }

    private String rewardedDescription() {
        return rewarded()
                ? "已领取终端"
                : String.format(Locale.ROOT, "%.1f / 100", progress());
    }

    private void drawProgress(
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int y,
            int width
    ) {
        graphics.fill(x, y, x + width, y + 142, 0xFF20382F);
        graphics.fill(x, y, x + width, y + 2, AMBER);
        graphics.item(new ItemStack(Items.EMERALD), x + 10, y + 12);
        String progressLine = progressLine();
        text(graphics, font, trim(font, progressLine, width - 36),
                x + 32, y + 14, 0xFFE0B45C);
        double progress = progress();
        text(graphics, font, "关系：" + reputationTier(), x + 10, y + 37, MUTED);
        graphics.fill(x + 10, y + 54, x + width - 10, y + 62, 0xFF345347);
        double fraction = Math.clamp(progress / 100.0, 0.0, 1.0) * UiMotion.fadeIn(openedAt, 420L);
        graphics.fill(x + 10, y + 54, x + 10 + (int) ((width - 20) * fraction), y + 62,
                rewarded() ? 0xFF85BEA5 : AMBER);
        text(graphics, font, "20 · 熟客", x + 10, y + 72, MUTED);
        text(graphics, font, "60 · 常客", x + 10, y + 86, MUTED);
        text(graphics, font, "90 · 内圈客人", x + 10, y + 100, MUTED);
        if (rewarded()) {
            text(graphics, font, "终端奖励已领取", x + 10, y + 118, 0xFF76BDA9);
        } else {
            text(graphics, font, "100 · 终局凭证", x + 10, y + 118, 0xFFE0B45C);
        }
    }

    private void drawSalvageInfo(
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int y,
            int width
    ) {
        graphics.fill(x, y, x + width, y + 142, 0xFF20382F);
        graphics.fill(x, y, x + width, y + 2, AMBER);
        graphics.item(new ItemStack(Items.CHEST), x + 10, y + 12);
        text(graphics, font, "普通回收", x + 32, y + 14, 0xFFE0B45C);
        text(graphics, font, "高价值货物可用于贡献", x + 10, y + 43, MUTED);
        text(graphics, font, "关系等级会提高回收价", x + 10, y + 64, MUTED);
    }

    private void drawShopInfo(
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int y,
            int width
    ) {
        graphics.fill(x, y, x + width, y + 142, 0xFF20382F);
        graphics.fill(x, y, x + width, y + 2, AMBER);
        graphics.item(new ItemStack(Items.CHEST), x + 10, y + 12);
        text(graphics, font, "商队库存", x + 32, y + 14, 0xFFE0B45C);
        text(graphics, font, "点击商品可选购数量", x + 10, y + 43, MUTED);
        text(graphics, font, "每天刷新库存和购买额度", x + 10, y + 64, MUTED);
        text(graphics, font, "货物直接放入背包", x + 10, y + 85, 0xFF92CDB9);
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
        float reveal = UiMotion.fadeIn(confirmOpenedAt, 170L);
        graphics.fill(0, 0, imageWidth, imageHeight, UiMotion.alpha(0xFF131F19, 0.72F * reveal));
        int panelX = CONFIRM_X;
        int panelY = CONFIRM_Y;
        int panelWidth = CONFIRM_WIDTH;
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + CONFIRM_HEIGHT, 0xFF1B3028);
        graphics.fillGradient(panelX, panelY, panelX + panelWidth, panelY + 26, 0xFF15392F, 0xFF245146);
        graphics.fill(panelX, panelY + 26, panelX + Math.round(panelWidth * reveal), panelY + 28, AMBER);
        text(graphics, font, shopPurchase ? "确认购买"
                        : salvageMode ? "确认普通回收" : "确认交付贡献",
                panelX + 10, panelY + 8, 0xFFFFEDC2);
        graphics.item(selectedStack, panelX + 12, panelY + 31);
        text(graphics, font, trim(font, selectedStack.getHoverName().getString(),
                        panelWidth - 60),
                panelX + 34, panelY + 30, 0xFFF1E8D4);
        double unit = unitPrice();
        text(graphics, font, "单价 " + money(unit)
                        + (shopPurchase ? " · 预计花费 "
                        : salvageMode ? " · 预计回收 " : " · 物资估价 ")
                        + money(unit * quantity),
                panelX + 12, panelY + 50, MUTED);
        text(graphics, font, "数量：" + quantity + " / " + maximum,
                panelX + 12, panelY + 67, 0xFFE0B45C);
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
        drawDialogButton(graphics, font, shopPurchase ? "确认购买"
                        : salvageMode ? "确认回收" : "确认交付",
                panelX + panelWidth - 112, panelY + 122, 100, 22, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (confirmOpen) {
            return confirmationClicked(event);
        }
        if (inside(event.x(), event.y(), imageWidth - 53, 9, 41, 20)) {
            onClose();
            return true;
        }
        if (inside(event.x(), event.y(), imageWidth - 126, 9, 65, 20)) {
            minecraft.getConnection().sendCommand("910 townmarket vendor dialogue");
            return true;
        }
        if (shopMode) {
            for (int index = 0; index < VendorShop.size(); index++) {
                if (inside(event.x(), event.y(), shopX(index), shopY(index), SHOP_CARD_WIDTH - 3, SHOP_CARD_HEIGHT - 3)) {
                    ItemStack stack = menu.getSlot(36 + index).getItem();
                    int available = remainingLimit(stack, "今日可买：");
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
                if (inside(event.x(), event.y(), inventoryX(slot), inventoryY(slot),
                        INVENTORY_CELL - 3, INVENTORY_CELL - 3)) {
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

    private boolean confirmationClicked(MouseButtonEvent event) {
        int panelWidth = CONFIRM_WIDTH;
        int panelX = CONFIRM_X;
        int panelY = CONFIRM_Y;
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

    private static int inventoryX(int slot) {
        return GRID_X + slot % 9 * INVENTORY_CELL;
    }

    private static int inventoryY(int slot) {
        return GRID_Y + slot / 9 * INVENTORY_CELL;
    }

    private static int shopX(int index) {
        return GRID_X + index % SHOP_COLUMNS * SHOP_CARD_WIDTH;
    }

    private static int shopY(int index) {
        return GRID_Y + index / SHOP_COLUMNS * SHOP_CARD_HEIGHT;
    }

    private String progressLine() {
        for (Component component : lore(menu.getSlot(51).getItem())) {
            String value = component.getString();
            if (value.startsWith("菜市场贡献：")) {
                return value;
            }
        }
        return "菜市场贡献：0.00 / 100";
    }

    private double progress() {
        String value = progressLine().replace("菜市场贡献：", "").split("/")[0].trim();
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException ignored) {
            return 0.0;
        }
    }

    private String reputationTier() {
        double value = progress();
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
        for (Component component : lore(stack)) {
            String line = component.getString();
            if (line.startsWith(prefix)) {
                try {
                    return Integer.parseInt(line.substring(prefix.length()).trim());
                } catch (NumberFormatException ignored) {
                    return 0;
                }
            }
        }
        return 0;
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
                hover ? 0xFF4B7C6A : 0xFF31594B);
        text(graphics, font, label,
                x + (width - font.width(label)) / 2,
                y + (height - 8) / 2, 0xFFF6E7C2);
    }

    private static List<Component> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private static String trim(Font font, String value, int width) {
        return font.width(value) <= width ? value
                : font.plainSubstrByWidth(value, Math.max(0, width - font.width("…"))) + "…";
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

    private boolean canHover(double x, double y, int rx, int ry, int rw, int rh) {
        return !confirmOpen && inside(x, y, rx, ry, rw, rh);
    }

    private boolean inside(double x, double y, int rx, int ry, int rw, int rh) {
        return viewport().inside(x, y, rx, ry, rw, rh);
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, VIRTUAL_WIDTH, VIRTUAL_HEIGHT);
    }

}
