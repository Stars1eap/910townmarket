package com.starsleap.townmarket.client;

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

public final class TeamSetupScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int BASE_WIDTH = 340;
    private static final int BASE_HEIGHT = 180;
    private EditBox teamName;

    public TeamSetupScreen(TownMarketMenu menu, Inventory inventory, Component title) {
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
        teamName = new EditBox(
                minecraft.font,
                formX(),
                fieldY(),
                fieldWidth(),
                18,
                Component.literal("团队名称")
        );
        teamName.setHint(Component.literal("输入团队名称"));
        teamName.setMaxLength(16);
        teamName.setBordered(false);
        teamName.setTextColor(0xFF2E3F39);
        teamName.setTextShadow(false);
        teamName.setCanLoseFocus(false);
        addRenderableWidget(teamName);
        teamName.setFocused(true);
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
        text(graphics, font, "欢迎使用 910 菜市场", x + 12, y + 7, 0xFFFFFFFF);
        text(graphics, font,
                trim(font, "团队名会用于共享余额、阶段和玩家身份。", imageWidth - 28),
                x + 14, y + 47, 0xFF4E5B50);
        text(graphics, font,
                trim(font, "创建后你将自动成为创始人。", imageWidth - 28),
                x + 14, y + 59, 0xFF8A7C68);
        text(graphics, font, "团队名称", formX(), fieldY() - 12, 0xFF7A6B53);
        teamName.extractRenderState(graphics, virtualMouseX, virtualMouseY, partialTick);
        drawCreateButton(graphics, font, virtualMouseX, virtualMouseY);
        if (createY() + 42 <= y + imageHeight) {
            text(graphics, font, "按 Enter 或点击创建",
                    x + (imageWidth - font.width("按 Enter 或点击创建")) / 2,
                    createY() + 27, 0xFF7D705B);
        }
        drawCloseButton(graphics, font, virtualMouseX, virtualMouseY);
        graphics.pose().popMatrix();
    }

    private void drawCreateButton(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {
        int x = createX();
        int y = createY();
        boolean hover = inside(mouseX, mouseY, x, y, 66, 18);
        graphics.fill(x, y, x + 66, y + 18, hover ? 0xFF2A8C80 : 0xFF176B63);
        text(graphics, font, "创建团队", x + 12, y + 5, 0xFFFFFFFF);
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
        int createX = createX();
        int createY = createY();
        if (inside(mouseX, mouseY, createX, createY, 66, 18)) {
            submit();
            return true;
        }
        if (inside(mouseX, mouseY, leftPos + imageWidth - 60,
                topPos + 5, 56, 18)) {
            onClose();
            return true;
        }
        if (inside(mouseX, mouseY, formX() - 4, fieldY() - 4,
                fieldWidth() + 8, 26)) {
            teamName.setFocused(true);
            return teamName.mouseClicked(viewport().toVirtual(event), doubleClick);
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (teamName != null && teamName.canConsumeInput()) {
            if (event.isEscape()) {
                teamName.setFocused(false);
                return true;
            }
            if (event.isConfirmation()) {
                submit();
                return true;
            }
            teamName.keyPressed(event);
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
        if (teamName != null && teamName.canConsumeInput()) {
            teamName.charTyped(event);
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(PreeditEvent event) {
        if (teamName != null && teamName.canConsumeInput()) {
            teamName.preeditUpdated(event);
            return true;
        }
        return super.preeditUpdated(event);
    }

    private void submit() {
        String name = teamName.getValue().trim();
        if (name.isBlank()) {
            teamName.setFocused(true);
            return;
        }
        minecraft.getConnection().sendCommand("910 team create " + name);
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

    private int formX() {
        return leftPos + Math.max(18, (imageWidth - 260) / 2);
    }

    private int fieldY() {
        return topPos + Math.min(92, Math.max(72, imageHeight - 74));
    }

    private int fieldWidth() {
        return Math.max(112, Math.min(260, imageWidth - 36));
    }

    private int createX() {
        return leftPos + (imageWidth - 66) / 2;
    }

    private int createY() {
        return fieldY() + 27;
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
