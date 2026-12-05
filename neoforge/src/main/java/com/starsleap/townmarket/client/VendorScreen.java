package com.starsleap.townmarket.client;

import com.starsleap.townmarket.VendorShop;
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
    private enum StoryTopic {
        ROOT,
        MARKET,
        REWARD,
        IDENTITY
    }

    private static final int VIRTUAL_WIDTH = 700;
    private static final int VIRTUAL_HEIGHT = 400;
    private static final int HEADER = 36;
    private static final int FOOTER = 30;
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
    private boolean storyOpen;
    private StoryTopic storyTopic = StoryTopic.ROOT;
    private long openedAt;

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
        storyOpen = false;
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
        graphics.pose().translate(0.0F, (1.0F - reveal) * 7.0F);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight,
                UiMotion.alpha(0xFF101514, reveal));
        graphics.fill(x, y, x + imageWidth, y + HEADER,
                UiMotion.alpha(0xFF071E1C, reveal));
        graphics.fill(x, y + yOffset(), x + imageWidth, y + imageHeight - FOOTER, 0xFF1A2321);
        graphics.fill(x, y + imageHeight - FOOTER, x + imageWidth, y + imageHeight, 0xFF0B1110);
        graphics.fill(x, y + HEADER, x + imageWidth, y + HEADER + 2,
                UiMotion.blend(0xFF8B6A32, 0xFFE0B45C, UiMotion.pulse(2400L)));

        Font font = minecraft.font;
        text(graphics, font,
                shopMode ? "阿玖 · 进货货架"
                        : salvageMode ? "阿玖 · 普通物资回收"
                        : "阿玖 · 菜市场贡献",
                x + 12, y + 8, 0xFFFFEDC2);
        text(graphics, font,
                shopMode
                        ? "今日随机库存 · 熟客可见更多货"
                        : salvageMode
                        ? "低价回收普通物资 · 换取团队余额"
                        : "只收稀缺货 · 20 / 60 / 90 提升关系",
                x + 12, y + 21, 0xFFB6A57F);
        drawStoryButton(graphics, font, mouseX, mouseY);
        drawClose(graphics, font, mouseX, mouseY);

        int panelWidth = Math.max(120, Math.min(180, imageWidth / 3));
        int gridY = y + yOffset();
        if (contributionMode || salvageMode) {
            int cell = cellSize();
            int gridWidth = cell * 9;
            int gridX = x + Math.max(10, (imageWidth - panelWidth - gridWidth) / 2);
            graphics.fill(gridX - 8, gridY - 8, gridX + gridWidth + 6,
                    gridY + cell * 4 + 6, 0xFF131A19);
            text(graphics, font,
                    salvageMode ? "你的背包 · 可低价回收" : "你的背包 · 可贡献物资",
                    gridX - 4, gridY - 18, 0xFFE0B45C);
            for (int slot = 0; slot < 36; slot++) {
                int column = slot % 9;
                int row = slot / 9;
                int slotX = gridX + column * cell;
                int slotY = gridY + row * cell;
                ItemStack stack = menu.getSlot(slot).getItem();
                graphics.fill(slotX, slotY, slotX + cell - 2, slotY + cell - 2, 0xFF4B3D26);
                graphics.fill(slotX + 1, slotY + 1, slotX + cell - 3, slotY + cell - 3,
                        stack.isEmpty() ? 0x44263330 : 0xFF232D2A);
                if (slot == selectedSlot) {
                    graphics.fill(slotX - 1, slotY - 1,
                            slotX + cell - 1, slotY + cell - 1, 0xFFE0B45C);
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
            if (contributionMode) {
                drawProgress(graphics, font, x + imageWidth - panelWidth - 8,
                        gridY, panelWidth);
            } else {
                drawSalvageInfo(graphics, font, x + imageWidth - panelWidth - 8,
                        gridY, panelWidth);
            }
        } else {
            int shopCell = 42;
            int columns = 5;
            int shopWidth = columns * shopCell;
            int shopX = x + Math.max(28, (imageWidth - shopWidth - panelWidth - 24) / 2);
            text(graphics, font, "阿玖的库存 · 前期基础补给",
                    shopX, gridY - 18, 0xFFE0B45C);
            for (int index = 0; index < VendorShop.size(); index++) {
                int column = index % columns;
                int row = index / columns;
                int slotX = shopX + column * shopCell;
                int slotY = gridY + row * shopCell;
                ItemStack stack = menu.getSlot(36 + index).getItem();
                graphics.fill(slotX, slotY, slotX + shopCell - 2, slotY + shopCell - 2, 0xFF5A4729);
                graphics.fill(slotX + 1, slotY + 1,
                        slotX + shopCell - 3, slotY + shopCell - 3, 0xFF222C29);
                if (!stack.isEmpty()) {
                    graphics.item(stack, slotX + (shopCell - 18) / 2,
                            slotY + (shopCell - 18) / 2);
                    if (inside(mouseX, mouseY, slotX, slotY, shopCell - 2, shopCell - 2)) {
                        graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
                    }
                }
            }
            drawShopInfo(graphics, font, x + imageWidth - panelWidth - 8, gridY, panelWidth);
        }
        drawVendorRemark(graphics, font, x, y);
        drawConfirmation(graphics, font, mouseX, mouseY);
        graphics.pose().popMatrix();
    }

    private void drawVendorRemark(
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int y
    ) {
        int top = y + 306;
        graphics.fill(x + 12, top, x + imageWidth - 12, top + 50, 0xFF111918);
        graphics.fill(x + 12, top, x + 15, top + 50, 0xFFC79A46);
        text(graphics, font, "阿玖", x + 26, top + 9, 0xFFE0B45C);
        String line = shopMode
                ? "“今晚只摆这些。明天来，货就会换一批。”"
                : salvageMode
                ? "“普通货不值钱，但总比堆在箱子里强。”"
                : "“账是账，情分是情分。带真正稀缺的货来。”";
        text(graphics, font, line, x + 68, top + 9, 0xFFF1E8D4);
        text(graphics, font,
                "关系阶段：" + reputationTier() + " · 贡献 " + rewardedDescription(),
                x + 26, top + 29, 0xFF8CA49E);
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
        graphics.fill(x, y, x + width, y + 142, 0xFF111918);
        graphics.fill(x, y, x + width, y + 4, 0xFFC79A46);
        graphics.item(new ItemStack(Items.EMERALD), x + 10, y + 12);
        String progressLine = progressLine();
        text(graphics, font, trim(font, progressLine, width - 36),
                x + 32, y + 14, 0xFFE0B45C);
        double progress = progress();
        text(graphics, font, "关系：" + reputationTier(),
                x + 10, y + 37, 0xFFB6A57F);
        graphics.fill(x + 10, y + 54, x + width - 10, y + 62, 0xFF28332F);
        graphics.fill(x + 10, y + 54,
                x + 10 + (int) ((width - 20) * Math.min(1.0, progress / 100.0)),
                y + 62, rewarded()
                        ? 0xFF2F806D
                        : UiMotion.blend(0xFFC79A46, 0xFFF0D184,
                        UiMotion.pulse(1800L)));
        text(graphics, font, "20 · 熟客", x + 10, y + 72, 0xFF9C927B);
        text(graphics, font, "60 · 常客", x + 10, y + 86, 0xFF9C927B);
        text(graphics, font, "90 · 内圈客人", x + 10, y + 100, 0xFF9C927B);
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
        graphics.fill(x, y, x + width, y + 142, 0xFF111918);
        graphics.fill(x, y, x + width, y + 4, 0xFFC79A46);
        graphics.item(new ItemStack(Items.CHEST), x + 10, y + 12);
        text(graphics, font, "普通回收", x + 32, y + 14, 0xFFE0B45C);
        text(graphics, font, "关系：" + reputationTier(), x + 10, y + 40, 0xFFB6A57F);
        text(graphics, font, "低价折算团队余额", x + 10, y + 62, 0xFF9C927B);
        text(graphics, font, "高价值物资不计入这里", x + 10, y + 82, 0xFF9C927B);
        text(graphics, font, "关系等级会提高回收价", x + 10, y + 102, 0xFF9C927B);
    }

    private void drawShopInfo(
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int y,
            int width
    ) {
        graphics.fill(x, y, x + width, y + 142, 0xFF111918);
        graphics.fill(x, y, x + width, y + 4, 0xFFC79A46);
        graphics.item(new ItemStack(Items.CHEST), x + 10, y + 12);
        text(graphics, font, "商队库存", x + 32, y + 14, 0xFFE0B45C);
        text(graphics, font, "只出售前期基础补给", x + 10, y + 38, 0xFFB6A57F);
        text(graphics, font, "不卖工具、武器和机器", x + 10, y + 54, 0xFF9C927B);
        text(graphics, font, "左键选择，确认框调整数量", x + 10, y + 70, 0xFF9C927B);
        text(graphics, font, "商品每日有独立购买额度", x + 10, y + 86, 0xFF9C927B);
        text(graphics, font, "使用当前团队共享余额", x + 10, y + 102, 0xFF9C927B);
        text(graphics, font, "货物直接放入背包", x + 10, y + 122, 0xFF76BDA9);
    }

    private void drawStory(
            GuiGraphicsExtractor graphics,
            Font font,
            int mouseX,
            int mouseY
    ) {
        if (!storyOpen) {
            return;
        }
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xCC000000);
        int panelWidth = Math.min(470, imageWidth - 36);
        int panelHeight = 245;
        int panelX = leftPos + (imageWidth - panelWidth) / 2;
        int panelY = topPos + (imageHeight - panelHeight) / 2;
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xFF111716);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + 30, 0xFF071E1C);
        graphics.fill(panelX, panelY + 30, panelX + panelWidth, panelY + 32, 0xFFC79A46);

        drawVendorPortrait(graphics, panelX + 18, panelY + 48);
        text(graphics, font, "阿玖 · 黑市掮客", panelX + 90, panelY + 52, 0xFFE0B45C);
        text(graphics, font, "“夜雾散去之前，货和秘密都能换。”",
                panelX + 90, panelY + 68, 0xFFB6A57F);

        int textY = panelY + 98;
        for (String wrapped : wrap(font, storyText(), panelWidth - 112, 3)) {
            text(graphics, font, wrapped, panelX + 90, textY, 0xFFF1E8D4);
            textY += 14;
        }
        text(graphics, font, "选择行动", panelX + panelWidth - 64, panelY + 10,
                0xFF8CA49E);

        String[] choices = storyChoices();
        int buttonY = panelY + 145;
        for (int index = 0; index < choices.length; index++) {
            drawStoryAction(
                    graphics,
                    font,
                    choices[index],
                    panelX + 90,
                    buttonY + index * 24,
                    Math.min(190, panelWidth - 112),
                    mouseX,
                    mouseY
            );
        }
    }

    private void drawVendorPortrait(
            GuiGraphicsExtractor graphics,
            int x,
            int y
    ) {
        graphics.fill(x, y, x + 58, y + 92, 0xFF080D0C);
        graphics.fill(x + 10, y + 10, x + 48, y + 36, 0xFF0B2C28);
        graphics.fill(x + 15, y + 30, x + 43, y + 62, 0xFFB98D68);
        graphics.fill(x + 9, y + 27, x + 49, y + 34, 0xFF071E1C);
        graphics.fill(x + 9, y + 33, x + 49, y + 36, 0xFFC79A46);
        graphics.fill(x + 19, y + 42, x + 23, y + 45, 0xFFE7C15D);
        graphics.fill(x + 35, y + 42, x + 39, y + 45, 0xFFE7C15D);
        graphics.fill(x + 18, y + 58, x + 40, y + 66, 0xFF453126);
        graphics.fill(x + 5, y + 66, x + 53, y + 92, 0xFF0A1110);
        graphics.fill(x + 13, y + 71, x + 45, y + 74, 0xFFC79A46);
        text(graphics, minecraft.font, "910", x + 18, y + 78, 0xFFF2D991);
    }

    private void drawStoryAction(
            GuiGraphicsExtractor graphics,
            Font font,
            String label,
            int x,
            int y,
            int width,
            int mouseX,
            int mouseY
    ) {
        boolean hover = inside(mouseX, mouseY, x, y, width, 22);
        graphics.fill(x, y, x + width, y + 22,
                hover ? 0xFF9A6A2D : 0xFF5D4728);
        text(graphics, font, label,
                x + (width - font.width(label)) / 2,
                y + 7, 0xFFF6E7C2);
    }

    private void drawStoryButton(
            GuiGraphicsExtractor graphics,
            Font font,
            int mouseX,
            int mouseY
    ) {
        int x = leftPos + imageWidth - 118;
        int y = topPos + 5;
        boolean hover = inside(mouseX, mouseY, x, y, 52, 18);
        graphics.fill(x, y, x + 52, y + 18,
                hover ? 0xFF6A5127 : 0xFF3B3321);
        text(graphics, font, "返回答话", x + 4, y + 5, 0xFFF6E7C2);
    }

    private String storyText() {
        return switch (storyTopic) {
            case MARKET -> "“910 菜市街只在夜里开张。这里交易基础物资，价格每天浮动，"
                    + "但不会让工具、武器和机器混进市场。”";
            case REWARD -> rewarded()
                    ? "“你的终端凭证已经发过了。弄丢了就自己想办法，黑市不补发第二个。”"
                    : "“把货交到柜台上，贡献累计到一百。我会给你一张能打开市场的终端凭证。”";
            case IDENTITY -> "“阿玖只是夜里的名字。帽檐下面是谁不重要，"
                    + "重要的是我认得货、账和每一张脸。”";
            case ROOT -> rewarded()
                    ? "“凭证已经给你了。今晚还想问什么，或者只是来看行情？”"
                    : progress() > 0.0
                            ? "“你的货我已经记在账上了。接下来想继续交易，还是先打听菜市街？”"
                            : "夜雾压低雨棚。戴帽子的商人抬起头：“第一次来 910 黑市？"
                                    + "先说说，你想做什么。”";
        };
    }

    private String[] storyChoices() {
        if (storyTopic != StoryTopic.ROOT) {
            return new String[]{"继续询问", "开始交易", "结束交谈"};
        }
        return new String[]{
                "菜市街是什么？",
                "终端凭证怎么拿？",
                "你到底是什么人？",
                "开始交易"
        };
    }

    private void chooseStory(int index) {
        if (storyTopic == StoryTopic.ROOT) {
            switch (index) {
                case 0 -> storyTopic = StoryTopic.MARKET;
                case 1 -> storyTopic = StoryTopic.REWARD;
                case 2 -> storyTopic = StoryTopic.IDENTITY;
                default -> storyOpen = false;
            }
            return;
        }
        switch (index) {
            case 0 -> storyTopic = StoryTopic.ROOT;
            case 1 -> storyOpen = false;
            default -> onClose();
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
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xFF131A19);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + 26, 0xFF071E1C);
        graphics.fill(panelX, panelY + 26, panelX + panelWidth, panelY + 28, 0xFFC79A46);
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
                        : salvageMode ? " · 预计回收 " : " · 预计贡献 ")
                        + money(unit * quantity),
                panelX + 12, panelY + 50, 0xFFB6A57F);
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
        if (storyOpen) {
            return storyClicked(event);
        }
        if (confirmOpen) {
            return confirmationClicked(event);
        }
        int panelWidth = Math.max(120, Math.min(180, imageWidth / 3));
        int gridY = topPos + yOffset();
        if (contributionMode || salvageMode) {
            int cell = cellSize();
            int gridWidth = cell * 9;
            int gridX = leftPos + Math.max(10, (imageWidth - panelWidth - gridWidth) / 2);
            for (int slot = 0; slot < 36; slot++) {
                int column = slot % 9;
                int row = slot / 9;
                int slotX = gridX + column * cell;
                int slotY = gridY + row * cell;
                if (inside(event.x(), event.y(), slotX, slotY, cell - 2, cell - 2)) {
                    ItemStack stack = menu.getSlot(slot).getItem();
                    if (!stack.isEmpty() && !rewarded()
                            && !hasText(stack, "不作为贡献品")) {
                        selectedSlot = slot;
                        shopPurchase = false;
                        shopIndex = -1;
                        selectedStack = stack.copyWithCount(1);
                        maximum = stack.getCount();
                        quantity = 1;
                        confirmOpen = true;
                        minecraft.getConnection().sendCommand(
                                "910 townmarket vendor prepare " + slot
                        );
                    }
                    return true;
                }
            }
        }
        if (shopMode) {
            int shopCell = 42;
            int columns = 5;
            int shopWidth = columns * shopCell;
            int shopX = leftPos + Math.max(28,
                    (imageWidth - shopWidth - panelWidth - 24) / 2);
            for (int index = 0; index < VendorShop.size(); index++) {
                int column = index % columns;
                int row = index / columns;
                int slotX = shopX + column * shopCell;
                int slotY = gridY + row * shopCell;
                if (inside(event.x(), event.y(), slotX, slotY,
                        shopCell - 2, shopCell - 2)) {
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
        }
        if (inside(event.x(), event.y(), leftPos + imageWidth - 60,
                topPos + 5, 52, 18)) {
            onClose();
            return true;
        }
        if (inside(event.x(), event.y(), leftPos + imageWidth - 118,
                topPos + 5, 52, 18)) {
            minecraft.getConnection().sendCommand("910 townmarket vendor dialogue");
            return true;
        }
        return false;
    }

    private boolean storyClicked(MouseButtonEvent event) {
        int panelWidth = Math.min(470, imageWidth - 36);
        int panelHeight = 245;
        int panelX = leftPos + (imageWidth - panelWidth) / 2;
        int panelY = topPos + (imageHeight - panelHeight) / 2;
        int buttonY = panelY + 145;
        int width = Math.min(190, panelWidth - 112);
        for (int index = 0; index < storyChoices().length; index++) {
            if (inside(event.x(), event.y(), panelX + 90,
                    buttonY + index * 24, width, 22)) {
                chooseStory(index);
                return true;
            }
        }
        return true;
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
        if (storyOpen) {
            if (event.isEscape()) {
                storyOpen = false;
                storyTopic = StoryTopic.ROOT;
            } else if (event.isConfirmation()) {
                chooseStory(0);
            }
            return true;
        }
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
        return HEADER + 22;
    }

    private int cellSize() {
        int availableWidth = imageWidth - Math.max(120, Math.min(180, imageWidth / 3)) - 30;
        return Math.max(20, Math.min(40, Math.min(availableWidth / 9,
                (imageHeight - HEADER - FOOTER - 40) / 5)));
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
                hover ? 0xFF6A5127 : 0xFF3B3321);
        text(graphics, font, "关闭", x + 14, y + 5, 0xFFF6E7C2);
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
                hover ? 0xFF9A6A2D : 0xFF3B3321);
        text(graphics, font, label,
                x + (width - font.width(label)) / 2,
                y + (height - 8) / 2, 0xFFF6E7C2);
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

    private boolean inside(double x, double y, int rx, int ry, int rw, int rh) {
        return viewport().inside(x, y, rx, ry, rw, rh);
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, VIRTUAL_WIDTH, VIRTUAL_HEIGHT);
    }

    private static List<String> wrap(
            Font font,
            String text,
            int width,
            int maxLines
    ) {
        List<String> lines = new java.util.ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int index = 0; index < text.length(); index++) {
            current.append(text.charAt(index));
            if (font.width(current.toString()) >= width) {
                lines.add(current.toString());
                current.setLength(0);
                if (lines.size() >= maxLines) {
                    return lines;
                }
            }
        }
        if (!current.isEmpty() && lines.size() < maxLines) {
            lines.add(current.toString());
        }
        return lines;
    }
}
