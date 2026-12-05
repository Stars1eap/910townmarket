package com.starsleap.townmarket;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

@SuppressWarnings("this-escape")
public class TownMarketMenu extends AbstractContainerMenu {
    public static final int DISPLAY_SLOTS = 54;
    protected final SimpleContainer display;

    public TownMarketMenu(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        this(id, inventory, new SimpleContainer(DISPLAY_SLOTS));
    }

    protected TownMarketMenu(int id, Inventory inventory, SimpleContainer display) {
        super(ModMenus.MARKET.get(), id);
        this.display = display;
        for (int index = 0; index < DISPLAY_SLOTS; index++) {
            addSlot(new DisplaySlot(display, index, -10_000, -10_000));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player player) {
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return !player.isRemoved();
    }

    protected static ItemStack displayItem(SimpleContainer container, int slot) {
        return slot >= 0 && slot < container.getContainerSize()
                ? container.getItem(slot)
                : ItemStack.EMPTY;
    }

    private static final class DisplaySlot extends Slot {
        private DisplaySlot(net.minecraft.world.Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean allowModification(Player player) {
            return false;
        }

        @Override
        public boolean isHighlightable() {
            return false;
        }

        @Override
        public boolean isFake() {
            return true;
        }
    }
}
