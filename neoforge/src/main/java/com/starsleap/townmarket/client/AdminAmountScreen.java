package com.starsleap.townmarket.client;

import com.starsleap.townmarket.AdminAmountPayload;
import com.starsleap.townmarket.MarketState;
import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Locale;

public final class AdminAmountScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int BASE_WIDTH = 380;
    private static final int BASE_HEIGHT = 205;
    private EditBox amountInput;

    public AdminAmountScreen(TownMarketMenu menu, Inventory inventory, Component title) {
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
        amountInput = new EditBox(
                minecraft.font,
                formX(),
                fieldY(),
                fieldWidth(),
                18,
                Component.literal("团队余额")
        );
        amountInput.setHint(Component.literal("输入金额，例如 1000000"));
        amountInput.setMaxLength(32);
        amountInput.setBordered(false);
        amountInput.setTextColor(0xFF2E3F39);
        amountInput.setTextShadow(false);
        amountInput.setCanLoseFocus(false);
        amountInput.setResponder(value -> amountInput.setTextColor(
                parseAmount(value) == null ? 0xFFB33A31 : 0xFF2E3F39
        ));
        addRenderableWidget(amountInput);
        amountInput.setFocused(true);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        UiViewport viewport = viewport();
        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        int virtualMouseX = (int) viewport.toVirtualX(mouseX);
        int virtualMouseY = (int) viewport.toVirtualY(mouseY);
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFFF5EDDE);
        graphics.fill(x, y, x + imageWidth, y + 30, 0xFF176B63);
        graphics.fill(x + 10, y + 40, x + imageWidth - 10, y + 72, 0xFFFFFCF5);
        graphics.fill(formX() - 5, fieldY() - 5,
                formX() + fieldWidth() + 5, fieldY() + 23, 0xFFD7CEBE);
        graphics.fill(formX() - 3, fieldY() - 3,
                formX() + fieldWidth() + 3, fieldY() + 21, 0xFFFFFEFA);

        Font font = minecraft.font;
        text(graphics, font, "管理员 · 团队余额", x + 12, y + 7, 0xFFFFFFFF);
        text(graphics, font,
                trim(font, isAdd() ? "在现有共享余额上增加输入值。" : "把共享余额直接设为输入值。",
                        imageWidth - 28),
                x + 14, y + 47, 0xFF4E5B50);
        text(graphics, font,
                trim(font, isAdd() ? "负数表示扣减；最大 1,000,000,000,000,000。" : "范围 0 ～ 1,000,000,000,000,000。",
                        imageWidth - 28),
                x + 14, y + 59, 0xFF8A7C68);
        text(graphics, font, "金额", formX(), fieldY() - 12, 0xFF7A6B53);
        amountInput.extractRenderState(graphics, virtualMouseX, virtualMouseY, partialTick);
        drawConfirmButton(graphics, font, virtualMouseX, virtualMouseY);
        text(graphics, font, "按 Enter 或点击确认",
                x + (imageWidth - font.width("按 Enter 或点击确认")) / 2,
                confirmY() + 27, 0xFF7D705B);
        drawCancelButton(graphics, font, virtualMouseX, virtualMouseY);
        drawCloseButton(graphics, font, virtualMouseX, virtualMouseY);
        graphics.pose().popMatrix();
    }

    private void drawConfirmButton(
            GuiGraphicsExtractor graphics,
            Font font,
            int mouseX,
            int mouseY
    ) {
        int x = confirmX();
        int y = confirmY();
        boolean hover = inside(mouseX, mouseY, x, y, 84, 18);
        graphics.fill(x, y, x + 84, y + 18, hover ? 0xFF2A8C80 : 0xFF176B63);
        text(graphics, font, isAdd() ? "确认增加" : "确认设置",
                x + 14, y + 5, 0xFFFFFFFF);
    }

    private void drawCancelButton(
            GuiGraphicsExtractor graphics,
            Font font,
            int mouseX,
            int mouseY
    ) {
        int x = leftPos + 12;
        int y = topPos + imageHeight - 28;
        boolean hover = inside(mouseX, mouseY, x, y, 70, 18);
        graphics.fill(x, y, x + 70, y + 18, hover ? 0xFFE4D6BF : 0xFFEDE2CB);
        text(graphics, font, "返回", x + 24, y + 5,
                hover ? 0xFF155A52 : 0xFF514536);
    }

    private void drawCloseButton(
            GuiGraphicsExtractor graphics,
            Font font,
            int mouseX,
            int mouseY
    ) {
        int x = leftPos + imageWidth - 60;
        int y = topPos + 5;
        boolean hover = inside(mouseX, mouseY, x, y, 56, 18);
        graphics.fill(x, y, x + 56, y + 18, hover ? 0xFFE4D6BF : 0xFFEDE2CB);
        text(graphics, font, "关闭", x + 18, y + 5,
                hover ? 0xFF155A52 : 0xFF514536);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = inverseX(event.x());
        double mouseY = inverseY(event.y());
        if (inside(mouseX, mouseY, confirmX(), confirmY(), 84, 18)) {
            submit();
            return true;
        }
        if (inside(mouseX, mouseY, leftPos + 12,
                topPos + imageHeight - 28, 70, 18)) {
            goBack();
            return true;
        }
        if (inside(mouseX, mouseY, leftPos + imageWidth - 60,
                topPos + 5, 56, 18)) {
            onClose();
            return true;
        }
        if (inside(mouseX, mouseY, formX() - 4, fieldY() - 4,
                fieldWidth() + 8, 26)) {
            amountInput.setFocused(true);
            return amountInput.mouseClicked(viewport().toVirtual(event), doubleClick);
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (amountInput != null && amountInput.canConsumeInput()) {
            if (event.isEscape()) {
                amountInput.setFocused(false);
                return true;
            }
            if (event.isConfirmation()) {
                submit();
                return true;
            }
            amountInput.keyPressed(event);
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
        if (amountInput != null && amountInput.canConsumeInput()) {
            amountInput.charTyped(event);
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        if (amountInput != null && amountInput.canConsumeInput()) {
            amountInput.preeditUpdated(event);
            return true;
        }
        return super.preeditUpdated(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return false;
    }

    private void submit() {
        Double amount = parseAmount(amountInput == null ? "" : amountInput.getValue());
        if (amount == null) {
            amountInput.setFocused(true);
            amountInput.setTextColor(0xFFB33A31);
            return;
        }
        ClientPacketDistributor.sendToServer(new AdminAmountPayload(
                menu.containerId,
                operation(),
                amount
        ));
    }

    private void goBack() {
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 45);
        }
    }

    private Double parseAmount(String value) {
        String normalized = value == null
                ? ""
                : value.trim().replace(",", "").replace("_", "");
        if (normalized.isBlank()) {
            return null;
        }
        try {
            double amount = Double.parseDouble(normalized);
            if (!Double.isFinite(amount)
                    || amount > MarketState.MAX_BALANCE
                    || (!isAdd() && amount < 0.0)
                    || (isAdd() && amount < -MarketState.MAX_BALANCE)) {
                return null;
            }
            return amount;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String operation() {
        String value = title.getString();
        int separator = value.lastIndexOf('|');
        return separator < 0
                ? "set"
                : value.substring(separator + 1).toLowerCase(Locale.ROOT);
    }

    private boolean isAdd() {
        return operation().equals("add");
    }

    private int formX() {
        return leftPos + Math.max(18, (imageWidth - 280) / 2);
    }

    private int fieldY() {
        return topPos + Math.min(110, Math.max(82, imageHeight - 82));
    }

    private int fieldWidth() {
        return Math.max(120, Math.min(280, imageWidth - 36));
    }

    private int confirmX() {
        return leftPos + (imageWidth - 84) / 2;
    }

    private int confirmY() {
        return fieldY() + 29;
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

    private static String trim(Font font, String text, int width) {
        return font.plainSubstrByWidth(text, Math.max(8, width));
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

    private static boolean inside(double x, double y, int rx, int ry, int rw, int rh) {
        return x >= rx && x < rx + rw && y >= ry && y < ry + rh;
    }
}
