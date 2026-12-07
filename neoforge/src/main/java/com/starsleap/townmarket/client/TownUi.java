package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;

final class TownUi {
    static final int INK = 0xFF24283E;
    static final int MUTED_INK = 0xFF595469;
    static final int GOLD = 0xFFF0C785;
    static final int COPPER = 0xFFA87343;
    static final int TEXT = 0xFFFFEDD0;
    static final int MUTED = 0xFFC3C6DB;
    static final int INDIGO = 0xFF2B3455;
    static final int INDIGO_HOVER = 0xFF424F78;
    static final int DARK = 0xFF191E34;
    static final int DARK_PANEL = 0xFF212841;
    static final int DARK_LINE = 0xFF444B69;
    static final int PAPER = 0xFFF3EBDC;
    static final int PAPER_LIGHT = 0xFFFFF9EF;
    static final int PAPER_SHADE = 0xFFEAE0CE;
    static final int PAPER_LINE = 0xFFD1BC9E;
    static final int SELECTED = 0xFFE5E5F0;
    static final int SHADOW = 0xFF0D101D;
    static final int BRONZE_INK = 0xFF75502D;
    static final int BUY_INK = 0xFF293B68;
    private static final Identifier SEAL = art("seal");
    private static final Identifier ROOFS = art("roofs");

    private TownUi() {
    }

    static Identifier art(String name) {
        return Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "textures/gui/town/" + name + ".png");
    }

    static void frame(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
                      int headerHeight, boolean dark, long openedAt) {
        float reveal = UiMotion.fadeIn(openedAt, 245);
        graphics.fill(x - 3, y + 2, x + width + 3, y + height + 5, UiMotion.alpha(SHADOW, 0.54F * reveal));
        graphics.fill(x, y, x + width, y + height, dark ? DARK_LINE : PAPER_LINE);
        graphics.fillGradient(x + 1, y + 1, x + width - 1, y + height - 1,
                dark ? DARK_PANEL : PAPER_LIGHT, dark ? DARK : PAPER);
        graphics.fillGradient(x + 1, y + 1, x + width - 1, y + headerHeight,
                0xFF303A60, 0xFF192039);
        int relief = Math.min(width / 2, headerHeight * 5);
        graphics.blit(ROOFS, x + width - relief - 1, y + 1, x + width - 1, y + headerHeight,
                0, 1, 0, 1);
        graphics.fill(x + 2, y + headerHeight, x + width - 2, y + headerHeight + 1, COPPER);
        graphics.fill(x + 2, y + headerHeight, x + 2 + Math.round((width - 4) * reveal), y + headerHeight + 1, GOLD);
        UiMotion.headerGlint(graphics, x + 2, y + headerHeight, width - 4, openedAt);
        for (int corner : new int[]{x + 3, x + width - 8}) {
            graphics.fill(corner, y + 3, corner + 5, y + 4, COPPER);
            graphics.fill(corner, y + height - 5, corner + 5, y + height - 4, COPPER);
        }
    }

    static void seal(GuiGraphicsExtractor graphics, int x, int y, int size) {
        graphics.blit(SEAL, x, y, x + size, y + size, 0, 1, 0, 1);
    }

    static void card(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int body, int border) {
        graphics.fill(x, y + 1, x + width, y + height - 1, border);
        graphics.fill(x + 1, y, x + width - 1, y + height, border);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, body);
    }

    static void button(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
                       boolean hover, boolean primary, boolean enabled) {
        int background = !enabled ? DARK_PANEL : primary ? (hover ? 0xFFFFDC9B : GOLD)
                : hover ? INDIGO_HOVER : INDIGO;
        int edge = !enabled ? DARK_LINE : primary || hover ? COPPER : 0xFF697193;
        card(graphics, x, y, width, height, background, edge);
        if (hover) {
            actionCursor(graphics, enabled);
            if (enabled) {
                graphics.fill(x + 3, y + 1, x + width - 3, y + 2, primary ? PAPER_LIGHT : GOLD);
            }
        }
    }

    static void button(GuiGraphicsExtractor graphics, Font font, String label, int x, int y, int width,
                       int height, boolean hover, boolean primary, boolean enabled) {
        button(graphics, x, y, width, height, hover, primary, enabled);
        int color = !enabled ? MUTED : primary ? INK : TEXT;
        String text = trim(font, label, width - 8);
        graphics.text(font, text, x + (width - font.width(text)) / 2, y + (height - font.lineHeight) / 2, color, false);
    }

    static void actionCursor(GuiGraphicsExtractor graphics, boolean enabled) {
        graphics.requestCursor(enabled ? CursorTypes.POINTING_HAND : CursorTypes.NOT_ALLOWED);
    }

    static void section(GuiGraphicsExtractor graphics, Font font, String label, int x, int y, int width) {
        graphics.fill(x, y + 1, x + 2, y + 8, COPPER);
        graphics.text(font, label, x + 6, y, MUTED_INK, false);
        int ruleX = x + 12 + font.width(label);
        if (ruleX < x + width) {
            graphics.fill(ruleX, y + 5, x + width, y + 6, PAPER_LINE);
        }
    }

    static void itemTile(GuiGraphicsExtractor graphics, ItemStack stack, Font font, int x, int y, int size,
                         boolean hover, boolean selected, boolean enabled) {
        int border = selected || hover && enabled ? COPPER : PAPER_LINE;
        int body = selected || hover && enabled ? SELECTED : stack.isEmpty() ? PAPER_SHADE : PAPER_LIGHT;
        card(graphics, x, y, size, size, body, border);
        if (!stack.isEmpty()) {
            graphics.item(stack, x + (size - 16) / 2, y + (size - 16) / 2 - 2);
            String count = Integer.toString(stack.getCount());
            graphics.text(font, count, x + size - 4 - font.width(count), y + size - 11,
                    enabled ? INK : MUTED_INK, false);
            if (hover) {
                actionCursor(graphics, enabled);
            }
        }
    }

    static String trim(Font font, String value, int width) {
        if (font.width(value) <= width) {
            return value;
        }
        return width < font.width("…") ? "" : font.plainSubstrByWidth(value, width - font.width("…")) + "…";
    }

    static boolean inside(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    static final class TradeTicket {
        private static final int WIDTH = 330;
        private static final int HEIGHT = 178;
        private static final int INSET = 12;
        private static final int ACTION_Y = 145;
        private static final int QUANTITY_Y = 111;
        private static final int QUANTITY_GAP = 4;
        private final int x;
        private final int y;
        private final int screenWidth;
        private final int screenHeight;

        TradeTicket(int screenWidth, int screenHeight) {
            this.screenWidth = screenWidth;
            this.screenHeight = screenHeight;
            x = (screenWidth - WIDTH) / 2;
            y = (screenHeight - HEIGHT) / 2;
        }

        void draw(GuiGraphicsExtractor graphics, Font font, long openedAt, ItemStack stack, String itemLabel,
                  String heading, String price, String detail, int quantity, int maximum, List<String> adjustments,
                  String confirmLabel, double mouseX, double mouseY) {
            graphics.nextStratum();
            float reveal = UiMotion.fadeIn(openedAt, 170);
            graphics.fill(0, 0, screenWidth, screenHeight, UiMotion.alpha(SHADOW, 0.69F * reveal));
            frame(graphics, x, y, WIDTH, HEIGHT, 34, false, openedAt);
            seal(graphics, x + INSET, y + 6, 23);
            graphics.text(font, heading, x + 41, y + 13, TEXT, false);

            card(graphics, x + INSET, y + 43, 26, 25, PAPER_SHADE, PAPER_LINE);
            graphics.item(stack, x + INSET + 5, y + 47);
            graphics.text(font, trim(font, itemLabel, WIDTH - 55), x + 44, y + 44, INK, false);
            graphics.text(font, trim(font, price, WIDTH - 55), x + 44, y + 57, BRONZE_INK, false);
            int lineY = y + 72;
            for (var line : font.split(Component.literal(detail), WIDTH - 2 * INSET)) {
                if (lineY >= y + (adjustments.isEmpty() ? 131 : 94)) {
                    break;
                }
                graphics.text(font, line, x + INSET, lineY, MUTED_INK, false);
                lineY += 11;
            }

            if (!adjustments.isEmpty()) {
                graphics.text(font, "数量 " + quantity + " / " + maximum, x + INSET, y + 98, BUY_INK, false);
                int step = quantityWidth(adjustments.size());
                for (int index = 0; index < adjustments.size(); index++) {
                    int left = quantityX(index, step);
                    boolean hover = inside(mouseX, mouseY, left, y + QUANTITY_Y, step, 21);
                    boolean enabled = index < 2 ? quantity > 1 : quantity < maximum;
                    button(graphics, font, adjustments.get(index), left, y + QUANTITY_Y, step, 21, hover, false, enabled);
                }
            }
            graphics.fill(x + INSET, y + 138, x + WIDTH - INSET, y + 139, PAPER_LINE);
            button(graphics, font, "取消", x + INSET, y + ACTION_Y, 73, 22, cancelAt(mouseX, mouseY), false, true);
            button(graphics, font, confirmLabel, x + WIDTH - INSET - 114, y + ACTION_Y, 114, 22,
                    confirmAt(mouseX, mouseY), true, true);
        }

        int quantityAt(double mouseX, double mouseY, int count) {
            int width = quantityWidth(count);
            for (int index = 0; index < count; index++) {
                if (inside(mouseX, mouseY, quantityX(index, width), y + QUANTITY_Y, width, 21)) {
                    return index;
                }
            }
            return -1;
        }

        boolean cancelAt(double mouseX, double mouseY) {
            return inside(mouseX, mouseY, x + INSET, y + ACTION_Y, 73, 22);
        }

        boolean confirmAt(double mouseX, double mouseY) {
            return inside(mouseX, mouseY, x + WIDTH - INSET - 114, y + ACTION_Y, 114, 22);
        }

        boolean contains(double mouseX, double mouseY) {
            return inside(mouseX, mouseY, x, y, WIDTH, HEIGHT);
        }

        private int quantityX(int index, int width) {
            return x + INSET + index * (width + QUANTITY_GAP);
        }

        private static int quantityWidth(int count) {
            return (WIDTH - 2 * INSET - QUANTITY_GAP * (count - 1)) / count;
        }
    }
}
