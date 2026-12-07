package com.starsleap.townmarket;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Supplier;

/** The original shaped recipe remains available in worlds using the legacy market. */
record TerminalAssemblyRecipe(ShapedRecipe delegate) implements CraftingRecipe {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(
            Registries.RECIPE_SERIALIZER, TownMarketMod.MOD_ID
    );
    private static final Supplier<RecipeSerializer<TerminalAssemblyRecipe>> SERIALIZER = SERIALIZERS.register(
            "terminal_assembly", () -> new RecipeSerializer<>(
                    ShapedRecipe.MAP_CODEC.xmap(TerminalAssemblyRecipe::new, TerminalAssemblyRecipe::delegate),
                    ShapedRecipe.STREAM_CODEC.map(TerminalAssemblyRecipe::new, TerminalAssemblyRecipe::delegate)
            )
    );

    static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return (level.isClientSide() || !TownMarketMod.procurementEnabled()) && delegate.matches(input, level);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return delegate.assemble(input);
    }

    @Override
    public RecipeSerializer<TerminalAssemblyRecipe> getSerializer() {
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
