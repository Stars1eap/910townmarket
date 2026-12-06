package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.Font;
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

import java.util.List;
import java.util.stream.IntStream;

public final class TeamManageScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int BASE_WIDTH = 580;
    private static final int BASE_HEIGHT = 330;
    private static final int PANEL_WIDTH = 274;
    private static final int LIST_TOP = 116;
    private static final int LIST_BOTTOM = 285;
    private static final int ROW_TOP = 141;
    private static final int ROW_HEIGHT = 21;
    private static final int VISIBLE_ROWS = 6;
    private static final int LEFT = 12;
    private static final int RIGHT = 294;
    private static final int FIELD_X = 145;
    private static final int FIELD_Y = 89;
    private static final int FIELD_WIDTH = 329;
    private static final int CONFIRM_X = 130;
    private static final int CONFIRM_Y = 107;
    private static final int CONFIRM_WIDTH = 320;
    private static final int CONFIRM_HEIGHT = 116;
    private static final int TEXT = 0xFFF0E5CB;
    private static final int MUTED = 0xFFAEBCAD;
    private static final int GOLD = 0xFFD6B573;
    private static final String[] ACTIONS = {"成员列表", "使用指南", "团队授权", "返回市场"};

    private long openedAt;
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
        if (openedAt == 0L) {
            openedAt = System.currentTimeMillis();
        }
        String draft = teamName == null ? "" : teamName.getValue();
        UiViewport viewport = viewport();
        int x = (int) Math.ceil(viewport.originX() + (FIELD_X + 4) * viewport.scale());
        int right = (int) Math.floor(viewport.originX() + (FIELD_X + FIELD_WIDTH - 4) * viewport.scale());
        int y = Math.round(viewport.originY() + (FIELD_Y + 10) * viewport.scale() - minecraft.font.lineHeight / 2.0F);
        teamName = addRenderableWidget(new EditBox(minecraft.font, x, y, Math.max(1, right - x),
                Math.max(9, Math.round(18 * viewport.scale())), Component.literal("新的团队名称")));
        teamName.setHint(Component.literal("输入新名称"));
        teamName.setMaxLength(16);
        teamName.setBordered(false);
        teamName.setTextColor(TEXT);
        teamName.setTextColorUneditable(MUTED);
        teamName.setTextShadow(false);
        teamName.setValue(draft);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiViewport viewport = viewport();
        double vx = viewport.toVirtualX(mouseX);
        double vy = viewport.toVirtualY(mouseY);
        Font font = minecraft.font;
        float reveal = UiMotion.fadeIn(openedAt, 200L);
        boolean confirmOpen = confirmationOpen();
        boolean canRename = canRename();
        teamName.setEditable(canRename);
        teamName.active = canRename;
        if ((!canRename || confirmOpen) && teamName.isFocused()) {
            setFocused(null);
        }

        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        graphics.fill(-3, 2, BASE_WIDTH + 3, BASE_HEIGHT + 5, UiMotion.alpha(0xFF07120F, reveal * 0.6F));
        graphics.fill(0, 0, BASE_WIDTH, BASE_HEIGHT, UiMotion.alpha(0xFF192723, reveal));
        graphics.fillGradient(0, 0, BASE_WIDTH, 37, 0xFF12342B, 0xFF142820);
        UiMotion.headerGlint(graphics, 0, 36, BASE_WIDTH, openedAt);
        graphics.fill(0, 37, Math.round(BASE_WIDTH * reveal), 38, GOLD);
        text(graphics, font, "团队中心", 12, 14, TEXT);
        drawButton(graphics, font, 516, 8, 52, 21, "关闭", !confirmOpen && inside(vx, vy, 516, 8, 52, 21), false, true);

        ItemStack summary = menu.getSlot(0).getItem();
        if (!summary.isEmpty()) {
            drawSummary(graphics, font, summary, vx, vy, mouseX, mouseY);
        }
        String fieldLabel = canRename ? "修改团队名称" : "创始人可修改团队名称";
        text(graphics, font, fieldLabel, 19, 95, MUTED);
        if (canRename) {
            graphics.fill(FIELD_X - 1, FIELD_Y - 1, FIELD_X + FIELD_WIDTH + 1, FIELD_Y + 21,
                    teamName.isFocused() ? GOLD : 0xFF4A6357);
            graphics.fill(FIELD_X, FIELD_Y, FIELD_X + FIELD_WIDTH, FIELD_Y + 20, 0xFF13211C);
            drawButton(graphics, font, 482, FIELD_Y, 86, 20, "保存名称",
                    !confirmOpen && inside(vx, vy, 482, FIELD_Y, 86, 20), true, !teamName.getValue().isBlank());
        }

        int[] players = rowSlots(false);
        int[] teams = rowSlots(true);
        playersOffset = clampOffset(playersOffset, players.length);
        teamsOffset = clampOffset(teamsOffset, teams.length);
        drawList(graphics, font, LEFT, "在线玩家", players, playersOffset,
                "没有其他在线玩家", vx, vy, mouseX, mouseY);
        drawList(graphics, font, RIGHT, "服务器团队", teams, teamsOffset,
                "没有可显示团队", vx, vy, mouseX, mouseY);
        for (int action = 0; action < ACTIONS.length; action++) {
            int x = actionX(action);
            drawButton(graphics, font, x, 295, 134, 23, ACTIONS[action],
                    !confirmOpen && inside(vx, vy, x, 295, 134, 23), action == 3, true);
        }
        graphics.pose().popMatrix();
        if (confirmOpen) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(viewport.originX(), viewport.originY());
            graphics.pose().scale(viewport.scale(), viewport.scale());
            drawJoinConfirmation(graphics, font, vx, vy);
            graphics.pose().popMatrix();
        } else if (canRename) {
            teamName.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }

    private void drawSummary(GuiGraphicsExtractor graphics, Font font, ItemStack stack,
                             double vx, double vy, int mouseX, int mouseY) {
        graphics.fill(12, 46, 568, 80, 0xFF24362E);
        graphics.fill(12, 46, 14, 80, GOLD);
        graphics.item(stack, 20, 55);
        text(graphics, font, fit(font, stack.getHoverName().getString(), 250), 43, 53, TEXT);
        text(graphics, font, fit(font, loreValue(stack, "你的身份："), 250), 43, 66, MUTED);
        text(graphics, font, fit(font, "共享余额  " + loreValue(stack, "共享余额："), 232), 326, 53, GOLD);
        text(graphics, font, fit(font, "成员  " + loreValue(stack, "成员："), 232), 326, 66, MUTED);
        if (!confirmationOpen() && inside(vx, vy, 12, 46, 556, 34)) {
            graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
        }
    }

    private void drawList(GuiGraphicsExtractor graphics, Font font, int x, String label, int[] slots,
                          int offset, String emptyText, double vx, double vy, int mouseX, int mouseY) {
        graphics.fill(x, LIST_TOP, x + PANEL_WIDTH, LIST_BOTTOM, 0xFF14211D);
        graphics.fill(x, LIST_TOP, x + PANEL_WIDTH, LIST_TOP + 21, 0xFF293B31);
        text(graphics, font, label, x + 8, LIST_TOP + 6, TEXT);
        int end = Math.min(slots.length, offset + VISIBLE_ROWS);
        String count = slots.length == 0 ? "0" : (offset + 1) + "–" + end + " / " + slots.length;
        text(graphics, font, count, x + PANEL_WIDTH - 44 - font.width(count), LIST_TOP + 6, MUTED);
        if (slots.length > VISIBLE_ROWS) {
            boolean interactive = !confirmationOpen();
            drawButton(graphics, font, x + 233, 119, 16, 15, "▲",
                    interactive && inside(vx, vy, x + 233, 119, 16, 15), false, offset > 0);
            drawButton(graphics, font, x + 252, 119, 16, 15, "▼",
                    interactive && inside(vx, vy, x + 252, 119, 16, 15), false, end < slots.length);
        }
        if (slots.length == 0) {
            text(graphics, font, emptyText, x + 8, ROW_TOP + 8, MUTED);
        }
        for (int index = offset; index < end; index++) {
            ItemStack stack = menu.getSlot(slots[index]).getItem();
            int y = ROW_TOP + (index - offset) * ROW_HEIGHT;
            boolean hover = !confirmationOpen() && inside(vx, vy, x + 4, y, PANEL_WIDTH - 8, ROW_HEIGHT - 2);
            graphics.fill(x + 4, y, x + PANEL_WIDTH - 4, y + ROW_HEIGHT - 2, hover ? 0xFF395448 : 0xFF24362E);
            graphics.item(stack, x + 8, y + 1);
            text(graphics, font, fit(font, stack.getHoverName().getString(), 141), x + 31, y + 5, TEXT);
            String detail = x == LEFT ? loreValue(stack, "团队：") : loreValue(stack, "成员：");
            text(graphics, font, fit(font, detail, 87), x + 180, y + 5, MUTED);
            if (hover) {
                graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
            }
        }
        if (slots.length > VISIBLE_ROWS) {
            int thumbWidth = (PANEL_WIDTH - 8) * VISIBLE_ROWS / slots.length;
            int thumbX = x + 4 + (PANEL_WIDTH - 8 - thumbWidth) * offset / (slots.length - VISIBLE_ROWS);
            graphics.fill(x + 4, LIST_BOTTOM - 11, x + PANEL_WIDTH - 4, LIST_BOTTOM - 9, 0xFF35463A);
            graphics.fill(thumbX, LIST_BOTTOM - 11, thumbX + thumbWidth, LIST_BOTTOM - 9, GOLD);
        }
    }

    private void drawJoinConfirmation(GuiGraphicsExtractor graphics, Font font, double vx, double vy) {
        float reveal = UiMotion.fadeIn(confirmationOpenedAt, 150L);
        graphics.fill(0, 0, BASE_WIDTH, BASE_HEIGHT, UiMotion.alpha(0xFF07110D, reveal * 0.73F));
        graphics.fill(CONFIRM_X, CONFIRM_Y, CONFIRM_X + CONFIRM_WIDTH, CONFIRM_Y + CONFIRM_HEIGHT, 0xFF223229);
        graphics.fill(CONFIRM_X, CONFIRM_Y, CONFIRM_X + Math.round(CONFIRM_WIDTH * reveal), CONFIRM_Y + 2, GOLD);
        text(graphics, font, "加入团队", CONFIRM_X + 14, CONFIRM_Y + 14, GOLD);
        int y = CONFIRM_Y + 32;
        for (var line : font.split(Component.literal(pendingTeamName), CONFIRM_WIDTH - 28)) {
            graphics.text(font, line, CONFIRM_X + 14, y, TEXT, false);
            y += 11;
        }
        text(graphics, font, "你的默认身份将更新为团队成员。", CONFIRM_X + 14, Math.max(CONFIRM_Y + 58, y + 6), MUTED);
        drawButton(graphics, font, CONFIRM_X + 14, CONFIRM_Y + 81, 72, 22, "取消",
                inside(vx, vy, CONFIRM_X + 14, CONFIRM_Y + 81, 72, 22), false, true);
        drawButton(graphics, font, CONFIRM_X + CONFIRM_WIDTH - 102, CONFIRM_Y + 81, 88, 22, "确认加入",
                inside(vx, vy, CONFIRM_X + CONFIRM_WIDTH - 102, CONFIRM_Y + 81, 88, 22), true, true);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        UiViewport viewport = viewport();
        double vx = viewport.toVirtualX(event.x());
        double vy = viewport.toVirtualY(event.y());
        if (confirmationOpen()) {
            if (inside(vx, vy, CONFIRM_X + 14, CONFIRM_Y + 81, 72, 22)) {
                pendingTeamId = "";
            } else if (inside(vx, vy, CONFIRM_X + CONFIRM_WIDTH - 102, CONFIRM_Y + 81, 88, 22)) {
                joinTeam();
            }
            return true;
        }
        if (canRename() && inside(vx, vy, FIELD_X, FIELD_Y, FIELD_WIDTH, 20)) {
            setFocused(teamName);
            setDragging(teamName.mouseClicked(event, doubleClick));
            return true;
        }
        setFocused(null);
        if (inside(vx, vy, 482, FIELD_Y, 86, 20) && canRename()) {
            renameTeam();
            return true;
        }
        for (boolean teams : new boolean[]{false, true}) {
            int x = teams ? RIGHT : LEFT;
            if (!inside(vx, vy, x, LIST_TOP, PANEL_WIDTH, LIST_BOTTOM - LIST_TOP)) {
                continue;
            }
            int[] slots = rowSlots(teams);
            if (slots.length > VISIBLE_ROWS && inside(vx, vy, x + 233, 119, 16, 15)) {
                moveList(teams, -VISIBLE_ROWS);
            } else if (slots.length > VISIBLE_ROWS && inside(vx, vy, x + 252, 119, 16, 15)) {
                moveList(teams, VISIBLE_ROWS);
            } else if (inside(vx, vy, x + 4, ROW_TOP, PANEL_WIDTH - 8, VISIBLE_ROWS * ROW_HEIGHT)) {
                int pixel = (int) (vy - ROW_TOP);
                int index = clampOffset(teams ? teamsOffset : playersOffset, slots.length) + pixel / ROW_HEIGHT;
                if (pixel % ROW_HEIGHT < ROW_HEIGHT - 2 && index < slots.length) {
                    activateRow(teams, slots[index]);
                }
            }
            return true;
        }
        for (int action = 0; action < ACTIONS.length; action++) {
            if (inside(vx, vy, actionX(action), 295, 134, 23)) {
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
                return true;
            }
        }
        if (inside(vx, vy, 516, 8, 52, 21)) {
            onClose();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (confirmationOpen()) {
            return true;
        }
        UiViewport viewport = viewport();
        if (scrollY == 0 || !viewport.inside(mouseX, mouseY, 12, LIST_TOP, 556, LIST_BOTTOM - LIST_TOP)) {
            return false;
        }
        double vx = viewport.toVirtualX(mouseX);
        if (vx >= LEFT + PANEL_WIDTH && vx < RIGHT) {
            return false;
        }
        moveList(vx >= RIGHT, scrollY < 0 ? 1 : -1);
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
        if (teamName.canConsumeInput()) {
            if (event.isEscape()) {
                setFocused(null);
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
        return !confirmationOpen() && getFocused() == teamName && isDragging()
                && teamName.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (isDragging()) {
            setDragging(false);
            return teamName.mouseReleased(event);
        }
        return false;
    }

    private void activateRow(boolean teams, int slot) {
        ItemStack stack = menu.getSlot(slot).getItem();
        if (!teams) {
            String player = loreValue(stack, "player=");
            if (canInvite() && !player.isBlank()) {
                sendCommand("910 team invite " + player);
            }
            return;
        }
        String id = loreValue(stack, "team_id=");
        if (!id.isBlank() && !id.equals("default") && loreValue(menu.getSlot(0).getItem(), "team_id=").equals("default")) {
            pendingTeamId = id;
            pendingTeamName = stack.getHoverName().getString().replaceFirst("^▶\\s*", "");
            confirmationOpenedAt = System.currentTimeMillis();
        }
    }

    private void moveList(boolean teams, int delta) {
        int count = rowSlots(teams).length;
        if (teams) {
            teamsOffset = clampOffset(teamsOffset + delta, count);
        } else {
            playersOffset = clampOffset(playersOffset + delta, count);
        }
    }

    private int[] rowSlots(boolean teams) {
        return IntStream.rangeClosed(teams ? 28 : 1, teams ? 44 : 27)
                .filter(slot -> !menu.getSlot(slot).getItem().isEmpty()).toArray();
    }

    private static int clampOffset(int offset, int entries) {
        return Math.clamp(offset, 0, Math.max(0, entries - VISIBLE_ROWS));
    }

    private static int actionX(int index) {
        return 12 + index * 140;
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

    private boolean canRename() {
        return loreValue(menu.getSlot(0).getItem(), "你的身份：").equals("创始人");
    }

    private boolean canInvite() {
        return loreValue(menu.getSlot(0).getItem(), "可招募=").equals("true");
    }

    private static void drawButton(GuiGraphicsExtractor graphics, Font font, int x, int y,
                                   int width, int height, String label, boolean hover, boolean primary, boolean enabled) {
        int background = enabled ? (primary ? (hover ? 0xFFEDCC87 : GOLD) : (hover ? 0xFF466254 : 0xFF31463A)) : 0xFF28352E;
        int foreground = enabled ? (primary ? 0xFF1E2920 : TEXT) : 0xFF9CA498;
        graphics.fill(x, y, x + width, y + height, background);
        text(graphics, font, label, x + (width - font.width(label)) / 2, y + (height - font.lineHeight) / 2, foreground);
    }

    private static String loreValue(ItemStack stack, String prefix) {
        ItemLore lore = stack.get(DataComponents.LORE);
        List<Component> lines = lore == null ? List.of() : lore.lines();
        for (Component line : lines) {
            String value = line.getString();
            if (value.startsWith(prefix)) {
                return value.substring(prefix.length());
            }
        }
        return "";
    }

    private static String fit(Font font, String value, int width) {
        return font.width(value) <= width ? value : font.plainSubstrByWidth(value, width - font.width("…")) + "…";
    }

    private static void text(GuiGraphicsExtractor graphics, Font font, String value, int x, int y, int color) {
        graphics.text(font, value, x, y, color, false);
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, BASE_WIDTH, BASE_HEIGHT);
    }

    private static boolean inside(double x, double y, int rx, int ry, int rw, int rh) {
        return x >= rx && x < rx + rw && y >= ry && y < ry + rh;
    }
}
