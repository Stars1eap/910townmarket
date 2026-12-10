package com.starsleap.townmarket;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

final class SealedBookCaseItem extends Item {
    SealedBookCaseItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer buyer)) return InteractionResult.SUCCESS;
        var registry = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        int roll = buyer.getRandom().nextInt(100);
        var key = roll < 10 ? Enchantments.EFFICIENCY : roll < 35 ? Enchantments.UNBREAKING : Enchantments.BINDING_CURSE;
        var book = new ItemStack(Items.ENCHANTED_BOOK);
        var enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(registry.getOrThrow(key), roll < 10 ? 6 : roll < 35 ? 3 : 1);
        book.set(DataComponents.STORED_ENCHANTMENTS, enchantments.toImmutable());
        buyer.getItemInHand(hand).shrink(1);
        buyer.getInventory().add(book);
        if (!book.isEmpty()) buyer.drop(book, false, Prediction.SERVER_ONLY);
        buyer.sendSystemMessage(Component.translatable("message.townmarket910.sealed_book_case.open"));
        return InteractionResult.SUCCESS_SERVER;
    }
}
