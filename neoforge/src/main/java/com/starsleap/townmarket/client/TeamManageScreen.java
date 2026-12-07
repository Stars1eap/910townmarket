package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.stream.IntStream;

public final class TeamManageScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int BASE_WIDTH = 580;
    private static final int BASE_HEIGHT = 336;
    private static final int HEADER_HEIGHT = 40;
    private static final int LEFT = 12;
    private static final int RIGHT = 294;
    private static final int CONTENT_WIDTH = BASE_WIDTH - LEFT * 2;
    private static final int CLOSE_WIDTH = 52;
    private static final int CLOSE_X = BASE_WIDTH - LEFT - CLOSE_WIDTH;
    private static final int CLOSE_Y = 9;
    private static final int CLOSE_HEIGHT = 22;
    private static final int SUMMARY_Y = 49;
    private static final int SUMMARY_HEIGHT = 42;
    private static final int FIELD_X = 132;
    private static final int FIELD_Y = 97;
    private static final int FIELD_WIDTH = 340;
    private static final int FIELD_HEIGHT = 30;
    private static final int SAVE_X = FIELD_X + FIELD_WIDTH + 8;
    private static final int SAVE_WIDTH = BASE_WIDTH - LEFT - SAVE_X;
    private static final int PANEL_WIDTH = 274;
    private static final int LIST_TOP = 132;
    private static final int LIST_BOTTOM = 294;
    private static final int PAGE_Y = LIST_TOP + 4;
    private static final int PAGE_WIDTH = 18;
    private static final int PAGE_HEIGHT = 15;
    private static final int PREVIOUS_X = 228;
    private static final int NEXT_X = 249;
    private static final int ROW_INSET = 4;
    private static final int ROW_WIDTH = PANEL_WIDTH - ROW_INSET * 2;
    private static final int ROW_TOP = 156;
    private static final int ROW_HEIGHT = 21;
    private static final int ROW_CARD_HEIGHT = ROW_HEIGHT - 2;
    private static final int VISIBLE_ROWS = 6;
    private static final int FOOTER_Y = 302;
    private static final int FOOTER_WIDTH = 133;
    private static final int FOOTER_HEIGHT = 23;
    private static final int FOOTER_GAP = 8;
    private static final int CONFIRM_WIDTH = 320;
    private static final int CONFIRM_HEIGHT = 122;
    private static final int CONFIRM_X = (BASE_WIDTH - CONFIRM_WIDTH) / 2;
    private static final int CONFIRM_Y = (BASE_HEIGHT - CONFIRM_HEIGHT) / 2;
    private static final int CONFIRM_BUTTON_Y = CONFIRM_Y + 92;
    private static final int CONFIRM_BUTTON_HEIGHT = 22;
    private static final int CANCEL_X = CONFIRM_X + 12;
    private static final int CANCEL_WIDTH = 72;
    private static final int JOIN_WIDTH = 88;
    private static final int JOIN_X = CONFIRM_X + CONFIRM_WIDTH - 12 - JOIN_WIDTH;
    private static final String[] ACTIONS = {"成员列表", "使用指南", "团队授权", "返回市场"};

    private final long openedAt = System.currentTimeMillis();
    private long confirmationOpenedAt;
    private EditBox teamName;
    private int playersOffset;
    private int teamsOffset;
    private String pendingTeamId = "";
    private String pendingTeamName = "";

    public TeamManageScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, BASE_WIDTH, BASE_HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        boolean firstOpen = teamName == null;
        if (firstOpen) {
            teamName = new EditBox(font, Component.literal("新的团队名称"));
            teamName.setHint(Component.literal("输入新名称").withColor(TownUi.MUTED_INK));
            teamName.setMaxLength(16);
            teamName.setBordered(false);
            teamName.setTextColor(TownUi.INK);
            teamName.setTextShadow(false);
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
        updateRenameAvailability(canRename() && !confirmationOpen());
        addRenderableWidget(teamName);
        if (firstOpen) {
            super.setInitialFocus();
        }
    }

    @Override
    protected void repositionElements() {
        boolean restoreFocus = teamName != null && teamName.isFocused();
        super.repositionElements();
        if (restoreFocus && teamName.active) {
            setFocused(teamName);
        }
    }

    @Override
    protected void setInitialFocus() {
        // The rename field handles initial focus during init and restores it after resize.
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiViewport viewport = viewport();
        double x = viewport.toVirtualX(mouseX);
        double y = viewport.toVirtualY(mouseY);
        boolean interactive = !confirmationOpen();
        boolean renameAllowed = canRename();
        updateRenameAvailability(interactive && renameAllowed);

        int[] players = rowSlots(false);
        int[] teams = rowSlots(true);
        playersOffset = clampOffset(playersOffset, players.length);
        teamsOffset = clampOffset(teamsOffset, teams.length);

        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        TownUi.frame(graphics, 0, 0, BASE_WIDTH, BASE_HEIGHT, HEADER_HEIGHT, false, openedAt);
        TownUi.seal(graphics, LEFT, 6, 27);
        graphics.text(font, "团队中心", 47, 15, TownUi.TEXT, false);
        TownUi.button(graphics, font, "关闭", CLOSE_X, CLOSE_Y, CLOSE_WIDTH, CLOSE_HEIGHT,
                interactive && TownUi.inside(x, y, CLOSE_X, CLOSE_Y, CLOSE_WIDTH, CLOSE_HEIGHT), false, true);

        drawSummary(graphics, menu.getSlot(0).getItem(), interactive
                && TownUi.inside(x, y, LEFT, SUMMARY_Y, CONTENT_WIDTH, SUMMARY_HEIGHT), mouseX, mouseY);
        drawRename(graphics, x, y, renameAllowed, interactive);
        drawList(graphics, false, players, playersOffset, x, y, mouseX, mouseY);
        drawList(graphics, true, teams, teamsOffset, x, y, mouseX, mouseY);
        for (int action = 0; action < ACTIONS.length; action++) {
            if (action == 2 && menu.getSlot(52).getItem().isEmpty()) {
                continue;
            }
            int buttonX = actionX(action);
            TownUi.button(graphics, font, ACTIONS[action], buttonX, FOOTER_Y, FOOTER_WIDTH, FOOTER_HEIGHT,
                    interactive && TownUi.inside(x, y, buttonX, FOOTER_Y, FOOTER_WIDTH, FOOTER_HEIGHT),
                    action == ACTIONS.length - 1, true);
        }
        if (!interactive) {
            drawJoinConfirmation(graphics, x, y);
        }
        graphics.pose().popMatrix();

        if (interactive && renameAllowed) {
            if (TownUi.inside(x, y, FIELD_X, FIELD_Y, FIELD_WIDTH, FIELD_HEIGHT)) {
                graphics.requestCursor(CursorTypes.IBEAM);
            }
            teamName.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }

    private void drawSummary(GuiGraphicsExtractor graphics, ItemStack stack, boolean hover, int mouseX, int mouseY) {
        TownUi.card(graphics, LEFT, SUMMARY_Y, CONTENT_WIDTH, SUMMARY_HEIGHT, TownUi.PAPER_SHADE,
                hover ? TownUi.COPPER : TownUi.PAPER_LINE);
        if (stack.isEmpty()) {
            return;
        }
        TownUi.card(graphics, 20, SUMMARY_Y + 8, 26, 26, TownUi.INDIGO, TownUi.COPPER);
        graphics.item(stack, 25, SUMMARY_Y + 13);
        graphics.text(font, TownUi.trim(font, stack.getHoverName().getString(), 245), 55, SUMMARY_Y + 9,
                TownUi.INK, false);
        graphics.text(font, TownUi.trim(font, "你的身份  " + loreValue(stack, "你的身份："), 245), 55, SUMMARY_Y + 24,
                TownUi.MUTED_INK, false);

        graphics.fill(310, SUMMARY_Y + 8, 311, SUMMARY_Y + 34, TownUi.PAPER_LINE);
        graphics.fill(457, SUMMARY_Y + 8, 458, SUMMARY_Y + 34, TownUi.PAPER_LINE);
        graphics.text(font, "共享余额", 320, SUMMARY_Y + 9, TownUi.MUTED_INK, false);
        graphics.text(font, TownUi.trim(font, loreValue(stack, "共享余额："), 130), 320, SUMMARY_Y + 24,
                TownUi.BRONZE_INK, false);
        graphics.text(font, "成员", 468, SUMMARY_Y + 9, TownUi.MUTED_INK, false);
        graphics.text(font, TownUi.trim(font, loreValue(stack, "成员："), 90), 468, SUMMARY_Y + 24, TownUi.INK, false);
        if (hover) {
            graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
        }
    }

    private void drawRename(GuiGraphicsExtractor graphics, double x, double y, boolean renameAllowed,
                            boolean interactive) {
        int labelY = FIELD_Y + (FIELD_HEIGHT - font.lineHeight) / 2;
        if (!renameAllowed) {
            TownUi.section(graphics, font, "创始人可修改团队名称", LEFT + 5, labelY, CONTENT_WIDTH - 10);
            return;
        }
        TownUi.section(graphics, font, "修改团队名称", LEFT + 5, labelY, FIELD_X - LEFT - 12);
        TownUi.card(graphics, FIELD_X, FIELD_Y, FIELD_WIDTH, FIELD_HEIGHT, TownUi.PAPER_LIGHT,
                teamName.isFocused() ? TownUi.COPPER : TownUi.PAPER_LINE);
        TownUi.button(graphics, font, "保存名称", SAVE_X, FIELD_Y, SAVE_WIDTH, FIELD_HEIGHT,
                interactive && TownUi.inside(x, y, SAVE_X, FIELD_Y, SAVE_WIDTH, FIELD_HEIGHT),
                true, !teamName.getValue().isBlank());
    }

    private void drawList(GuiGraphicsExtractor graphics, boolean teams, int[] slots, int offset,
                          double mouseVirtualX, double mouseVirtualY, int mouseX, int mouseY) {
        int x = teams ? RIGHT : LEFT;
        boolean interactive = !confirmationOpen();
        TownUi.card(graphics, x, LIST_TOP, PANEL_WIDTH, LIST_BOTTOM - LIST_TOP, TownUi.PAPER_SHADE, TownUi.PAPER_LINE);
        TownUi.section(graphics, font, teams ? "服务器团队" : "在线玩家", x + 8, LIST_TOP + 8, 134);
        int end = Math.min(slots.length, offset + VISIBLE_ROWS);
        String count = slots.length == 0 ? "0" : (offset + 1) + "–" + end + " / " + slots.length;
        graphics.text(font, count, x + PREVIOUS_X - 7 - font.width(count), LIST_TOP + 8, TownUi.MUTED_INK, false);
        if (slots.length > VISIBLE_ROWS) {
            TownUi.button(graphics, font, "▲", x + PREVIOUS_X, PAGE_Y, PAGE_WIDTH, PAGE_HEIGHT,
                    interactive && onPageButton(x, PREVIOUS_X, mouseVirtualX, mouseVirtualY), false, offset > 0);
            TownUi.button(graphics, font, "▼", x + NEXT_X, PAGE_Y, PAGE_WIDTH, PAGE_HEIGHT,
                    interactive && onPageButton(x, NEXT_X, mouseVirtualX, mouseVirtualY), false, end < slots.length);
        }

        int rowX = x + ROW_INSET;
        graphics.enableScissor(rowX, ROW_TOP, rowX + ROW_WIDTH, ROW_TOP + VISIBLE_ROWS * ROW_HEIGHT);
        if (slots.length == 0) {
            graphics.text(font, teams ? "没有可显示团队" : "没有其他在线玩家", x + 8, ROW_TOP + 8,
                    TownUi.MUTED_INK, false);
        }
        for (int index = offset; index < end; index++) {
            ItemStack stack = menu.getSlot(slots[index]).getItem();
            int rowY = ROW_TOP + (index - offset) * ROW_HEIGHT;
            boolean hover = interactive && TownUi.inside(mouseVirtualX, mouseVirtualY, rowX, rowY,
                    ROW_WIDTH, ROW_CARD_HEIGHT);
            TownUi.card(graphics, rowX, rowY, ROW_WIDTH, ROW_CARD_HEIGHT,
                    hover ? TownUi.SELECTED : TownUi.PAPER_LIGHT, hover ? TownUi.COPPER : TownUi.PAPER_LINE);
            graphics.item(stack, rowX + 4, rowY + 1);
            graphics.text(font, TownUi.trim(font, stack.getHoverName().getString(), 141), x + 31, rowY + 5,
                    TownUi.INK, false);
            String detail = loreValue(stack, teams ? "成员：" : "团队：");
            graphics.text(font, TownUi.trim(font, detail, 87), x + 180, rowY + 5, TownUi.MUTED_INK, false);
            if (hover) {
                boolean actionable = teams ? canJoin(loreValue(stack, "team_id="))
                        : canInvite() && !loreValue(stack, "player=").isBlank();
                if (actionable) {
                    TownUi.actionCursor(graphics, true);
                }
                graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
        }
        graphics.disableScissor();
        if (slots.length > VISIBLE_ROWS) {
            int thumbWidth = ROW_WIDTH * VISIBLE_ROWS / slots.length;
            int thumbX = rowX + (ROW_WIDTH - thumbWidth) * offset / (slots.length - VISIBLE_ROWS);
            graphics.fill(rowX, LIST_BOTTOM - 8, rowX + ROW_WIDTH, LIST_BOTTOM - 6, TownUi.PAPER_LINE);
            graphics.fill(thumbX, LIST_BOTTOM - 8, thumbX + thumbWidth, LIST_BOTTOM - 6, TownUi.COPPER);
        }
    }

    private void drawJoinConfirmation(GuiGraphicsExtractor graphics, double x, double y) {
        float reveal = UiMotion.fadeIn(confirmationOpenedAt, 150L);
        graphics.fill(0, 0, BASE_WIDTH, BASE_HEIGHT, UiMotion.alpha(TownUi.SHADOW, reveal * 0.73F));
        TownUi.frame(graphics, CONFIRM_X, CONFIRM_Y, CONFIRM_WIDTH, CONFIRM_HEIGHT, 35, false,
                confirmationOpenedAt);
        TownUi.seal(graphics, CONFIRM_X + 11, CONFIRM_Y + 4, 25);
        graphics.text(font, "加入团队", CONFIRM_X + 44, CONFIRM_Y + 13, TownUi.TEXT, false);
        TownUi.card(graphics, CONFIRM_X + 12, CONFIRM_Y + 43, CONFIRM_WIDTH - 24, 41,
                TownUi.PAPER_SHADE, TownUi.PAPER_LINE);
        graphics.text(font, TownUi.trim(font, pendingTeamName, CONFIRM_WIDTH - 40), CONFIRM_X + 20, CONFIRM_Y + 51,
                TownUi.INK, false);
        graphics.text(font, "你的默认身份将更新为团队成员。", CONFIRM_X + 20, CONFIRM_Y + 67,
                TownUi.MUTED_INK, false);
        TownUi.button(graphics, font, "取消", CANCEL_X, CONFIRM_BUTTON_Y, CANCEL_WIDTH, CONFIRM_BUTTON_HEIGHT,
                TownUi.inside(x, y, CANCEL_X, CONFIRM_BUTTON_Y, CANCEL_WIDTH, CONFIRM_BUTTON_HEIGHT), false, true);
        TownUi.button(graphics, font, "确认加入", JOIN_X, CONFIRM_BUTTON_Y, JOIN_WIDTH, CONFIRM_BUTTON_HEIGHT,
                TownUi.inside(x, y, JOIN_X, CONFIRM_BUTTON_Y, JOIN_WIDTH, CONFIRM_BUTTON_HEIGHT), true, true);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        UiViewport viewport = viewport();
        double x = viewport.toVirtualX(event.x());
        double y = viewport.toVirtualY(event.y());
        if (confirmationOpen()) {
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
                if (TownUi.inside(x, y, CANCEL_X, CONFIRM_BUTTON_Y, CANCEL_WIDTH, CONFIRM_BUTTON_HEIGHT)) {
                    pendingTeamId = "";
                } else if (TownUi.inside(x, y, JOIN_X, CONFIRM_BUTTON_Y, JOIN_WIDTH, CONFIRM_BUTTON_HEIGHT)) {
                    joinTeam();
                }
            }
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        boolean renameAllowed = canRename();
        updateRenameAvailability(renameAllowed);
        if (renameAllowed && TownUi.inside(x, y, FIELD_X, FIELD_Y, FIELD_WIDTH, FIELD_HEIGHT)) {
            setFocused(teamName);
            teamName.onClick(event, doubleClick);
            setDragging(true);
            return true;
        }
        setFocused(null);
        setDragging(false);
        if (renameAllowed && TownUi.inside(x, y, SAVE_X, FIELD_Y, SAVE_WIDTH, FIELD_HEIGHT)) {
            renameTeam();
            return true;
        }
        if (overList(x, y, LEFT)) {
            clickList(false, x, y);
            return true;
        }
        if (overList(x, y, RIGHT)) {
            clickList(true, x, y);
            return true;
        }
        for (int action = 0; action < ACTIONS.length; action++) {
            if (action == 2 && menu.getSlot(52).getItem().isEmpty()) {
                continue;
            }
            if (TownUi.inside(x, y, actionX(action), FOOTER_Y, FOOTER_WIDTH, FOOTER_HEIGHT)) {
                runFooterAction(action);
                return true;
            }
        }
        if (TownUi.inside(x, y, CLOSE_X, CLOSE_Y, CLOSE_WIDTH, CLOSE_HEIGHT)) {
            onClose();
            return true;
        }
        return false;
    }

    private void clickList(boolean teams, double mouseX, double mouseY) {
        int x = teams ? RIGHT : LEFT;
        int[] slots = rowSlots(teams);
        if (slots.length > VISIBLE_ROWS && onPageButton(x, PREVIOUS_X, mouseX, mouseY)) {
            moveList(teams, -VISIBLE_ROWS, slots.length);
        } else if (slots.length > VISIBLE_ROWS && onPageButton(x, NEXT_X, mouseX, mouseY)) {
            moveList(teams, VISIBLE_ROWS, slots.length);
        } else if (TownUi.inside(mouseX, mouseY, x + ROW_INSET, ROW_TOP, ROW_WIDTH, VISIBLE_ROWS * ROW_HEIGHT)) {
            int pixel = (int) (mouseY - ROW_TOP);
            int offset = clampOffset(teams ? teamsOffset : playersOffset, slots.length);
            int index = offset + pixel / ROW_HEIGHT;
            if (pixel % ROW_HEIGHT < ROW_CARD_HEIGHT && index < slots.length) {
                activateRow(teams, menu.getSlot(slots[index]).getItem());
            }
        }
    }

    private void runFooterAction(int action) {
        switch (action) {
            case 0 -> sendCommand("910 team members");
            case 1 -> sendCommand("910 guide");
            case 2 -> {
                if (minecraft.gameMode != null) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 52);
                }
            }
            case 3 -> sendCommand("910 townmarket return-market");
            default -> { }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (confirmationOpen()) {
            return true;
        }
        UiViewport viewport = viewport();
        double x = viewport.toVirtualX(mouseX);
        double y = viewport.toVirtualY(mouseY);
        if (scrollY == 0 || !(overList(x, y, LEFT) || overList(x, y, RIGHT))) {
            return false;
        }
        boolean teams = overList(x, y, RIGHT);
        moveList(teams, scrollY < 0 ? 1 : -1, rowSlots(teams).length);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (confirmationOpen()) {
            if (event.isEscape()) {
                pendingTeamId = "";
            } else if (event.isConfirmation()) {
                joinTeam();
            }
            return true;
        }
        updateRenameAvailability(canRename());
        if (teamName.canConsumeInput()) {
            if (event.isEscape()) {
                setFocused(null);
                setDragging(false);
            } else if (event.isConfirmation()) {
                renameTeam();
            } else {
                teamName.keyPressed(event);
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

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return confirmationOpen() || (getFocused() == teamName && isDragging()
                && teamName.mouseDragged(event, dragX, dragY));
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (confirmationOpen()) {
            return true;
        }
        if (isDragging() && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            setDragging(false);
            return teamName.mouseReleased(event);
        }
        return false;
    }

    private void updateRenameAvailability(boolean enabled) {
        if (!enabled && getFocused() == teamName) {
            setFocused(null);
            setDragging(false);
        }
        if (teamName.active != enabled) {
            teamName.active = enabled;
            teamName.setEditable(enabled);
        }
    }

    private void activateRow(boolean teams, ItemStack stack) {
        if (!teams) {
            String player = loreValue(stack, "player=");
            if (canInvite() && !player.isBlank()) {
                sendCommand("910 team invite " + player);
            }
            return;
        }
        String id = loreValue(stack, "team_id=");
        if (canJoin(id)) {
            pendingTeamId = id;
            pendingTeamName = stack.getHoverName().getString().replaceFirst("^▶\\s*", "");
            confirmationOpenedAt = System.currentTimeMillis();
        }
    }

    private void moveList(boolean teams, int delta, int count) {
        int current = clampOffset(teams ? teamsOffset : playersOffset, count);
        int next = clampOffset(current + delta, count);
        if (teams) {
            teamsOffset = next;
        } else {
            playersOffset = next;
        }
    }

    private int[] rowSlots(boolean teams) {
        return IntStream.rangeClosed(teams ? 28 : 1, teams ? 44 : 27)
                .filter(slot -> !menu.getSlot(slot).getItem().isEmpty()).toArray();
    }

    private static int clampOffset(int offset, int entries) {
        return Math.clamp(offset, 0, Math.max(0, entries - VISIBLE_ROWS));
    }

    private static boolean onPageButton(int listX, int buttonOffset, double x, double y) {
        return TownUi.inside(x, y, listX + buttonOffset, PAGE_Y, PAGE_WIDTH, PAGE_HEIGHT);
    }

    private static boolean overList(double x, double y, int listX) {
        return TownUi.inside(x, y, listX, LIST_TOP, PANEL_WIDTH, LIST_BOTTOM - LIST_TOP);
    }

    private static int actionX(int index) {
        return LEFT + index * (FOOTER_WIDTH + FOOTER_GAP);
    }

    private boolean confirmationOpen() {
        return !pendingTeamId.isEmpty();
    }

    private void joinTeam() {
        sendCommand("910 team join-public " + pendingTeamId);
        pendingTeamId = "";
        onClose();
    }

    private void renameTeam() {
        String name = teamName.getValue().trim();
        if (canRename() && !name.isEmpty()) {
            sendCommand("910 team rename " + name);
            sendCommand("910 townmarket team-manage");
        }
    }

    private void sendCommand(String command) {
        if (minecraft.getConnection() != null) {
            minecraft.getConnection().sendCommand(command);
        }
    }

    private boolean canJoin(String id) {
        return !id.isBlank() && !id.equals("default")
                && loreValue(menu.getSlot(0).getItem(), "team_id=").equals("default");
    }

    private boolean canRename() {
        return loreValue(menu.getSlot(0).getItem(), "你的身份：").equals("创始人");
    }

    private boolean canInvite() {
        return loreValue(menu.getSlot(0).getItem(), "可招募=").equals("true");
    }

    private static String loreValue(ItemStack stack, String prefix) {
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            for (Component line : lore.lines()) {
                String value = line.getString();
                if (value.startsWith(prefix)) {
                    return value.substring(prefix.length());
                }
            }
        }
        return "";
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, BASE_WIDTH, BASE_HEIGHT);
    }
}
