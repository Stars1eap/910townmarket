package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

public final class GuardDialogueScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int WIDTH = 520;
    private static final int HEIGHT = 316;
    private static final int CONTENT_X = 108;
    private static final int CONTENT_RIGHT = WIDTH - 14;
    private static final int DIALOGUE_TOP = 58;
    private static final int DIALOGUE_BOTTOM = 165;
    private static final int OPTION_TOP = 177;
    private static final int OPTION_BOTTOM = 298;
    private static final int BODY_LINE_HEIGHT = 13;
    private static final int OPTION_LINE_HEIGHT = 11;
    private static final int OPTION_HEIGHT = OPTION_BOTTOM - OPTION_TOP;
    private final boolean vendorDialogue;
    private final boolean residentDialogue;
    private final Identifier portrait;
    private final long openedAt = System.currentTimeMillis();
    private long replyAt = openedAt;
    private ItemStack lastDialogue = ItemStack.EMPTY;
    private int bodyScroll;
    private int optionScroll;
    private int keyboardSlot = -1;

    public GuardDialogueScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        String menuTitle = title.getString();
        vendorDialogue = menuTitle.contains("vendor");
        residentDialogue = menuTitle.contains("resident");
        int separator = menuTitle.indexOf('|');
        String role = separator < 0 ? "" : menuTitle.substring(separator + 1);
        String name = vendorDialogue ? "vendor" : !residentDialogue ? "guard" : switch (role) {
            case "innkeeper", "blacksmith", "gatekeeper", "baker", "gardener", "quartermaster", "priest", "clerk" -> role;
            case "captain" -> "guard";
            default -> "resident";
        };
        portrait = Identifier.fromNamespaceAndPath("townmarket910", "textures/gui/portraits/" + name + ".png");
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        UiViewport viewport = viewport();
        double x = viewport.toVirtualX(mouseX);
        double y = viewport.toVirtualY(mouseY);
        Font font = minecraft.font;
        ItemStack dialogue = dialogue();
        List<Option> options = options(font);
        float reveal = UiMotion.fadeIn(openedAt, 190L);

        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        graphics.fill(2, 3, WIDTH + 2, HEIGHT + 3, UiMotion.alpha(0xFF071411, 0.56F * reveal));
        graphics.fill(0, 0, WIDTH, HEIGHT, UiMotion.blend(0xFF14241F, 0xFF192C26, reveal));
        graphics.fillGradient(0, 0, WIDTH, 44, 0xFF1C4038, 0xFF142F29);
        UiMotion.headerGlint(graphics, 0, 43, WIDTH, openedAt);
        graphics.fill(0, 44, WIDTH, 45, 0xFFC29D5E);
        String context = vendorDialogue ? "阿玖 · 菜市街" : residentDialogue ? "910 镇民对话" : "910 守备队";
        graphics.text(font, context, 15, 17, 0xFFF4EAD6, false);
        boolean close = inside(x, y, 445, 11, 61, 22);
        graphics.fill(445, 11, 506, 33, close ? 0xFF46695A : 0xFF2D4F43);
        graphics.text(font, "关闭", 476 - font.width("关闭") / 2, 18, 0xFFF6F0E2, false);

        graphics.fillGradient(14, DIALOGUE_TOP, 96, 204, 0xFF2F4D3F, 0xFF22372E);
        graphics.blit(portrait, 19, DIALOGUE_TOP + 8, 91, DIALOGUE_TOP + 134, 0, 1, 0, 1);
        drawDialogue(graphics, font, dialogue);
        drawOptions(graphics, font, options, x, y);
        graphics.pose().popMatrix();
    }

    private void drawDialogue(GuiGraphicsExtractor graphics, Font font, ItemStack stack) {
        graphics.fill(CONTENT_X, DIALOGUE_TOP, CONTENT_RIGHT, DIALOGUE_BOTTOM, 0xFFF9F1E2);
        if (stack.isEmpty()) {
            return;
        }
        List<DialogueLine> lines = dialogueLines(font, stack);
        int capacity = bodyCapacity();
        bodyScroll = Math.clamp(bodyScroll, 0, Math.max(0, lines.size() - capacity));
        float reveal = UiMotion.fadeIn(replyAt, 175L);
        for (int index = 0; index < Math.min(capacity, lines.size() - bodyScroll); index++) {
            DialogueLine line = lines.get(bodyScroll + index);
            int ink = line.heading() ? 0xFF205347 : 0xFF484238;
            graphics.text(font, line.text(), CONTENT_X + 12, DIALOGUE_TOP + 10 + index * BODY_LINE_HEIGHT,
                    UiMotion.blend(0xFF9B977D, ink, reveal), false);
        }
        drawScrollbar(graphics, CONTENT_RIGHT - 7, DIALOGUE_TOP + 7, DIALOGUE_BOTTOM - DIALOGUE_TOP - 14,
                lines.size(), capacity, bodyScroll, 0xFFE1D3BC, 0xFF96764E);
    }

    private void drawOptions(GuiGraphicsExtractor graphics, Font font, List<Option> options, double x, double y) {
        graphics.enableScissor(CONTENT_X, OPTION_TOP, CONTENT_RIGHT, OPTION_BOTTOM);
        int top = OPTION_TOP - optionScroll;
        for (Option option : options) {
            int bottom = top + option.height() - 3;
            if (bottom > OPTION_TOP && top < OPTION_BOTTOM) {
                boolean hover = inside(x, y, CONTENT_X, OPTION_TOP, CONTENT_RIGHT - CONTENT_X - 11, OPTION_HEIGHT)
                        && inside(x, y, CONTENT_X, top, CONTENT_RIGHT - CONTENT_X - 11, option.height() - 3);
                boolean focused = option.slot() == keyboardSlot;
                graphics.fill(CONTENT_X, top, CONTENT_RIGHT - 11, bottom,
                        hover || focused ? 0xFF3A594A : 0xFF284238);
                if (hover || focused) {
                    graphics.fill(CONTENT_X, top, CONTENT_X + 2, bottom, 0xFFDFB67A);
                }
                graphics.item(option.stack(), CONTENT_X + 8, top + 5);
                int lineY = top + 5;
                for (FormattedCharSequence line : option.title()) {
                    graphics.text(font, line, CONTENT_X + 31, lineY, 0xFFF5ECD9, false);
                    lineY += OPTION_LINE_HEIGHT;
                }
                for (FormattedCharSequence line : option.details()) {
                    graphics.text(font, line, CONTENT_X + 31, lineY, 0xFFC6D7CA, false);
                    lineY += OPTION_LINE_HEIGHT;
                }
            }
            top += option.height();
        }
        graphics.disableScissor();
        drawScrollbar(graphics, CONTENT_RIGHT - 7, OPTION_TOP, OPTION_HEIGHT,
                optionHeight(options), OPTION_HEIGHT, optionScroll, 0xFF31483D, 0xFFC29D5E);
    }

    private List<DialogueLine> dialogueLines(Font font, ItemStack stack) {
        List<DialogueLine> result = new ArrayList<>();
        if (stack.isEmpty()) {
            return result;
        }
        int textWidth = CONTENT_RIGHT - CONTENT_X - 26;
        for (FormattedCharSequence line : font.split(Component.literal(stack.getHoverName().getString()), textWidth)) {
            result.add(new DialogueLine(line, true));
        }
        for (Component paragraph : lore(stack)) {
            for (FormattedCharSequence line : font.split(Component.literal(paragraph.getString()), textWidth)) {
                result.add(new DialogueLine(line, false));
            }
        }
        return result;
    }

    private List<Option> options(Font font) {
        List<Option> result = new ArrayList<>();
        int textWidth = CONTENT_RIGHT - CONTENT_X - 49;
        for (int slot = 10; slot <= 14; slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (stack.isEmpty()) {
                continue;
            }
            List<FormattedCharSequence> title = font.split(Component.literal(stack.getHoverName().getString()), textWidth);
            List<FormattedCharSequence> details = new ArrayList<>();
            for (Component paragraph : lore(stack)) {
                details.addAll(font.split(Component.literal(paragraph.getString()), textWidth));
            }
            int height = Math.max(29, 12 + (title.size() + details.size()) * OPTION_LINE_HEIGHT);
            result.add(new Option(slot, stack, title, details, height));
        }
        optionScroll = Math.clamp(optionScroll, 0, Math.max(0, optionHeight(result) - OPTION_HEIGHT));
        return result;
    }

    private ItemStack dialogue() {
        ItemStack stack = menu.getSlot(4).getItem();
        if (!ItemStack.matches(lastDialogue, stack)) {
            lastDialogue = stack.copy();
            replyAt = System.currentTimeMillis();
            bodyScroll = 0;
            optionScroll = 0;
            keyboardSlot = -1;
        }
        return stack;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        UiViewport viewport = viewport();
        double x = viewport.toVirtualX(event.x());
        double y = viewport.toVirtualY(event.y());
        if (inside(x, y, 445, 11, 61, 22)) {
            onClose();
            return true;
        }
        if (inside(x, y, CONTENT_X, OPTION_TOP, CONTENT_RIGHT - CONTENT_X - 11, OPTION_HEIGHT)) {
            int top = OPTION_TOP - optionScroll;
            for (Option option : options(minecraft.font)) {
                if (inside(x, y, CONTENT_X, top, CONTENT_RIGHT - CONTENT_X - 11, option.height() - 3)) {
                    return choose(option.slot());
                }
                top += option.height();
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0) {
            return false;
        }
        UiViewport viewport = viewport();
        double x = viewport.toVirtualX(mouseX);
        double y = viewport.toVirtualY(mouseY);
        int direction = scrollY > 0 ? -1 : 1;
        if (inside(x, y, CONTENT_X, DIALOGUE_TOP, CONTENT_RIGHT - CONTENT_X, DIALOGUE_BOTTOM - DIALOGUE_TOP)) {
            scrollBody(direction * 3);
            return true;
        }
        if (inside(x, y, CONTENT_X, OPTION_TOP, CONTENT_RIGHT - CONTENT_X, OPTION_HEIGHT)) {
            int total = optionHeight(options(minecraft.font));
            optionScroll = Math.clamp(optionScroll + direction * 28, 0, Math.max(0, total - OPTION_HEIGHT));
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            onClose();
            return true;
        }
        if (event.isConfirmation() && keyboardSlot >= 0) {
            return choose(keyboardSlot);
        }
        if (event.isUp() || event.isDown()) {
            return focusOption(event.isUp() ? -1 : 1);
        }
        if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN) {
            scrollBody(event.key() == InputConstants.KEY_PAGEUP ? -bodyCapacity() : bodyCapacity());
            return true;
        }
        return super.keyPressed(event);
    }

    private void scrollBody(int amount) {
        int total = dialogueLines(minecraft.font, dialogue()).size();
        bodyScroll = Math.clamp(bodyScroll + amount, 0, Math.max(0, total - bodyCapacity()));
    }

    private boolean focusOption(int direction) {
        List<Option> options = options(minecraft.font);
        if (options.isEmpty()) {
            return false;
        }
        int current = options.stream().map(Option::slot).toList().indexOf(keyboardSlot);
        int index = current < 0 ? (direction < 0 ? options.size() - 1 : 0)
                : Math.clamp(current + direction, 0, options.size() - 1);
        int top = 0;
        for (int row = 0; row < index; row++) {
            top += options.get(row).height();
        }
        Option focused = options.get(index);
        keyboardSlot = focused.slot();
        if (top < optionScroll || focused.height() >= OPTION_HEIGHT) {
            optionScroll = top;
        } else if (top + focused.height() > optionScroll + OPTION_HEIGHT) {
            optionScroll = top + focused.height() - OPTION_HEIGHT;
        }
        optionScroll = Math.clamp(optionScroll, 0, Math.max(0, optionHeight(options) - OPTION_HEIGHT));
        return true;
    }

    private boolean choose(int slot) {
        if (minecraft.gameMode == null || menu.getSlot(slot).getItem().isEmpty()) {
            return false;
        }
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, slot);
        return true;
    }

    private static int bodyCapacity() {
        return (DIALOGUE_BOTTOM - DIALOGUE_TOP - 16) / BODY_LINE_HEIGHT;
    }

    private static int optionHeight(List<Option> options) {
        return options.stream().mapToInt(Option::height).sum();
    }

    private static void drawScrollbar(GuiGraphicsExtractor graphics, int x, int y, int height,
                                      int total, int visible, int offset, int track, int color) {
        if (total <= visible) {
            return;
        }
        int thumb = Math.max(13, height * visible / total);
        int thumbY = y + (height - thumb) * offset / (total - visible);
        graphics.fill(x, y, x + 4, y + height, track);
        graphics.fill(x, thumbY, x + 4, thumbY + thumb, color);
    }

    private static List<Component> lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private static boolean inside(double x, double y, int rx, int ry, int rw, int rh) {
        return x >= rx && x < rx + rw && y >= ry && y < ry + rh;
    }

    private UiViewport viewport() {
        return UiViewport.fit(width, height, WIDTH, HEIGHT);
    }

    private record DialogueLine(FormattedCharSequence text, boolean heading) {
    }

    private record Option(int slot, ItemStack stack, List<FormattedCharSequence> title,
                          List<FormattedCharSequence> details, int height) {
    }

}
