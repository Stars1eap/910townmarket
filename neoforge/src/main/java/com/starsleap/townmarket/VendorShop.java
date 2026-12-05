package com.starsleap.townmarket;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

final class VendorShop {
    private static final List<Item> STARTER_GOODS = List.of(
            Blocks.OAK_LOG.asItem(),
            Blocks.OAK_PLANKS.asItem(),
            Blocks.COBBLESTONE.asItem(),
            Blocks.STONE.asItem(),
            Items.COAL,
            Items.RAW_IRON,
            Items.RAW_COPPER,
            Items.IRON_INGOT,
            Items.APPLE
    );

    private VendorShop() {
    }

    static int size() {
        return STARTER_GOODS.size();
    }

    static Item item(int index) {
        return index < 0 || index >= STARTER_GOODS.size()
                ? Items.AIR
                : STARTER_GOODS.get(index);
    }

    static ItemStack stack(int index) {
        Item item = item(index);
        return item == Items.AIR ? ItemStack.EMPTY : item.getDefaultInstance();
    }

    static String id(int index) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item(index));
        return id == null ? "" : id.toString();
    }
}
