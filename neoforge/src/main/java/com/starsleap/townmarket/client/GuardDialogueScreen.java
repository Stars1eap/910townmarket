package com.starsleap.townmarket.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.starsleap.townmarket.TownMarketMenu;
import com.starsleap.townmarket.TownMarketMod;
import com.starsleap.townmarket.TownResident;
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

import static com.starsleap.townmarket.client.TownUi.*;

public final class GuardDialogueScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int WIDTH = 520;
    private static final int HEIGHT = 328;
    private static final int HEADER = 43;
    private static final int CONTENT_X = 129;
    private static final int CONTENT_RIGHT = WIDTH - 12;
    private static final int DIALOGUE_TOP = 54;
    private static final int DIALOGUE_BOTTOM = 162;
    private static final int TEXT_LEFT = CONTENT_X + 14;
    private static final int TEXT_WIDTH = CONTENT_RIGHT - TEXT_LEFT - 15;
    private static final int OPTION_TOP = 187;
    private static final int OPTION_BOTTOM = 303;
    private static final int OPTION_WIDTH = CONTENT_RIGHT - CONTENT_X - 9;
    private static final int BODY_LINE_HEIGHT = 13;
    private static final int OPTION_LINE_HEIGHT = 11;
    private static final int OPTION_HEIGHT = OPTION_BOTTOM - OPTION_TOP;
    private static final int CLOSE_X = WIDTH - 68;
    private static final int CLOSE_Y = 11;
    private static final int CLOSE_WIDTH = 56;
    private static final int CLOSE_HEIGHT = 21;
    private final Identifier portrait;
    private final String context;
    private final String fallbackSpeaker;
    private UiViewport viewport;
    private final long openedAt = System.currentTimeMillis();
    private long replyAt = openedAt;
    private long chosenAt;
    private int pressedSlot = -1;
    private ItemStack lastDialogue = ItemStack.EMPTY;
    private int bodyScroll;
    private int optionScroll;
    private int keyboardSlot = -1;

    public GuardDialogueScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        String menuTitle = title.getString();
        boolean procurement = menuTitle.equals("townmarket910:procurement");
        boolean vendorDialogue = menuTitle.contains("vendor") || procurement;
        boolean residentDialogue = menuTitle.contains("resident");
        int separator = menuTitle.indexOf('|');
        String role = separator < 0 ? "" : menuTitle.substring(separator + 1);
        String name = vendorDialogue ? "vendor" : residentDialogue
                ? residentPortrait(role)
                : role.matches("patrol|(?:archer|guard)(?:_[1-3])?") ? role : "guard";
        portrait = Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "textures/gui/portraits/" + name + ".png");
        context = procurement ? "910 菜市场 · 城镇采购"
                : vendorDialogue || residentDialogue ? "910 菜市场 · 对话" : name.equals("patrol") ? "910菜市场巡逻队 · 对话" : "910 守备队 · 对话";
        fallbackSpeaker = vendorDialogue ? "阿玖" : residentDialogue ? "镇民" : name.startsWith("archer") ? "弓卫" : "守卫";
    }

    private static String residentPortrait(String role) {
        return switch (role) {
            case "innkeeper", "blacksmith", "gatekeeper", "baker", "gardener", "quartermaster", "priest", "clerk",
                 "captain", "steward", "airship", "guildmaster", "fisher" -> role;
            default -> {
                for (int variant = 0; variant < TownResident.VARIANT_COUNT; variant++) {
                    if (role.equals("resident_" + variant)) {
                        yield role;
                    }
                }
                yield "resident";
            }
        };
    }

    @Override
    protected void init() {
        super.init();
        viewport = UiViewport.fit(width, height, WIDTH, HEIGHT);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        double x = viewport.toVirtualX(mouseX);
        double y = viewport.toVirtualY(mouseY);
        Font font = minecraft.font;
        ItemStack dialogue = dialogue();
        List<Option> options = options(font);

        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        frame(graphics, 0, 0, WIDTH, HEIGHT, HEADER, true, openedAt);
        seal(graphics, 12, 8, 26);
        graphics.text(font, context, 44, 17, TEXT, false);
        button(graphics, font, "关闭", CLOSE_X, CLOSE_Y, CLOSE_WIDTH, CLOSE_HEIGHT, overClose(x, y), false, true);

        drawSpeaker(graphics, font, dialogue);
        drawDialogue(graphics, font, dialogue);
        graphics.text(font, "回应", CONTENT_X + 2, OPTION_TOP - 14, GOLD, false);
        graphics.fill(CONTENT_X + 27, OPTION_TOP - 10, CONTENT_RIGHT - 1, OPTION_TOP - 9, DARK_LINE);
        drawOptions(graphics, font, options, x, y);
        if (!options.isEmpty()) {
            String hint = "↑ / ↓ 选择   ·   回车确认";
            graphics.text(font, hint, CONTENT_RIGHT - font.width(hint), HEIGHT - 17, MUTED, false);
        }
        graphics.pose().popMatrix();
    }

    private void drawSpeaker(GuiGraphicsExtractor graphics, Font font, ItemStack dialogue) {
        int left = 12;
        int top = DIALOGUE_TOP;
        int width = CONTENT_X - left - 9;
        int height = OPTION_BOTTOM - top;
        card(graphics, left, top, width, height, DARK_PANEL, DARK_LINE);
        graphics.fill(left + 3, top + 1, left + width - 3, top + 2, COPPER);
        int artWidth = 78;
        int artHeight = 136;
        int artX = left + (width - artWidth) / 2;
        int artY = top + 12;
        card(graphics, artX - 2, artY - 2, artWidth + 4, artHeight + 4, INDIGO, COPPER);
        graphics.blit(portrait, artX, artY, artX + artWidth, artY + artHeight, 0, 1, 0, 1);
        int lineY = artY + artHeight + 14;
        String name = dialogue.isEmpty() ? fallbackSpeaker : dialogue.getHoverName().getString().split(" · ", 2)[0];
        List<FormattedCharSequence> lines = font.split(Component.literal(name), width - 12);
        for (int index = 0; index < Math.min(lines.size(), 2); index++) {
            FormattedCharSequence line = lines.get(index);
            graphics.text(font, line, left + (width - font.width(line)) / 2, lineY + index * 12, TEXT, false);
        }
        graphics.fill(left + 17, top + height - 52, left + width - 17, top + height - 51, DARK_LINE);
        seal(graphics, left + (width - 24) / 2, top + height - 44, 24);
    }

    private void drawDialogue(GuiGraphicsExtractor graphics, Font font, ItemStack stack) {
        card(graphics, CONTENT_X, DIALOGUE_TOP, CONTENT_RIGHT - CONTENT_X, DIALOGUE_BOTTOM - DIALOGUE_TOP,
                PAPER_LIGHT, PAPER_LINE);
        graphics.fill(CONTENT_X + 1, DIALOGUE_TOP + 5, CONTENT_X + 3, DIALOGUE_BOTTOM - 5, COPPER);
        if (stack.isEmpty()) {
            return;
        }
        List<DialogueLine> lines = dialogueLines(font, stack);
        int capacity = bodyCapacity();
        bodyScroll = Math.clamp(bodyScroll, 0, Math.max(0, lines.size() - capacity));
        float reveal = UiMotion.fadeIn(replyAt, 190L);
        for (int index = 0; index < Math.min(capacity, lines.size() - bodyScroll); index++) {
            DialogueLine line = lines.get(bodyScroll + index);
            graphics.text(font, line.text(), TEXT_LEFT, DIALOGUE_TOP + 10 + index * BODY_LINE_HEIGHT,
                    UiMotion.blend(MUTED_INK, line.heading() ? BUY_INK : INK, reveal), false);
        }
        drawScrollbar(graphics, CONTENT_RIGHT - 7, DIALOGUE_TOP + 7, DIALOGUE_BOTTOM - DIALOGUE_TOP - 14,
                lines.size(), capacity, bodyScroll, PAPER_SHADE, COPPER);
    }

    private void drawOptions(GuiGraphicsExtractor graphics, Font font, List<Option> options, double x, double y) {
        graphics.enableScissor(CONTENT_X, OPTION_TOP, CONTENT_RIGHT, OPTION_BOTTOM);
        int top = OPTION_TOP - optionScroll;
        for (Option option : options) {
            int height = option.height() - 3;
            if (top + height > OPTION_TOP && top < OPTION_BOTTOM) {
                boolean hover = overOption(x, y, top, height);
                boolean focused = option.slot() == keyboardSlot;
                boolean active = hover || focused;
                float clickFlash = option.slot() == pressedSlot ? 1.0F - UiMotion.fadeIn(chosenAt, 220L) : 0.0F;
                int body = UiMotion.blend(active ? INDIGO_HOVER : DARK_PANEL, COPPER, clickFlash * 0.55F);
                card(graphics, CONTENT_X, top, OPTION_WIDTH, height, body, active ? GOLD : DARK_LINE);
                if (active) {
                    int edge = focused ? UiMotion.blend(COPPER, GOLD, UiMotion.pulse(1550L)) : GOLD;
                    graphics.fill(CONTENT_X + 1, top + 3, CONTENT_X + 3, top + height - 3, edge);
                    drawChevron(graphics, CONTENT_X + OPTION_WIDTH - 13, top + (height - 7) / 2, edge);
                }
                if (hover) {
                    actionCursor(graphics, true);
                }
                graphics.item(option.stack(), CONTENT_X + 8, top + 6);
                int lineY = top + 6;
                for (FormattedCharSequence line : option.title()) {
                    graphics.text(font, line, CONTENT_X + 31, lineY, active ? GOLD : TEXT, false);
                    lineY += OPTION_LINE_HEIGHT;
                }
                for (FormattedCharSequence line : option.details()) {
                    graphics.text(font, line, CONTENT_X + 31, lineY, MUTED, false);
                    lineY += OPTION_LINE_HEIGHT;
                }
            }
            top += option.height();
        }
        graphics.disableScissor();
        drawScrollbar(graphics, CONTENT_RIGHT - 4, OPTION_TOP, OPTION_HEIGHT,
                optionHeight(options), OPTION_HEIGHT, optionScroll, DARK_LINE, GOLD);
    }

    private static void drawChevron(GuiGraphicsExtractor graphics, int x, int y, int color) {
        graphics.fill(x, y, x + 1, y + 1, color);
        graphics.fill(x + 1, y + 1, x + 2, y + 2, color);
        graphics.fill(x + 2, y + 2, x + 3, y + 3, color);
        graphics.fill(x + 3, y + 3, x + 4, y + 4, color);
        graphics.fill(x + 2, y + 4, x + 3, y + 5, color);
        graphics.fill(x + 1, y + 5, x + 2, y + 6, color);
        graphics.fill(x, y + 6, x + 1, y + 7, color);
    }

    private static boolean overClose(double x, double y) {
        return inside(x, y, CLOSE_X, CLOSE_Y, CLOSE_WIDTH, CLOSE_HEIGHT);
    }

    private static boolean overOption(double x, double y, int top, int height) {
        return inside(x, y, CONTENT_X, OPTION_TOP, OPTION_WIDTH, OPTION_HEIGHT)
                && inside(x, y, CONTENT_X, top, OPTION_WIDTH, height);
    }

    private List<DialogueLine> dialogueLines(Font font, ItemStack stack) {
        List<DialogueLine> result = new ArrayList<>();
        if (stack.isEmpty()) {
            return result;
        }
        for (FormattedCharSequence line : font.split(Component.literal(stack.getHoverName().getString()), TEXT_WIDTH)) {
            result.add(new DialogueLine(line, true));
        }
        for (Component paragraph : lore(stack)) {
            for (FormattedCharSequence line : font.split(Component.literal(paragraph.getString()), TEXT_WIDTH)) {
                result.add(new DialogueLine(line, false));
            }
        }
        return result;
    }

    private List<Option> options(Font font) {
        List<Option> result = new ArrayList<>();
        int textWidth = OPTION_WIDTH - 49;
        for (int slot = 10; slot <= 27; slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (stack.isEmpty()) {
                continue;
            }
            List<FormattedCharSequence> title = font.split(Component.literal(stack.getHoverName().getString()), textWidth);
            List<FormattedCharSequence> details = new ArrayList<>();
            for (Component paragraph : lore(stack)) {
                details.addAll(font.split(Component.literal(paragraph.getString()), textWidth));
            }
            int height = Math.max(30, 14 + (title.size() + details.size()) * OPTION_LINE_HEIGHT);
            result.add(new Option(slot, stack, title, details, height));
        }
        if (title.getString().equals("townmarket910:dialogue_vendor")) {
            // The opening ledger and reply continuations take precedence over shopping and back.
            result.sort(java.util.Comparator.comparingInt(option -> switch (option.slot()) {
                case 18, 22, 24 -> 0;
                default -> 1;
            }));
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
            pressedSlot = -1;
        }
        return stack;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        double x = viewport.toVirtualX(event.x());
        double y = viewport.toVirtualY(event.y());
        if (overClose(x, y)) {
            onClose();
            return true;
        }
        if (inside(x, y, CONTENT_X, OPTION_TOP, OPTION_WIDTH, OPTION_HEIGHT)) {
            List<Option> options = options(minecraft.font);
            int top = OPTION_TOP - optionScroll;
            for (Option option : options) {
                if (overOption(x, y, top, option.height() - 3)) {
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
        pressedSlot = slot;
        chosenAt = System.currentTimeMillis();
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

    private record DialogueLine(FormattedCharSequence text, boolean heading) {
    }

    private record Option(int slot, ItemStack stack, List<FormattedCharSequence> title,
                          List<FormattedCharSequence> details, int height) {
    }
}
