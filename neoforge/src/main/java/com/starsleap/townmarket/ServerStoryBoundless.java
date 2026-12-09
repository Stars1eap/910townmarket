package com.starsleap.townmarket;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Read-only optional adapter for the Boundless version in the archived pack. */
final class ServerStoryBoundless {
    enum Result { ABSENT, WAITING, DONE, UNAVAILABLE }
    private static boolean warned;

    static Result check(MinecraftServer server, ServerLevel level, String id, UUID actor, Set<String> members) {
        try {
            var data = Class.forName("net.revilodev.boundless.quest.QuestData");
            var definition = data.getMethod("byIdServer", MinecraftServer.class, String.class);
            if (((Optional<?>) definition.invoke(null, server, id)).isEmpty()) {
                String namespaced = "market910_path:" + id;
                if (((Optional<?>) definition.invoke(null, server, namespaced)).isEmpty()) return Result.ABSENT;
                id = namespaced;
            }
            var states = Class.forName("net.revilodev.boundless.quest.QuestProgressState");
            var state = states.getMethod("get", ServerLevel.class).invoke(null, server.overworld());
            var get = states.getMethod("get", UUID.class, String.class);
            if (done(get.invoke(state, actor, id))) return Result.DONE;
            for (String member : members) if (done(get.invoke(state, UUID.fromString(member), id))) return Result.DONE;
            return Result.WAITING;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            if (!warned) TownMarketMod.LOGGER.warn("Cannot read Boundless server story prerequisite", error);
            warned = true;
            return Result.UNAVAILABLE;
        }
    }
    private static boolean done(Object state) {
        return "completed".equalsIgnoreCase(String.valueOf(state)) || "redeemed".equalsIgnoreCase(String.valueOf(state));
    }
}
