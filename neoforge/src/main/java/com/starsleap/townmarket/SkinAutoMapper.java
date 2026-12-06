package com.starsleap.townmarket;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class SkinAutoMapper {
    private static final Map<UUID, Integer> PENDING = new ConcurrentHashMap<>();
    private static int tick;

    private SkinAutoMapper() {
    }

    static void reset() {
        PENDING.clear();
        tick = 0;
    }

    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && ModList.get().isLoaded("skinsrestorer")
                && player.getGameProfile().name().matches("[A-Za-z0-9_]{3,16}")) {
            // MCA opens a profile/name screen on first join. Refreshing the skin too
            // early forces that screen to reload before the player can finish it.
            int delayTicks = ModList.get().isLoaded("mca") ? 600 : 100;
            PENDING.put(player.getUUID(), delayTicks);
        }
    }

    static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        if (++tick < 20) {
            return;
        }
        tick = 0;
        MinecraftServer server = event.getServer();
        Iterator<Map.Entry<UUID, Integer>> iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Integer> entry = iterator.next();
            int remaining = entry.getValue() - 20;
            if (remaining > 0) {
                entry.setValue(remaining);
                continue;
            }
            iterator.remove();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            CommandSourceStack source = player.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(
                    source,
                    "skin set " + player.getGameProfile().name()
            );
        }
    }
}
