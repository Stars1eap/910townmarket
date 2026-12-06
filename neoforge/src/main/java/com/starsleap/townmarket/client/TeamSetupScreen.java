package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.regex.Pattern;

public final class TeamSetupScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int WIDTH = 362;
    private static final int HEIGHT = 174;
    private static final int FIELD_X = 16;
    private static final int FIELD_Y = 92;
    private static final int FIELD_WIDTH = WIDTH - FIELD_X * 2;
    private static final int TEXT = 0xFFF0E5CB;
    private static final int MUTED = 0xFFAEBCAD;
    private static final int GOLD = 0xFFD6B573;
    private static final Pattern TEAM_NAME = Pattern.compile("[\\p{L}\\p{N}_-]{2,16}");

    private EditBox teamName;
    private long openedAt;
    private boolean invalidName;

    public TeamSetupScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        boolean firstOpen = teamName == null;
        boolean restoreFocus = firstOpen || teamName.isFocused();
        String draft = firstOpen ? "" : teamName.getValue();
        if (openedAt == 0L) {
            openedAt = System.currentTimeMillis();
        }
        UiViewport viewport = viewport();
        int x = (int) Math.ceil(viewport.originX() + (FIELD_X + 5) * viewport.scale());
        int right = (int) Math.floor(viewport.originX() + (FIELD_X + FIELD_WIDTH - 5) * viewport.scale());
        int y = Math.round(viewport.originY() + (FIELD_Y + 11) * viewport.scale() - minecraft.font.lineHeight / 2.0F);
        teamName = addRenderableWidget(new EditBox(minecraft.font, x, y, Math.max(1, right - x),
                Math.max(9, Math.round(18 * viewport.scale())), Component.literal("团队名称")));
        teamName.setHint(Component.literal("输入团队名称"));
        teamName.setMaxLength(16);
        teamName.setBordered(false);
        teamName.setTextColor(TEXT);
        teamName.setTextShadow(false);
        teamName.setValue(draft);
        teamName.setResponder(value -> invalidName = false);
        if (restoreFocus) {
            setFocused(teamName);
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
        graphics.text(font, "创建团队", 16, 14, TEXT, false);
        boolean closeHover = viewport.inside(mouseX, mouseY, 294, 8, 52, 21);
        graphics.fill(294, 8, 346, 29, closeHover ? 0xFF466254 : 0xFF31463A);
        centered(graphics, font, "关闭", 320, 14, TEXT);

        graphics.text(font, "团队成员共享余额和阶段进度。你将成为创始人。", 16, 52, TEXT, false);
        graphics.text(font, "团队名称", FIELD_X, 76, MUTED, false);
        int border = invalidName ? 0xFFE29C89 : teamName.isFocused() ? GOLD : 0xFF4A6357;
        graphics.fill(FIELD_X - 1, FIELD_Y - 1, FIELD_X + FIELD_WIDTH + 1, FIELD_Y + 23, border);
        graphics.fill(FIELD_X, FIELD_Y, FIELD_X + FIELD_WIDTH, FIELD_Y + 22, 0xFF13211C);
        graphics.text(font, "2–16 个字母、汉字、数字、下划线或短横线", 16, 123,
                invalidName ? 0xFFF2AA99 : MUTED, false);
        boolean ready = validName(teamName.getValue().strip());
        boolean createHover = viewport.inside(mouseX, mouseY, 242, 140, 104, 22);
        graphics.fill(242, 140, 346, 162, ready ? (createHover ? 0xFFEDCC87 : GOLD) : 0xFF314036);
        centered(graphics, font, "创建团队", 294, 146, ready ? 0xFF1E2920 : MUTED);
        graphics.pose().popMatrix();
        teamName.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        UiViewport viewport = viewport();
        if (viewport.inside(event.x(), event.y(), 294, 8, 52, 21)) {
            onClose();
            return true;
        }
        if (viewport.inside(event.x(), event.y(), 242, 140, 104, 22)) {
            submit();
            return true;
        }
        if (viewport.inside(event.x(), event.y(), FIELD_X, FIELD_Y, FIELD_WIDTH, 22)) {
            setFocused(teamName);
            setDragging(teamName.mouseClicked(event, doubleClick));
            return true;
        }
        setFocused(null);
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            if (teamName.isFocused()) {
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
        if (teamName.canConsumeInput()) {
            teamName.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return isDragging() && getFocused() == teamName && teamName.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (isDragging()) {
            setDragging(false);
            return teamName.mouseReleased(event);
        }
        return false;
    }

    private void submit() {
        String name = teamName.getValue().strip();
        if (!validName(name)) {
            invalidName = true;
            setFocused(teamName);
        } else if (minecraft.getConnection() != null) {
            minecraft.getConnection().sendCommand("910 team create " + name);
        }
    }

    private static boolean validName(String value) {
        return TEAM_NAME.matcher(value).matches();
    }

    private static void centered(GuiGraphicsExtractor graphics, Font font, String label, int x, int y, int color) {
        graphics.text(font, label, x - font.width(label) / 2, y, color, false);
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, WIDTH, HEIGHT);
    }
}
