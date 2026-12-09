package com.starsleap.townmarket.client;

import com.starsleap.townmarket.TownMarketMod;
import com.starsleap.townmarket.TownVisitPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = TownMarketMod.MOD_ID, value = Dist.CLIENT)
public final class TownVisitClient {
    private static final int BORDER = 0xB58A50;
    private static final int GOLD = 0xFFD478;
    private static final int IVORY = 0xFFF1CD;
    private static final String NOTICE = "message.townmarket910.enter_town";
    private static final FontDescription PAD = new FontDescription.Resource(
            Identifier.fromNamespaceAndPath(TownMarketMod.MOD_ID, "notice_padding"));
    private static boolean knownVendor;

    private TownVisitClient() {}

    @SubscribeEvent
    public static void registerPayload(RegisterClientPayloadHandlersEvent event) {
        event.register(TownVisitPayload.TYPE, (payload, context) -> {
            knownVendor = payload.knownVendor();
            if (payload.notice() != 0) showNotice(payload.notice());
        });
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        knownVendor = false;
    }

    @SubscribeEvent
    public static void onInventoryInit(ScreenEvent.Init.Post event) {
        if (!knownVendor || !(event.getScreen() instanceof InventoryScreen inventory)) return;
        int right = inventory.getLeftPos() + inventory.getImageWidth() + 5;
        int x = right + 61 <= inventory.width ? right : inventory.width / 2 - 30;
        int y = x == right ? inventory.getTopPos() + 4 : Math.max(0, inventory.getTopPos() - 22);
        event.addListener(Button.builder(Component.translatable("gui.townmarket910.people_journal"), button -> {
            var connection = Minecraft.getInstance().getConnection();
            if (connection != null) connection.sendCommand("910 townmarket contacts");
        }).bounds(x, y, 60, 20).build());
    }

    private static void showNotice(int notice) {
        var minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        int chatWidth = (int) (ChatComponent.getWidth(minecraft.options.chatWidth().get())
                / minecraft.gui.hud.getChat().getScale());
        int width = Math.max(30, Math.min(chatWidth - 5, 252));
        List<NoticeLine> rows = new ArrayList<>();
        addRows(rows, font, width, NOTICE + ".notice", GOLD, false);
        addRows(rows, font, width, NOTICE + ".name", GOLD, true);
        addRows(rows, font, width, NOTICE, IVORY, false);
        boolean gate = notice == TownVisitPayload.ENTER_GATE_REGISTRATION;
        if (gate || notice == TownVisitPayload.ENTER_UNREGISTERED) {
            addRows(rows, font, width, NOTICE + (gate ? ".register_gate" : ".register"), IVORY, false);
            addRows(rows, font, width, NOTICE + ".guard_warning", 0xFFAC83, false);
        } else {
            addRows(rows, font, width, NOTICE + ".rules", IVORY, false);
        }
        MutableComponent frame = horizontal(font, width, "╔", "╗");
        for (NoticeLine row : rows) {
            Component left = Component.literal("║ ").withColor(BORDER);
            Component right = Component.literal(" ║").withColor(BORDER);
            frame.append("\n").append(left).append(row.text()).append(space(
                    width - font.width(left) - font.width(row.text()) - font.width(right))).append(right);
        }
        frame.append("\n").append(horizontal(font, width, "╚", "╝"));
        minecraft.gui.hud.getChat().addServerSystemMessage(frame);
    }

    private static void addRows(List<NoticeLine> rows, Font font, int width, String key, int color, boolean bold) {
        String rest = Component.translatable(key).getString();
        int contentWidth = width - font.width("║  ║");
        while (!rest.isBlank()) {
            String row = font.plainSubstrByWidth(rest, Math.max(12, contentWidth - (bold ? 22 : 0)));
            if (row.isEmpty()) row = rest.substring(0, rest.offsetByCodePoints(0, 1));
            MutableComponent text = Component.literal(row).withColor(color);
            if (bold) text.withStyle(net.minecraft.ChatFormatting.BOLD);
            rows.add(new NoticeLine(text));
            rest = rest.substring(row.length()).stripLeading();
        }
    }

    private static MutableComponent horizontal(Font font, int width, String left, String right) {
        int inner = width - font.width(left) - font.width(right);
        int ruleWidth = Math.max(1, font.width("═"));
        return Component.literal(left + "═".repeat(Math.max(0, inner / ruleWidth))).withColor(BORDER)
                .append(space(inner % ruleWidth)).append(Component.literal(right).withColor(BORDER));
    }

    private static Component space(int pixels) {
        return Component.literal("".repeat(Math.max(0, pixels))).withStyle(style -> style.withFont(PAD));
    }

    private record NoticeLine(Component text) {}
}
