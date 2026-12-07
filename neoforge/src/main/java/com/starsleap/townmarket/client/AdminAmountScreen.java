package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.starsleap.townmarket.AdminAmountPayload;
import com.starsleap.townmarket.MarketState;
import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Locale;

public final class AdminAmountScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int WIDTH = 380;
    private static final int HEIGHT = 186;
    private static final int HEADER_HEIGHT = 40;
    private static final int INSET = 16;
    private static final int CONTENT_WIDTH = WIDTH - INSET * 2;
    private static final int FIELD_X = INSET + 8;
    private static final int FIELD_Y = 95;
    private static final int FIELD_WIDTH = WIDTH - FIELD_X * 2;
    private static final int FIELD_HEIGHT = 27;
    private static final int CLOSE_WIDTH = 52;
    private static final int CLOSE_X = WIDTH - INSET - CLOSE_WIDTH;
    private static final int CLOSE_Y = 9;
    private static final int BUTTON_HEIGHT = 22;
    private static final int RETURN_WIDTH = 68;
    private static final int SUBMIT_WIDTH = 104;
    private static final int SUBMIT_X = WIDTH - INSET - SUBMIT_WIDTH;
    private static final int FOOTER_Y = 153;
    private static final int ERROR_INK = 0xFF962F36;
    private static final int ERROR_PAPER = 0xFFFFEEE7;
    private static final String LIMIT = String.format(Locale.ROOT, "%,.0f", MarketState.MAX_BALANCE);

    private final long openedAt = System.currentTimeMillis();
    private EditBox amountInput;
    private boolean invalidAmount;

    public AdminAmountScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        boolean firstOpen = amountInput == null;
        if (firstOpen) {
            amountInput = new EditBox(font, Component.literal("团队余额金额"));
            amountInput.setHint(Component.literal(isAdd() ? "例如 -100,000" : "例如 1,000,000")
                    .withColor(TownUi.MUTED_INK));
            amountInput.setMaxLength(32);
            amountInput.setBordered(false);
            amountInput.setTextColor(TownUi.INK);
            amountInput.setTextShadow(false);
            amountInput.setResponder(value -> invalidAmount = false);
        }
        UiViewport viewport = viewport();
        float scale = viewport.scale();
        int x = (int) Math.ceil(viewport.originX() + (FIELD_X + 5) * scale);
        int right = (int) Math.floor(viewport.originX() + (FIELD_X + FIELD_WIDTH - 5) * scale);
        int y = Math.round(viewport.originY() + (FIELD_Y + FIELD_HEIGHT / 2.0F) * scale - font.lineHeight / 2.0F);
        int cursor = amountInput.getCursorPosition();
        amountInput.setRectangle(Math.max(1, right - x), font.lineHeight, x, y);
        amountInput.setCursorPosition(0);
        amountInput.setCursorPosition(cursor);
        setDragging(false);
        addRenderableWidget(amountInput);
        if (firstOpen) {
            setFocused(amountInput);
        }
    }

    @Override
    protected void repositionElements() {
        boolean restoreFocus = amountInput != null && amountInput.isFocused();
        super.repositionElements();
        if (restoreFocus) {
            setFocused(amountInput);
        }
    }

    @Override
    protected void setInitialFocus() {
        // The form sets its initial focus in init and restores it when resized.
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiViewport viewport = viewport();
        boolean add = isAdd();
        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        TownUi.frame(graphics, 0, 0, WIDTH, HEIGHT, HEADER_HEIGHT, false, openedAt);
        TownUi.seal(graphics, INSET, 6, 27);
        graphics.text(font, add ? "调整团队余额" : "设置团队余额", 50, 15, TownUi.TEXT, false);
        TownUi.button(graphics, font, "关闭", CLOSE_X, CLOSE_Y, CLOSE_WIDTH, BUTTON_HEIGHT,
                viewport.inside(mouseX, mouseY, CLOSE_X, CLOSE_Y, CLOSE_WIDTH, BUTTON_HEIGHT), false, true);

        TownUi.card(graphics, INSET, 50, CONTENT_WIDTH, 97, TownUi.PAPER_SHADE, TownUi.PAPER_LINE);
        String description = add ? "在当前共享余额上增减指定金额。" : "将当前共享余额设为指定金额。";
        graphics.text(font, description, FIELD_X, 60, TownUi.INK, false);
        TownUi.section(graphics, font, add ? "调整金额" : "新余额", FIELD_X, 80, FIELD_WIDTH);
        int border = invalidAmount ? ERROR_INK : amountInput.isFocused() ? TownUi.COPPER : TownUi.PAPER_LINE;
        TownUi.card(graphics, FIELD_X, FIELD_Y, FIELD_WIDTH, FIELD_HEIGHT,
                invalidAmount ? ERROR_PAPER : TownUi.PAPER_LIGHT, border);
        String range = add ? "可填负数扣减余额，绝对值上限 " + LIMIT : "可输入 0 至 " + LIMIT;
        graphics.text(font, invalidAmount ? "金额无效。" + range : range, FIELD_X, 130,
                invalidAmount ? ERROR_INK : TownUi.MUTED_INK, false);
        TownUi.button(graphics, font, "返回", INSET, FOOTER_Y, RETURN_WIDTH, BUTTON_HEIGHT,
                viewport.inside(mouseX, mouseY, INSET, FOOTER_Y, RETURN_WIDTH, BUTTON_HEIGHT), false, true);
        TownUi.button(graphics, font, "确认", SUBMIT_X, FOOTER_Y, SUBMIT_WIDTH, BUTTON_HEIGHT,
                viewport.inside(mouseX, mouseY, SUBMIT_X, FOOTER_Y, SUBMIT_WIDTH, BUTTON_HEIGHT),
                parseAmount(amountInput.getValue()) != null, true);
        graphics.pose().popMatrix();

        if (viewport.inside(mouseX, mouseY, FIELD_X, FIELD_Y, FIELD_WIDTH, FIELD_HEIGHT)) {
            graphics.requestCursor(CursorTypes.IBEAM);
        }
        amountInput.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        UiViewport viewport = viewport();
        if (viewport.inside(event.x(), event.y(), CLOSE_X, CLOSE_Y, CLOSE_WIDTH, BUTTON_HEIGHT)) {
            onClose();
            return true;
        }
        if (viewport.inside(event.x(), event.y(), INSET, FOOTER_Y, RETURN_WIDTH, BUTTON_HEIGHT)) {
            if (minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 45);
            }
            return true;
        }
        if (viewport.inside(event.x(), event.y(), SUBMIT_X, FOOTER_Y, SUBMIT_WIDTH, BUTTON_HEIGHT)) {
            submit();
            return true;
        }
        if (viewport.inside(event.x(), event.y(), FIELD_X, FIELD_Y, FIELD_WIDTH, FIELD_HEIGHT)) {
            setFocused(amountInput);
            amountInput.onClick(event, doubleClick);
            setDragging(true);
            return true;
        }
        setFocused(null);
        setDragging(false);
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            if (amountInput.isFocused()) {
                setFocused(null);
                setDragging(false);
            } else {
                onClose();
            }
            return true;
        }
        if (event.isConfirmation()) {
            submit();
            return true;
        }
        if (amountInput.canConsumeInput()) {
            amountInput.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return isDragging() && getFocused() == amountInput && amountInput.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (isDragging() && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            setDragging(false);
            return amountInput.mouseReleased(event);
        }
        return false;
    }

    private void submit() {
        Double amount = parseAmount(amountInput.getValue());
        if (amount == null) {
            invalidAmount = true;
            setFocused(amountInput);
            return;
        }
        ClientPacketDistributor.sendToServer(new AdminAmountPayload(menu.containerId, operation(), amount));
    }

    private Double parseAmount(String value) {
        String normalized = value.strip().replace(",", "").replace("_", "");
        if (normalized.isEmpty()) {
            return null;
        }
        try {
            double amount = Double.parseDouble(normalized);
            double minimum = isAdd() ? -MarketState.MAX_BALANCE : 0.0;
            return Double.isFinite(amount) && amount >= minimum && amount <= MarketState.MAX_BALANCE ? amount : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String operation() {
        String value = title.getString();
        int separator = value.lastIndexOf('|');
        return separator < 0 ? "set" : value.substring(separator + 1).toLowerCase(Locale.ROOT);
    }

    private boolean isAdd() {
        return operation().equals("add");
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, WIDTH, HEIGHT);
    }
}
