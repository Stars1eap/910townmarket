package com.starsleap.townmarket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Authoritative quest state. The player save contains only the inventory debit witness. */
final class SpecialFriendStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;
    private State state;

    record Receipt(UUID id, UUID player, long day, boolean complete) {}
    private record State(int schema, Map<UUID, Integer> people, Map<String, Receipt> receipts) {}
    private SpecialFriendStore(Path file, State state) { this.file = file; this.state = state; }

    static SpecialFriendStore open(Path world) throws IOException {
        Path file = world.resolve("data/townmarket910/special-friend.json");
        State state = Files.notExists(file) ? new State(1, Map.of(), Map.of())
                : GSON.fromJson(Files.readString(file), State.class);
        if (state == null || state.schema() != 1 || state.people() == null || state.receipts() == null
                || state.receipts().values().stream().anyMatch(r -> r == null || r.id() == null || r.player() == null))
            throw new IOException("Invalid special-friend data: " + file);
        return new SpecialFriendStore(file, state);
    }

    boolean accepted(UUID player) { return state.people().containsKey(player); }
    int readbacks(UUID player) { return state.people().getOrDefault(player, 0); }
    Receipt receipt(String team) { return state.receipts().get(team); }
    Map<String, Receipt> receipts() { return Map.copyOf(state.receipts()); }

    boolean accept(UUID player) throws IOException {
        if (accepted(player)) return false;
        setPerson(player, 0);
        return true;
    }

    boolean readBack(UUID player, int flag) throws IOException {
        int prior = readbacks(player);
        if ((prior & flag) != 0) return false;
        setPerson(player, prior | flag);
        return true;
    }

    private void setPerson(UUID player, int flags) throws IOException {
        var people = new HashMap<>(state.people());
        people.put(player, flags);
        write(new State(1, people, state.receipts()));
    }

    Receipt reserve(String team, UUID player, long day) throws IOException {
        if (receipt(team) != null) return null;
        var receipt = new Receipt(UUID.randomUUID(), player, day, false);
        replace(team, receipt);
        return receipt;
    }

    void recover(String team, Receipt intent, boolean paid) throws IOException {
        if (intent.complete() || !intent.equals(receipt(team))) return;
        replace(team, paid ? new Receipt(intent.id(), intent.player(), intent.day(), true) : null);
    }

    private void replace(String team, Receipt receipt) throws IOException {
        var next = new HashMap<>(state.receipts());
        if (receipt == null) next.remove(team); else next.put(team, receipt);
        write(new State(1, state.people(), next));
    }

    private void write(State next) throws IOException {
        AtomicFiles.writeString(file, GSON.toJson(next), false);
        state = next;
    }
}
