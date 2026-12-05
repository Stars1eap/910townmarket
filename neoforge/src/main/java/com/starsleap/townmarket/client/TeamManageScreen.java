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
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

public final class TeamManageScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int BASE_WIDTH = 620;
    private static final int BASE_HEIGHT = 360;
    private EditBox teamName;
    private String pendingTeamId = "";
    private String pendingTeamName = "";
    private boolean joinConfirmOpen;

    public TeamManageScreen(
            TownMarketMenu menu,
            Inventory inventory,
            Component title
    ) {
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
                leftPos + 24,
                topPos + 86,
                Math.max(100, imageWidth - 160),
                18,
                Component.literal("新团队名")
        );
        teamName.setHint(Component.literal("新的团队名称"));
        teamName.setMaxLength(16);
        teamName.setTextShadow(false);
        addRenderableWidget(teamName);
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
        graphics.fill(x, y, x + imageWidth, y + 30, 0xFF176B63);
        graphics.fill(x, y + 30, x + imageWidth, y + imageHeight, 0xFFF5EDDE);
        graphics.fill(x + 12, y + 37, x + imageWidth - 12, y + 67, 0xFFFFFCF5);
        graphics.fill(x + 15, y + 80, x + imageWidth - 115, y + 110, 0xFFD7CEBE);
        graphics.fill(x + 17, y + 82, x + imageWidth - 117, y + 108, 0xFFFFFEFA);

        Font font = minecraft.font;
        text(graphics, font, "团队中心", x + 12, y + 9, 0xFFFFFFFF);
        drawButton(graphics, font, x + imageWidth - 62, y + 5,
                50, 18, "关闭", virtualMouseX, virtualMouseY);

        ItemStack summary = menu.getSlot(0).getItem();
        text(graphics, font, trim(font, summary.getHoverName().getString(),
                        imageWidth - 44),
                x + 20, y + 42, 0xFF245D54);
        List<Component> summaryLore = lore(summary);
        if (!summaryLore.isEmpty()) {
            text(graphics, font, trim(font, summaryLore.getFirst().getString(), imageWidth - 40),
                    x + 20, y + 54, 0xFF746858);
        }

        text(graphics, font, "修改团队名称", x + 20, y + 69, 0xFF514536);
        teamName.setY(y + 86);
        teamName.setX(x + 20);
        teamName.setWidth(Math.max(100, imageWidth - 150));
        teamName.extractRenderState(graphics, virtualMouseX, virtualMouseY, partialTick);
        drawButton(graphics, font, x + imageWidth - 112, y + 85,
                88, 20, "保存名称", virtualMouseX, virtualMouseY);

        int listTop = y + 116;
        int listHeight = Math.max(80, imageHeight - 158);
        int paneWidth = (imageWidth - 36) / 2;
        int leftX = x + 12;
        int rightX = leftX + paneWidth + 12;
        graphics.fill(leftX, listTop, leftX + paneWidth, listTop + listHeight, 0xFFFBF7EF);
        graphics.fill(rightX, listTop, rightX + paneWidth, listTop + listHeight, 0xFFFBF7EF);
        graphics.fill(leftX, listTop, leftX + paneWidth, listTop + 22, 0xFF2A8C80);
        graphics.fill(rightX, listTop, rightX + paneWidth, listTop + 22, 0xFF5B3A1F);
        text(graphics, font, trim(font, "在线玩家 · 点击邀请", paneWidth - 16),
                leftX + 8, listTop + 7, 0xFFFFFFFF);
        text(graphics, font, trim(font, "服务器团队 · 点击加入", paneWidth - 16),
                rightX + 8, listTop + 7, 0xFFFFF4D6);

        drawPlayerRows(graphics, font, leftX + 5, listTop + 27,
                paneWidth - 10, listHeight - 31,
                virtualMouseX, virtualMouseY, mouseX, mouseY);
        drawTeamRows(graphics, font, rightX + 5, listTop + 27,
                paneWidth - 10, listHeight - 31,
                virtualMouseX, virtualMouseY, mouseX, mouseY);

        int actionY = y + imageHeight - 28;
        int actionWidth = Math.max(62, (imageWidth - 48) / 4);
        drawButton(graphics, font, x + 12, actionY,
                actionWidth, 20, "成员列表", virtualMouseX, virtualMouseY);
        drawButton(graphics, font, x + 18 + actionWidth, actionY,
                actionWidth, 20, "使用指南", virtualMouseX, virtualMouseY);
        drawButton(graphics, font, x + 24 + actionWidth * 2, actionY,
                actionWidth, 20, "团队授权", virtualMouseX, virtualMouseY);
        drawButton(graphics, font, x + 30 + actionWidth * 3, actionY,
                actionWidth, 20, "返回市场", virtualMouseX, virtualMouseY);

        drawJoinConfirmation(
                graphics, font, virtualMouseX, virtualMouseY
        );
        graphics.pose().popMatrix();
    }

    private void drawPlayerRows(
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int y,
            int width,
            int height,
            int mouseX,
            int mouseY,
            int tooltipX,
            int tooltipY
    ) {
        boolean editable = canInvite();
        int rows = Math.max(1, height / 26);
        int drawn = 0;
        for (int slot = 1; slot <= 27 && drawn < rows; slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (stack.isEmpty()) {
                continue;
            }
            int rowY = y + drawn * 26;
            graphics.fill(x, rowY, x + width, rowY + 23,
                    editable ? 0xFFF8F3EA : 0xFFE9E5DC);
            graphics.item(stack, x + 4, rowY + 3);
            text(graphics, font, trim(font, stack.getHoverName().getString(), width - 40),
                    x + 25, rowY + 7, editable ? 0xFF245D54 : 0xFF8A857D);
            if (inside(mouseX, mouseY, x, rowY, width, 23)) {
                graphics.setTooltipForNextFrame(font, stack, tooltipX, tooltipY);
            }
            drawn++;
        }
        if (drawn == 0) {
            text(graphics, font, "没有其他在线玩家", x + 8, y + 8, 0xFF8A7C68);
        }
    }

    private void drawTeamRows(
            GuiGraphicsExtractor graphics,
            Font font,
            int x,
            int y,
            int width,
            int height,
            int mouseX,
            int mouseY,
            int tooltipX,
            int tooltipY
    ) {
        int rows = Math.max(1, height / 26);
        int drawn = 0;
        for (int slot = 28; slot <= 44 && drawn < rows; slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (stack.isEmpty()) {
                continue;
            }
            int rowY = y + drawn * 26;
            graphics.fill(x, rowY, x + width, rowY + 23, 0xFFF8F3EA);
            graphics.item(stack, x + 4, rowY + 3);
            text(graphics, font, trim(font, stack.getHoverName().getString(), width - 40),
                    x + 25, rowY + 7, 0xFF5B3A1F);
            if (inside(mouseX, mouseY, x, rowY, width, 23)) {
                graphics.setTooltipForNextFrame(font, stack, tooltipX, tooltipY);
            }
            drawn++;
        }
        if (drawn == 0) {
            text(graphics, font, "没有可显示团队", x + 8, y + 8, 0xFF8A7C68);
        }
    }

    private void drawJoinConfirmation(
            GuiGraphicsExtractor graphics,
            Font font,
            int mouseX,
            int mouseY
    ) {
        if (!joinConfirmOpen) {
            return;
        }
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0x99000000);
        int width = Math.min(300, imageWidth - 24);
        int x = leftPos + (imageWidth - width) / 2;
        int y = topPos + (imageHeight - 116) / 2;
        graphics.fill(x, y, x + width, y + 116, 0xFFF8F1E4);
        graphics.fill(x, y, x + width, y + 25, 0xFF5B3A1F);
        text(graphics, font, "加入团队", x + 10, y + 8, 0xFFFFF4D6);
        text(graphics, font, "确认加入“" + pendingTeamName + "”？",
                x + 12, y + 40, 0xFF514536);
        text(graphics, font, "加入后你将离开当前默认身份。",
                x + 12, y + 54, 0xFF746858);
        drawButton(graphics, font, x + 12, y + 84, 80, 20, "取消", mouseX, mouseY);
        drawButton(graphics, font, x + width - 100, y + 84,
                88, 20, "确认加入", mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = inverseX(event.x());
        double mouseY = inverseY(event.y());
        if (joinConfirmOpen) {
            int width = Math.min(300, imageWidth - 24);
            int x = leftPos + (imageWidth - width) / 2;
            int y = topPos + (imageHeight - 116) / 2;
            if (inside(mouseX, mouseY, x + 12, y + 84, 80, 20)) {
                joinConfirmOpen = false;
                return true;
            }
            if (inside(mouseX, mouseY, x + width - 100, y + 84, 88, 20)) {
                minecraft.getConnection().sendCommand(
                        "910 team join-public " + pendingTeamId
                );
                onClose();
                return true;
            }
            return true;
        }

        if (inside(mouseX, mouseY, leftPos + 20, topPos + 81,
                Math.max(100, imageWidth - 150), 30)) {
            teamName.setFocused(true);
            return teamName.mouseClicked(viewport().toVirtual(event), doubleClick);
        }
        if (inside(mouseX, mouseY, leftPos + imageWidth - 112,
                topPos + 85, 88, 20)) {
            String value = teamName.getValue().trim();
            if (!value.isBlank()) {
                minecraft.getConnection().sendCommand("910 team rename " + value);
                minecraft.getConnection().sendCommand("910 townmarket team-manage");
            }
            return true;
        }

        int listTop = topPos + 116;
        int listHeight = Math.max(80, imageHeight - 158);
        int paneWidth = (imageWidth - 36) / 2;
        int leftX = leftPos + 12;
        int rightX = leftX + paneWidth + 12;
        int rows = Math.max(1, (listHeight - 31) / 26);
        int playerRow = playerRowAt(mouseX, mouseY, leftX + 5, listTop + 27,
                paneWidth - 10, rows);
        if (playerRow >= 0) {
            if (canInvite()) {
                String name = loreValue(menu.getSlot(playerRow).getItem(), "player=");
                if (!name.isBlank()) {
                    minecraft.getConnection().sendCommand("910 team invite " + name);
                }
            }
            return true;
        }
        int teamRow = teamRowAt(mouseX, mouseY, rightX + 5, listTop + 27,
                paneWidth - 10, rows);
        if (teamRow >= 0) {
            ItemStack team = menu.getSlot(teamRow).getItem();
            String id = loreValue(team, "team_id=");
            String currentId = loreValue(menu.getSlot(0).getItem(), "team_id=");
            if (!id.isBlank() && !id.equals(currentId) && currentId.equals("default")) {
                pendingTeamId = id;
                pendingTeamName = team.getHoverName().getString().replace("▶", "").trim();
                joinConfirmOpen = true;
            }
            return true;
        }

        int actionY = topPos + imageHeight - 28;
        int actionWidth = Math.max(62, (imageWidth - 48) / 4);
        if (inside(mouseX, mouseY, leftPos + 12, actionY, actionWidth, 20)) {
            minecraft.getConnection().sendCommand("910 team members");
            return true;
        }
        if (inside(mouseX, mouseY, leftPos + 18 + actionWidth,
                actionY, actionWidth, 20)) {
            minecraft.getConnection().sendCommand("910 guide");
            return true;
        }
        if (inside(mouseX, mouseY, leftPos + 24 + actionWidth * 2,
                actionY, actionWidth, 20)) {
            if (minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 52);
            }
            return true;
        }
        if (inside(mouseX, mouseY, leftPos + 30 + actionWidth * 3,
                actionY, actionWidth, 20)) {
            minecraft.getConnection().sendCommand("910 townmarket return-market");
            return true;
        }
        if (inside(mouseX, mouseY, leftPos + imageWidth - 62,
                topPos + 5, 50, 18)) {
            onClose();
            return true;
        }
        return false;
    }

    private int playerRowAt(
            double mouseX,
            double mouseY,
            int x,
            int y,
            int width,
            int rows
    ) {
        int drawn = 0;
        for (int slot = 1; slot <= 27 && drawn < rows; slot++) {
            if (menu.getSlot(slot).getItem().isEmpty()) {
                continue;
            }
            int rowY = y + drawn * 26;
            if (inside(mouseX, mouseY, x, rowY, width, 23)) {
                return slot;
            }
            drawn++;
        }
        return -1;
    }

    private int teamRowAt(
            double mouseX,
            double mouseY,
            int x,
            int y,
            int width,
            int rows
    ) {
        int drawn = 0;
        for (int slot = 28; slot <= 44 && drawn < rows; slot++) {
            if (menu.getSlot(slot).getItem().isEmpty()) {
                continue;
            }
            int rowY = y + drawn * 26;
            if (inside(mouseX, mouseY, x, rowY, width, 23)) {
                return slot;
            }
            drawn++;
        }
        return -1;
    }

    private boolean canManage() {
        return loreValue(menu.getSlot(0).getItem(), "可管理=").equals("true");
    }

    private boolean canInvite() {
        return loreValue(menu.getSlot(0).getItem(), "可招募=").equals("true");
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (joinConfirmOpen) {
            if (event.isEscape()) {
                joinConfirmOpen = false;
            }
            return true;
        }
        if (teamName != null && teamName.canConsumeInput()) {
            if (event.isEscape()) {
                teamName.setFocused(false);
                return true;
            }
            if (event.isConfirmation()) {
                String value = teamName.getValue().trim();
                if (!value.isBlank()) {
                    minecraft.getConnection().sendCommand("910 team rename " + value);
                    minecraft.getConnection().sendCommand("910 townmarket team-manage");
                }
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
        graphics.fill(x, y, x + width, y + height,
                hover ? 0xFF2A8C80 : 0xFF176B63);
        String value = trim(font, label, width - 10);
        text(graphics, font, value,
                x + Math.max(4, (width - font.width(value)) / 2),
                y + 6, 0xFFFFFFFF);
    }

    private static List<Component> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private static String loreValue(ItemStack stack, String prefix) {
        return lore(stack).stream()
                .map(Component::getString)
                .filter(line -> line.startsWith(prefix))
                .map(line -> line.substring(prefix.length()))
                .findFirst()
                .orElse("");
    }

    private static String trim(Font font, String text, int width) {
        return font.plainSubstrByWidth(text, Math.max(8, width));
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
