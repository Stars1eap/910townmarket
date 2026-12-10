package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.starsleap.townmarket.TownMarketMenu;
import com.starsleap.townmarket.GateTeamPayload;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.regex.Pattern;

public final class TeamSetupScreen extends AbstractContainerScreen<TownMarketMenu> {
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
    private static final int SUBMIT_WIDTH = 104;
    private static final int SUBMIT_X = WIDTH - INSET - SUBMIT_WIDTH;
    private static final int FOOTER_Y = 153;
    private static final int ERROR_INK = 0xFF962F36;
    private static final int ERROR_PAPER = 0xFFFFEEE7;
    private static final Pattern TEAM_NAME = Pattern.compile("[\\p{L}\\p{N}_-]{2,16}");

    private final long openedAt = System.currentTimeMillis();
    private EditBox teamName;
    private final boolean atGate;
    private final String existingTeam;
    private boolean invalidName;

    public TeamSetupScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        String prefix = "910菜市场 · 欢迎|gate|";
        atGate = title.getString().startsWith(prefix);
        existingTeam = atGate ? title.getString().substring(prefix.length()) : "";
    }

    @Override
    protected void init() {
        super.init();
        boolean firstOpen = teamName == null;
        if (firstOpen) {
            teamName = new EditBox(font, Component.literal("团队名称"));
            teamName.setHint(Component.literal("输入团队名称").withColor(TownUi.MUTED_INK));
            teamName.setMaxLength(32);
            if (!existingTeam.isEmpty()) {
                teamName.setValue(existingTeam);
                teamName.setEditable(false);
            }
            teamName.setBordered(false);
            teamName.setTextColor(TownUi.INK);
            teamName.setTextShadow(false);
            teamName.setResponder(value -> invalidName = false);
        }
        UiViewport viewport = viewport();
        float scale = viewport.scale();
        int x = (int) Math.ceil(viewport.originX() + (FIELD_X + 5) * scale);
        int right = (int) Math.floor(viewport.originX() + (FIELD_X + FIELD_WIDTH - 5) * scale);
        int y = Math.round(viewport.originY() + (FIELD_Y + FIELD_HEIGHT / 2.0F) * scale - font.lineHeight / 2.0F);
        int cursor = teamName.getCursorPosition();
        teamName.setRectangle(Math.max(1, right - x), font.lineHeight, x, y);
        teamName.setCursorPosition(0);
        teamName.setCursorPosition(cursor);
        setDragging(false);
        addRenderableWidget(teamName);
        if (firstOpen) {
            setFocused(teamName);
        }
    }

    @Override
    protected void repositionElements() {
        boolean restoreFocus = teamName != null && teamName.isFocused();
        super.repositionElements();
        if (restoreFocus) {
            setFocused(teamName);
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
        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        TownUi.frame(graphics, 0, 0, WIDTH, HEIGHT, HEADER_HEIGHT, false, openedAt);
        TownUi.seal(graphics, INSET, 6, 27);
        graphics.text(font, atGate ? "城门登记 · 团队名册" : "创建团队", 50, 15, TownUi.TEXT, false);
        TownUi.button(graphics, font, "关闭", CLOSE_X, CLOSE_Y, CLOSE_WIDTH, BUTTON_HEIGHT,
                viewport.inside(mouseX, mouseY, CLOSE_X, CLOSE_Y, CLOSE_WIDTH, BUTTON_HEIGHT), false, true);

        TownUi.card(graphics, INSET, 50, CONTENT_WIDTH, 97, TownUi.PAPER_SHADE, TownUi.PAPER_LINE);
        graphics.text(font, atGate ? (existingTeam.isEmpty() ? "门卫：你的团队叫什么？填完名字，我就放行。"
                : "门卫：这支队伍在名册上，确认归队就放行。") : "团队成员共享余额和阶段进度。", FIELD_X, 60, TownUi.INK, false);
        TownUi.section(graphics, font, "团队名称", FIELD_X, 80, FIELD_WIDTH);
        int border = invalidName ? ERROR_INK : teamName.isFocused() ? TownUi.COPPER : TownUi.PAPER_LINE;
        TownUi.card(graphics, FIELD_X, FIELD_Y, FIELD_WIDTH, FIELD_HEIGHT,
                invalidName ? ERROR_PAPER : TownUi.PAPER_LIGHT, border);
        String rules = existingTeam.isEmpty() ? "2–16 个字母、汉字、数字、下划线或短横线" : "沿用已有团队，不创建新队伍";
        graphics.text(font, invalidName ? "请输入 " + rules : rules, FIELD_X, 130,
                invalidName ? ERROR_INK : TownUi.MUTED_INK, false);
        TownUi.button(graphics, font, atGate ? "登记入城" : "创建团队", SUBMIT_X, FOOTER_Y, SUBMIT_WIDTH, BUTTON_HEIGHT,
                viewport.inside(mouseX, mouseY, SUBMIT_X, FOOTER_Y, SUBMIT_WIDTH, BUTTON_HEIGHT),
                !existingTeam.isEmpty() || validName(teamName.getValue().strip()), true);
        graphics.pose().popMatrix();

        if (viewport.inside(mouseX, mouseY, FIELD_X, FIELD_Y, FIELD_WIDTH, FIELD_HEIGHT)) {
            graphics.requestCursor(CursorTypes.IBEAM);
        }
        teamName.extractRenderState(graphics, mouseX, mouseY, partialTick);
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
        if (viewport.inside(event.x(), event.y(), SUBMIT_X, FOOTER_Y, SUBMIT_WIDTH, BUTTON_HEIGHT)) {
            submit();
            return true;
        }
        if (viewport.inside(event.x(), event.y(), FIELD_X, FIELD_Y, FIELD_WIDTH, FIELD_HEIGHT)) {
            setFocused(teamName);
            teamName.onClick(event, doubleClick);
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
            if (teamName.isFocused()) {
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
        if (isDragging() && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            setDragging(false);
            return teamName.mouseReleased(event);
        }
        return false;
    }

    private void submit() {
        String name = teamName.getValue().strip();
        if (existingTeam.isEmpty() && !validName(name)) {
            invalidName = true;
            setFocused(teamName);
        } else if (minecraft.getConnection() != null) {
            ClientPacketDistributor.sendToServer(new GateTeamPayload(menu.containerId, existingTeam.isEmpty() ? name : ""));
        }
    }

    private static boolean validName(String value) {
        return TEAM_NAME.matcher(value).matches();
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, WIDTH, HEIGHT);
    }
}
