package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

public final class GuardDialogueScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int WIDTH = 520;
    private static final int HEIGHT = 316;
    private final boolean vendorDialogue;
    private final boolean residentDialogue;
    private long openedAt;

    public GuardDialogueScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        this.vendorDialogue = title.getString().contains("vendor");
        this.residentDialogue = title.getString().contains("resident");
    }

    @Override
    protected void init() {
        super.init();
        leftPos = 0;
        topPos = 0;
        openedAt = System.currentTimeMillis();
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
        float reveal = UiMotion.fadeIn(openedAt, 260L);
        graphics.pose().translate(0.0F, (1.0F - reveal) * 10.0F);
        int accent = UiMotion.blend(
                0xFF8B6A32,
                0xFFD5B25D,
                UiMotion.pulse(2200L)
        );

        graphics.fill(0, 0, WIDTH, HEIGHT, UiMotion.alpha(0xFF101514, reveal));
        graphics.fill(0, 0, WIDTH, 34,
                UiMotion.alpha(vendorDialogue ? 0xFF07190F : 0xFF071E1C, reveal));
        graphics.fill(0, 34, WIDTH, 36, accent);
        graphics.fill(12, 44, WIDTH - 12, HEIGHT - 22,
                UiMotion.alpha(0xFF17201E, reveal));
        graphics.fill(12, HEIGHT - 22, WIDTH - 12, HEIGHT - 16, 0x33C79A46);

        Font font = minecraft.font;
        text(graphics, font,
                residentDialogue ? "910 城镇居民"
                        : vendorDialogue ? "阿玖 · 910 菜市街"
                        : "910 守备队 · 检查站",
                12, 9, 0xFFFFEDC2);
        text(graphics, font,
                residentDialogue ? "菜市街的日常 · 普通人的生活"
                        : vendorDialogue ? "黑市掮客 · 货物与消息的中间人"
                        : "私人武装 · 黑市领地警戒",
                13, 21, 0xFF9CAFAA);
        text(graphics, font, "关闭", WIDTH - 50, 10, 0xFFF6E7C2);

        if (residentDialogue) {
            drawResidentPortrait(graphics, 24, 58);
        } else if (vendorDialogue) {
            drawVendorPortrait(graphics, 24, 58);
        } else {
            drawGuardPortrait(graphics, 24, 58);
        }
        ItemStack dialogue = menu.getSlot(4).getItem();
        text(graphics, font, dialogue.getHoverName().getString(), 112, 56, 0xFFE0B45C);
        int loreY = 76;
        int renderedLines = 0;
        for (Component line : lore(dialogue)) {
            for (String wrapped : wrap(font, line.getString(), WIDTH - 140, 2)) {
                if (renderedLines >= 6) {
                    break;
                }
                text(graphics, font, wrapped, 112, loreY, 0xFFF1E8D4);
                loreY += 13;
                renderedLines++;
            }
        }

        int buttonY = 172;
        for (int slot : new int[]{10, 11, 12, 13, 14}) {
            ItemStack option = menu.getSlot(slot).getItem();
            if (option.isEmpty()) {
                continue;
            }
            boolean hover = inside(mouseX, mouseY, 112, buttonY, 350, 20);
            graphics.fill(112, buttonY, 462, buttonY + 20,
                    hover ? 0xFF8B6A32 : 0xFF3B3321);
            graphics.fill(112, buttonY, 115, buttonY + 20,
                    hover ? 0xFFD5B25D : accent);
            text(graphics, font, "›", 122, buttonY + 5,
                    0xFFD5B25D);
            text(graphics, font, option.getHoverName().getString(), 138, buttonY + 6,
                    0xFFF6E7C2);
            buttonY += 23;
        }
        graphics.pose().popMatrix();
    }

    private void drawResidentPortrait(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 70, y + 126, 0xFF080D0C);
        graphics.fill(x + 16, y + 10, x + 54, y + 27, 0xFF7C6248);
        graphics.fill(x + 12, y + 16, x + 58, y + 23, 0xFF3D3027);
        graphics.fill(x + 19, y + 23, x + 51, y + 52, 0xFFB98D68);
        graphics.fill(x + 22, y + 30, x + 29, y + 33, 0xFF342B25);
        graphics.fill(x + 41, y + 30, x + 48, y + 33, 0xFF342B25);
        graphics.fill(x + 17, y + 54, x + 53, y + 101, 0xFF366A62);
        graphics.fill(x + 22, y + 58, x + 48, y + 62, 0xFFE0B45C);
        graphics.fill(x + 11, y + 60, x + 18, y + 96, 0xFF28564F);
        graphics.fill(x + 52, y + 60, x + 59, y + 96, 0xFF28564F);
        graphics.fill(x + 21, y + 99, x + 49, y + 126, 0xFF17211F);
    }

    private void drawVendorPortrait(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 70, y + 132, 0xFF080D0C);
        graphics.fill(x + 10, y + 5, x + 60, y + 15, 0xFF0B2C28);
        graphics.fill(x + 7, y + 13, x + 63, y + 20, 0xFF071E1C);
        graphics.fill(x + 18, y + 20, x + 52, y + 53, 0xFFB98D68);
        graphics.fill(x + 12, y + 29, x + 58, y + 34, 0xFF061815);
        graphics.fill(x + 20, y + 36, x + 30, y + 39, 0xFFE7C15D);
        graphics.fill(x + 40, y + 36, x + 50, y + 39, 0xFFE7C15D);
        graphics.fill(x + 14, y + 55, x + 56, y + 105, 0xFF111A18);
        graphics.fill(x + 20, y + 58, x + 50, y + 62, 0xFFC79A46);
        graphics.fill(x + 5, y + 57, x + 14, y + 113, 0xFF1D2925);
        graphics.fill(x + 56, y + 57, x + 65, y + 113, 0xFF1D2925);
        graphics.fill(x + 22, y + 100, x + 48, y + 132, 0xFF0B1110);
        text(graphics, minecraft.font, "910", x + 22, y + 115, 0xFFF2D991);
    }

    private void drawGuardPortrait(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 70, y + 116, 0xFF080D0C);
        graphics.fill(x + 14, y + 8, x + 56, y + 20, 0xFF263229);
        graphics.fill(x + 9, y + 17, x + 61, y + 24, 0xFF111816);
        graphics.fill(x + 18, y + 24, x + 52, y + 54, 0xFFAF8564);
        graphics.fill(x + 13, y + 31, x + 57, y + 37, 0xFF0A0F0E);
        graphics.fill(x + 18, y + 34, x + 52, y + 38, 0xFF324238);
        graphics.fill(x + 20, y + 41, x + 30, y + 44, 0xFFD5B25D);
        graphics.fill(x + 40, y + 41, x + 50, y + 44, 0xFFD5B25D);
        graphics.fill(x + 18, y + 56, x + 52, y + 91, 0xFF202A24);
        graphics.fill(x + 10, y + 61, x + 18, y + 98, 0xFF2A352D);
        graphics.fill(x + 52, y + 61, x + 60, y + 98, 0xFF2A352D);
        graphics.fill(x + 18, y + 63, x + 52, y + 67, 0xFFC79A46);
        graphics.fill(x + 22, y + 91, x + 48, y + 116, 0xFF0B1110);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int buttonY = 172;
        for (int slot : new int[]{10, 11, 12, 13, 14}) {
            if (!menu.getSlot(slot).getItem().isEmpty()
                    && inside(event.x(), event.y(), 112, buttonY, 350, 20)) {
                click(slot);
                return true;
            }
            if (!menu.getSlot(slot).getItem().isEmpty()) {
                buttonY += 23;
            }
        }
        if (inside(event.x(), event.y(), WIDTH - 58, 5, 50, 20)) {
            onClose();
            return true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            onClose();
            return true;
        }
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

    private void click(int slot) {
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, slot);
        }
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, WIDTH, HEIGHT);
    }

    private boolean inside(double x, double y, int rx, int ry, int rw, int rh) {
        return viewport().inside(x, y, rx, ry, rw, rh);
    }

    private static List<Component> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private static List<String> wrap(Font font, String text, int width, int maxLines) {
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            current.append(text.charAt(i));
            if (font.width(current.toString()) >= width) {
                lines.add(current.toString());
                current.setLength(0);
                if (lines.size() >= maxLines) {
                    return lines;
                }
            }
        }
        if (!current.isEmpty() && lines.size() < maxLines) {
            lines.add(current.toString());
        }
        return lines;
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
}
