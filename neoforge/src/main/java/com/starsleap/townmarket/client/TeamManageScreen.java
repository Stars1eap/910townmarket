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
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

public final class TeamManageScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int BASE_WIDTH = 430;
    private static final int BASE_HEIGHT = 240;
    private EditBox teamName;
    private EditBox playerName;

    public TeamManageScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(
                menu,
                inventory,
                title,
                fitWidth(BASE_WIDTH, 16),
                fitHeight(BASE_HEIGHT, 16)
        );
    }

    @Override
    protected void init() {
        super.init();
        teamName = new EditBox(minecraft.font, fieldX(), renameY(), fieldWidth(), 18,
                Component.literal("新团队名"));
        teamName.setHint(Component.literal("新的团队名称"));
        teamName.setMaxLength(16);
        addRenderableWidget(teamName);

        playerName = new EditBox(minecraft.font, fieldX(), inviteY(), fieldWidth(), 18,
                Component.literal("玩家名"));
        playerName.setHint(Component.literal("在线玩家名称"));
        playerName.setMaxLength(16);
        addRenderableWidget(playerName);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + 28, 0xFF176B63);
        graphics.fill(x, y + 28, x + imageWidth, y + imageHeight, 0xFFF5EDDE);
        graphics.fill(x + 12, y + 36, x + imageWidth - 12, y + 66, 0xFFFFFCF5);
        graphics.fill(fieldX() - 4, renameY() - 4,
                fieldX() + fieldWidth() + 4, renameY() + 22, 0xFFE7DDCA);
        graphics.fill(fieldX() - 4, inviteY() - 4,
                fieldX() + fieldWidth() + 4, inviteY() + 22, 0xFFE7DDCA);

        Font font = minecraft.font;
        text(graphics, font, "团队管理", x + 10, y + 8, 0xFFFFFFFF);
        ItemStack card = menu.getSlot(0).getItem();
        text(graphics, font, card.getHoverName().getString(), x + 20, y + 41, 0xFF245D54);
        List<Component> lore = lore(card);
        if (!lore.isEmpty()) {
            text(graphics, font, trim(font, lore.getFirst().getString(), imageWidth - 40),
                    x + 20, y + 53, 0xFF746858);
        }

        text(graphics, font, "修改团队名称", fieldX(), renameY() - 12, 0xFF514536);
        teamName.extractRenderState(graphics, mouseX, mouseY, partialTick);
        drawButton(graphics, font, actionX(), renameY(),
                actionWidth(), 20, "保存名称", mouseX, mouseY);

        text(graphics, font, "邀请在线玩家", fieldX(), inviteY() - 12, 0xFF514536);
        playerName.extractRenderState(graphics, mouseX, mouseY, partialTick);
        drawButton(graphics, font, actionX(), inviteY(),
                actionWidth(), 20, "发送邀请", mouseX, mouseY);

        int actionsY = actionsY();
        if (imageHeight >= 180 && actionsY + 20 <= y + imageHeight - 8) {
            int gap = 6;
            int buttonWidth = Math.max(48, (imageWidth - 24 - gap * 2) / 3);
            drawButton(graphics, font, x + 12, actionsY,
                    buttonWidth, 20, "成员列表", mouseX, mouseY);
            drawButton(graphics, font, x + 12 + buttonWidth + gap, actionsY,
                    buttonWidth, 20, "使用指南", mouseX, mouseY);
            drawButton(graphics, font, x + 12 + (buttonWidth + gap) * 2, actionsY,
                    buttonWidth, 20, "返回市场", mouseX, mouseY);
        }
        drawButton(graphics, font, x + imageWidth - 60, y + 5,
                52, 18, "关闭", mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (inside(event.x(), event.y(), fieldX() - 4, renameY() - 4,
                fieldWidth() + 8, 26)) {
            focus(teamName);
            return teamName.mouseClicked(event, doubleClick);
        }
        if (inside(event.x(), event.y(), fieldX() - 4, inviteY() - 4,
                fieldWidth() + 8, 26)) {
            focus(playerName);
            return playerName.mouseClicked(event, doubleClick);
        }
        if (inside(event.x(), event.y(), actionX(), renameY(), actionWidth(), 20)) {
            String value = teamName.getValue().trim();
            if (!value.isBlank()) {
                minecraft.getConnection().sendCommand("910 team rename " + value);
                minecraft.getConnection().sendCommand("910 townmarket team-manage");
            }
            return true;
        }
        if (inside(event.x(), event.y(), actionX(), inviteY(), actionWidth(), 20)) {
            String value = playerName.getValue().trim();
            if (!value.isBlank()) {
                minecraft.getConnection().sendCommand("910 team invite " + value);
                playerName.setValue("");
            }
            return true;
        }
        int actionsY = actionsY();
        if (imageHeight >= 180 && actionsY + 20 <= topPos + imageHeight - 8) {
            int gap = 6;
            int buttonWidth = Math.max(48, (imageWidth - 24 - gap * 2) / 3);
            if (inside(event.x(), event.y(), leftPos + 12, actionsY, buttonWidth, 20)) {
                minecraft.getConnection().sendCommand("910 team members");
                return true;
            }
            if (inside(event.x(), event.y(), leftPos + 12 + buttonWidth + gap,
                    actionsY, buttonWidth, 20)) {
                minecraft.getConnection().sendCommand("910 guide");
                return true;
            }
            if (inside(event.x(), event.y(), leftPos + 12 + (buttonWidth + gap) * 2,
                    actionsY, buttonWidth, 20)) {
                minecraft.getConnection().sendCommand("910 townmarket return-market");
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

    @Override
    public boolean keyPressed(KeyEvent event) {
        EditBox focused = focusedField();
        if (focused != null && focused.canConsumeInput()) {
            if (event.isEscape()) {
                focused.setFocused(false);
                return true;
            }
            if (event.isConfirmation()) {
                if (focused == teamName) {
                    String value = teamName.getValue().trim();
                    if (!value.isBlank()) {
                        minecraft.getConnection().sendCommand("910 team rename " + value);
                    }
                } else {
                    String value = playerName.getValue().trim();
                    if (!value.isBlank()) {
                        minecraft.getConnection().sendCommand("910 team invite " + value);
                    }
                }
                return true;
            }
            focused.keyPressed(event);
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
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return false;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        EditBox focused = focusedField();
        if (focused != null && focused.canConsumeInput()) {
            focused.charTyped(event);
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        EditBox focused = focusedField();
        if (focused != null && focused.canConsumeInput()) {
            focused.preeditUpdated(event);
            return true;
        }
        return super.preeditUpdated(event);
    }

    private void focus(EditBox field) {
        teamName.setFocused(field == teamName);
        playerName.setFocused(field == playerName);
    }

    private EditBox focusedField() {
        if (teamName != null && teamName.canConsumeInput()) {
            return teamName;
        }
        if (playerName != null && playerName.canConsumeInput()) {
            return playerName;
        }
        return null;
    }

    private static List<Component> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private static void drawButton(
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int y,
            int width,
            int height,
            String label,
            int mouseX,
            int mouseY
    ) {
        boolean hover = inside(mouseX, mouseY, x, y, width, height);
        graphics.fill(x, y, x + width, y + height, hover ? 0xFF2A8C80 : 0xFF176B63);
        String value = trim(font, label, width - 10);
        text(graphics, font, value,
                x + Math.max(4, (width - font.width(value)) / 2), y + 6, 0xFFFFFFFF);
    }

    private static String trim(Font font, String text, int width) {
        return font.plainSubstrByWidth(text, Math.max(8, width));
    }

    private int fieldX() {
        return leftPos + (imageWidth - formWidth()) / 2;
    }

    private int fieldWidth() {
        int formWidth = formWidth();
        return Math.max(64, formWidth - actionWidth() - 6);
    }

    private int actionX() {
        return fieldX() + fieldWidth() + 6;
    }

    private int actionWidth() {
        int formWidth = formWidth();
        return Math.max(56, Math.min(100, formWidth * 32 / 100));
    }

    private int formWidth() {
        return Math.max(132, Math.min(286, imageWidth - 24));
    }

    private int renameY() {
        if (imageHeight < 210) {
            return topPos + 68;
        }
        int formTop = topPos + 72;
        int space = Math.max(0, actionsY() - formTop - 60);
        return formTop + space / 3;
    }

    private int inviteY() {
        return renameY() + (imageHeight < 210 ? 32 : 54);
    }

    private int actionsY() {
        return topPos + imageHeight - 28;
    }

    private static int fitWidth(int preferred, int margin) {
        var window = Minecraft.getInstance().getWindow();
        return ResponsiveLayout.size(
                window.getGuiScaledWidth() - margin,
                preferred,
                560,
                78
        );
    }

    private static int fitHeight(int preferred, int margin) {
        var window = Minecraft.getInstance().getWindow();
        return ResponsiveLayout.size(
                window.getGuiScaledHeight() - margin,
                preferred,
                340,
                64
        );
    }

    private static void text(GuiGraphicsExtractor graphics, Font font, String value,
                             int x, int y, int color) {
        graphics.text(font, value, x, y, color, false);
    }

    private static boolean inside(double x, double y, int rx, int ry, int rw, int rh) {
        return x >= rx && x < rx + rw && y >= ry && y < ry + rh;
    }
}
