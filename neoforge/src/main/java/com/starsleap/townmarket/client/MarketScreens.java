package com.starsleap.townmarket.client;

import com.starsleap.townmarket.ModMenus;
import com.starsleap.townmarket.TownMarketMenu;
import com.starsleap.townmarket.TownMarketMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

@EventBusSubscriber(modid = TownMarketMod.MOD_ID, value = Dist.CLIENT)
public final class MarketScreens {
    private MarketScreens() {
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        try {
            Class<?> constructorType = Class.forName(
                    "net.minecraft.client.gui.screens.MenuScreens$ScreenConstructor"
            );
            Object constructor = Proxy.newProxyInstance(
                    constructorType.getClassLoader(),
                    new Class<?>[]{constructorType},
                    (proxy, method, args) -> {
                        if (method.getDeclaringClass() == Object.class) {
                            return switch (method.getName()) {
                                case "equals" -> proxy == args[0];
                                case "hashCode" -> System.identityHashCode(proxy);
                                case "toString" -> "TownMarketScreenConstructor";
                                default -> null;
                            };
                        }
                        if ("create".equals(method.getName())) {
                            return createScreen(
                                    (TownMarketMenu) args[0],
                                    (Inventory) args[1],
                                    (Component) args[2]
                            );
                        }
                        if ("fromPacket".equals(method.getName())) {
                            Component title = (Component) args[0];
                            MenuType<?> type = (MenuType<?>) args[1];
                            Minecraft minecraft = (Minecraft) args[2];
                            int id = (Integer) args[3];
                            if (minecraft.player == null) {
                                return null;
                            }
                            TownMarketMenu menu = (TownMarketMenu) type.create(
                                    id,
                                    minecraft.player.getInventory()
                            );
                            Screen screen = createScreen(
                                    menu,
                                    minecraft.player.getInventory(),
                                    title
                            );
                            minecraft.player.containerMenu = ((MenuAccess<?>) screen).getMenu();
                            minecraft.gui.setScreen(screen);
                            return null;
                        }
                        return null;
                    }
            );
            Method register = RegisterMenuScreensEvent.class.getMethod(
                    "register",
                    net.minecraft.world.inventory.MenuType.class,
                    constructorType
            );
            register.invoke(event, ModMenus.MARKET.get(), constructor);
        } catch (ReflectiveOperationException | IllegalArgumentException exception) {
            throw new IllegalStateException("Could not register 910 market screen", exception);
        }
    }

    static Screen createScreen(
            TownMarketMenu menu,
            Inventory inventory,
            Component title
    ) {
        String value = title.getString();
        if (value.equals("910菜市场 · AE 仓库")) {
            return new AeWarehouseScreen(menu, inventory, title);
        }
        if (value.startsWith("910菜市场 · 团队管理")) {
            return new TeamManageScreen(menu, inventory, title);
        }
        if (value.startsWith("910菜市场 · 欢迎")) {
            return new TeamSetupScreen(menu, inventory, title);
        }
        if (value.startsWith("910管理员 · 团队余额输入")) {
            return new AdminAmountScreen(menu, inventory, title);
        }
        if (value.startsWith("910菜市场使用指南")) {
            return new GuideScreen(menu, inventory, title);
        }
        if (value.equals("townmarket910:people_journal")) {
            return new TownPeopleScreen(menu, inventory, title);
        }
        if (value.equals("townmarket910:town_journal") || value.equals("townmarket910:terminal_home")) {
            return new TownJournalScreen(menu, inventory, title);
        }
        if (value.equals("townmarket910:procurement")
                || value.startsWith("townmarket910:dialogue_guard")
                || value.startsWith("townmarket910:dialogue_vendor")
                || value.startsWith("townmarket910:dialogue_resident")) {
            return new GuardDialogueScreen(menu, inventory, title);
        }
        if (value.startsWith("townmarket910:vendor_shop")
                || value.startsWith("townmarket910:vendor_contribute")
                || value.startsWith("townmarket910:vendor_salvage")) {
            return new VendorScreen(menu, inventory, title);
        }
        if (value.startsWith("910菜市场 · 阶段任务")
                || value.startsWith("910菜市场 · 团队阶段")) {
            return new StageMapScreen(menu, inventory, title);
        }
        return new MarketScreen(menu, inventory, title);
    }
}
