package com.starsleap.townmarket;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Supplier;

/** Friend recipes preserve their IDs but only match in an opted-in server world. */
record FriendRecipe(ShapelessRecipe delegate) implements CraftingRecipe {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(
            Registries.RECIPE_SERIALIZER, TownMarketMod.MOD_ID
    );
    private static final Supplier<RecipeSerializer<FriendRecipe>> SERIALIZER = SERIALIZERS.register(
            "friend_shapeless", () -> new RecipeSerializer<>(
                    ShapelessRecipe.MAP_CODEC.xmap(FriendRecipe::new, FriendRecipe::delegate),
                    ShapelessRecipe.STREAM_CODEC.map(FriendRecipe::new, FriendRecipe::delegate)
            )
    );

    static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return (level instanceof net.minecraft.server.level.ServerLevel server && SpecialFriend.enabledIn(server.getServer())) && delegate.matches(input, level);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return delegate.assemble(input);
    }

    @Override
    public RecipeSerializer<FriendRecipe> getSerializer() {
        return SERIALIZER.get();
    }

    @Override
    public CraftingBookCategory category() {
        return delegate.category();
    }

    @Override
    public boolean showNotification() {
        return delegate.showNotification();
    }

    @Override
    public String group() {
        return delegate.group();
    }

    @Override
    public PlacementInfo placementInfo() {
        return delegate.placementInfo();
    }

    @Override
    public List<RecipeDisplay> display() {
        return delegate.display();
    }
}
