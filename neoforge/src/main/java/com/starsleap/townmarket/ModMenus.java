package com.starsleap.townmarket;

import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(
            net.minecraft.core.registries.Registries.MENU,
            TownMarketMod.MOD_ID
    );
    public static final DeferredHolder<MenuType<?>, MenuType<TownMarketMenu>> MARKET =
            MENUS.register(
                    "market",
                    () -> IMenuTypeExtension.create(TownMarketMenu::new)
            );

    private ModMenus() {
    }

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
    }
}
