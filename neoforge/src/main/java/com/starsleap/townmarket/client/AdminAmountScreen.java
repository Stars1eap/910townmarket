package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.starsleap.townmarket.AdminAmountPayload;
import com.starsleap.townmarket.MarketState;
import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.Font;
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
    private static final int WIDTH = 386;
    private static final int HEIGHT = 192;
    private static final int FIELD_X = 16;
    private static final int FIELD_Y = 99;
    private static final int FIELD_WIDTH = WIDTH - FIELD_X * 2;
    private static final int TEXT = 0xFFF0E5CB;
    private static final int MUTED = 0xFFAEBCAD;
    private static final int GOLD = 0xFFD6B573;

    private EditBox amountInput;
    private long openedAt;
    private boolean invalidAmount;

    public AdminAmountScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        boolean firstOpen = amountInput == null;
        boolean restoreFocus = firstOpen || amountInput.isFocused();
        String draft = firstOpen ? "" : amountInput.getValue();
        if (openedAt == 0L) {
            openedAt = System.currentTimeMillis();
        }
        UiViewport viewport = viewport();
        int x = (int) Math.ceil(viewport.originX() + (FIELD_X + 5) * viewport.scale());
        int right = (int) Math.floor(viewport.originX() + (FIELD_X + FIELD_WIDTH - 5) * viewport.scale());
        int y = Math.round(viewport.originY() + (FIELD_Y + 11) * viewport.scale() - minecraft.font.lineHeight / 2.0F);
        amountInput = addRenderableWidget(new EditBox(minecraft.font, x, y, Math.max(1, right - x),
                Math.max(9, Math.round(18 * viewport.scale())), Component.literal("团队余额金额")));
        amountInput.setHint(Component.literal("例如 1,000,000"));
        amountInput.setMaxLength(32);
        amountInput.setBordered(false);
        amountInput.setTextColor(TEXT);
        amountInput.setTextShadow(false);
        amountInput.setValue(draft);
        amountInput.setResponder(value -> invalidAmount = false);
        if (restoreFocus) {
            setFocused(amountInput);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiViewport viewport = viewport();
        float reveal = UiMotion.fadeIn(openedAt, 200L);
        Font font = minecraft.font;
        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        graphics.fill(-3, 2, WIDTH + 3, HEIGHT + 5, UiMotion.alpha(0xFF07120F, reveal * 0.6F));
        graphics.fill(0, 0, WIDTH, HEIGHT, UiMotion.alpha(0xFF192723, reveal));
        graphics.fillGradient(0, 0, WIDTH, 37, 0xFF12342B, 0xFF142820);
        UiMotion.headerGlint(graphics, 0, 36, WIDTH, openedAt);
        graphics.fill(0, 37, Math.round(WIDTH * reveal), 38, GOLD);
        graphics.text(font, isAdd() ? "调整团队余额" : "设置团队余额", 16, 14, TEXT, false);
        button(graphics, font, 318, 8, 52, "关闭", false, true,
                viewport.inside(mouseX, mouseY, 318, 8, 52, 22));

        String description = isAdd() ? "在当前共享余额上增减指定金额。" : "将当前共享余额设为指定金额。";
        graphics.text(font, description, 16, 53, TEXT, false);
        graphics.text(font, isAdd() ? "调整金额" : "新余额", 16, 84, MUTED, false);
        int border = invalidAmount ? 0xFFE29C89 : amountInput.isFocused() ? GOLD : 0xFF4A6357;
        graphics.fill(FIELD_X - 1, FIELD_Y - 1, FIELD_X + FIELD_WIDTH + 1, FIELD_Y + 23, border);
        graphics.fill(FIELD_X, FIELD_Y, FIELD_X + FIELD_WIDTH, FIELD_Y + 22, 0xFF13211C);
        String range = isAdd() ? "可填负数扣减余额，绝对值上限 1,000,000,000,000,000"
                : "可输入 0 至 1,000,000,000,000,000";
        graphics.text(font, range, 16, 131, invalidAmount ? 0xFFF2AA99 : MUTED, false);
        button(graphics, font, 16, 157, 66, "返回", false, true,
                viewport.inside(mouseX, mouseY, 16, 157, 66, 22));
        button(graphics, font, 266, 157, 104, isAdd() ? "确认调整" : "确认设置", true,
                parseAmount(amountInput.getValue()) != null, viewport.inside(mouseX, mouseY, 266, 157, 104, 22));
        graphics.pose().popMatrix();
        amountInput.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private static void button(GuiGraphicsExtractor graphics, Font font, int x, int y, int width,
                               String label, boolean primary, boolean enabled, boolean hover) {
        int background = !enabled ? 0xFF314036 : primary ? (hover ? 0xFFEDCC87 : GOLD) : (hover ? 0xFF466254 : 0xFF31463A);
        int foreground = enabled ? (primary ? 0xFF1E2920 : TEXT) : MUTED;
        graphics.fill(x, y, x + width, y + 22, background);
        graphics.text(font, label, x + (width - font.width(label)) / 2, y + 6, foreground, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        UiViewport viewport = viewport();
        if (viewport.inside(event.x(), event.y(), 318, 8, 52, 22)) {
            onClose();
            return true;
        }
        if (viewport.inside(event.x(), event.y(), 16, 157, 66, 22)) {
            if (minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 45);
            }
            return true;
        }
        if (viewport.inside(event.x(), event.y(), 266, 157, 104, 22)) {
            submit();
            return true;
        }
        if (viewport.inside(event.x(), event.y(), FIELD_X, FIELD_Y, FIELD_WIDTH, 22)) {
            setFocused(amountInput);
            setDragging(amountInput.mouseClicked(event, doubleClick));
            return true;
        }
        setFocused(null);
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            if (amountInput.isFocused()) {
                setFocused(null);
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
        if (isDragging()) {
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
