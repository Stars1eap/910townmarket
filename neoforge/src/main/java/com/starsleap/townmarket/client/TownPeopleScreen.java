package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

import static com.starsleap.townmarket.client.TownUi.*;

final class TownPeopleScreen extends AbstractContainerScreen<TownMarketMenu> {
    private static final int WIDTH = 404;
    private static final int HEIGHT = 335;
    private final long openedAt = net.minecraft.util.Util.getMillis();
    private UiViewport viewport;
    private int firstRow;

    TownPeopleScreen(TownMarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        viewport = UiViewport.fit(width, height, WIDTH, HEIGHT);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {}

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        var font = minecraft.font;
        graphics.pose().pushMatrix();
        graphics.pose().translate(viewport.originX(), viewport.originY());
        graphics.pose().scale(viewport.scale(), viewport.scale());
        frame(graphics, 0, 0, WIDTH, HEIGHT, 38, true, openedAt);
        seal(graphics, 12, 7, 25);
        graphics.text(font, "910 菜市场 · 城镇图鉴", 46, 16, TEXT, false);
        boolean closeHover = viewport.inside(mouseX, mouseY, 340, 9, 51, 21);
        button(graphics, font, "关闭", 340, 9, 51, 21, closeHover, false, true);
        ItemStack summary = menu.getSlot(0).getItem();
        card(graphics, 12, 43, 380, 43, PAPER_LIGHT, PAPER_LINE);
        graphics.item(summary, 19, 55);
        var details = lore(summary);
        for (int i = 0; i < details.size(); i++) {
            graphics.text(font, details.get(i), 43, 53 + 13 * i, INK, false);
        }
        for (int i = 1; i <= 18 && i + firstRow * 2 < 54; i++) {
            ItemStack entry = menu.getSlot(i + firstRow * 2).getItem();
            if (entry.isEmpty()) continue;
            int x = 12 + ((i - 1) % 2) * 192;
            int y = 92 + ((i - 1) / 2) * 25;
            card(graphics, x, y, 188, 22, PAPER_LIGHT, PAPER_LINE);
            graphics.item(entry, x + 4, y + 3);
            var value = lore(entry);
            Component label = entry.getHoverName();
            int labelWidth = value.isEmpty() ? 154 : 148 - font.width(value.getFirst());
            graphics.text(font, font.plainSubstrByWidth(label.getString(), labelWidth), x + 26, y + 7,
                    value.isEmpty() ? MUTED_INK : INK, false);
            if (!value.isEmpty()) {
                Component affinity = value.getFirst();
                graphics.text(font, affinity, x + 181 - font.width(affinity), y + 7,
                        BUY_INK, false);
            }
        }
        graphics.pose().popMatrix();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!viewport.inside(x, y, 12, 92, 380, 225)) return super.mouseScrolled(x, y, horizontal, vertical);
        int last = 53;
        while (last > 0 && menu.getSlot(last).getItem().isEmpty()) last--;
        firstRow = Math.clamp(firstRow - (int) Math.signum(vertical), 0, Math.max(0, (last + 1) / 2 - 9));
        return true;
    }

    private static List<Component> lore(ItemStack stack) {
        return stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (viewport.inside(event.x(), event.y(), 340, 9, 51, 21)) {
            onClose();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}
