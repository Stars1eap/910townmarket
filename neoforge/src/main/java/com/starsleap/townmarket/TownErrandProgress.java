package com.starsleap.townmarket;

import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

final class TownErrandProgress {
    private TownErrandProgress() {}

    static String current(Map<String, String> state, UUID player, String role) {
        return state.getOrDefault(key(player, role), "");
    }

    static boolean advance(Map<String, String> state, UUID player, String role, boolean finish,
                           BooleanSupplier save) {
        return transition(state, player, role, finish ? "accepted" : "", finish ? "delivered" : "accepted", save);
    }

    static boolean close(Map<String, String> state, UUID player, String role, BooleanSupplier save) {
        return transition(state, player, role, "delivered", "done", save);
    }

    private static boolean transition(Map<String, String> state, UUID player, String role, String expected,
                                      String next, BooleanSupplier save) {
        if (!current(state, player, role).equals(expected)) return false;
        String key = key(player, role);
        String old = state.put(key, next);
        if (save.getAsBoolean()) return true;
        if (old == null) state.remove(key);
        else state.put(key, old);
        return false;
    }

    private static String key(UUID player, String role) { return player + "|errand:" + role; }
}
