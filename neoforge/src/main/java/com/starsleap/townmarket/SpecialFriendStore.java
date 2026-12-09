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

    static final int COUNT = 1;
    private static final int LEGACY_COUNT = 3;
    private static final int SCHEMA = 2;

    record Receipt(UUID id, UUID player, long day, boolean complete, int quantity, boolean rewardClaimed) {
        boolean rewardPending() { return complete && quantity == COUNT && !rewardClaimed; }
    }
    private record State(int schema, Map<UUID, Integer> people, Map<String, Receipt> receipts, Map<UUID, Integer> journalPages) {}
    private SpecialFriendStore(Path file, State state) { this.file = file; this.state = state; }

    static SpecialFriendStore open(Path world) throws IOException {
        Path file = world.resolve("data/townmarket910/special-friend.json");
        State state = Files.notExists(file) ? new State(SCHEMA, Map.of(), Map.of(), Map.of())
                : GSON.fromJson(Files.readString(file), State.class);
        if (state == null || (state.schema() != 1 && state.schema() != SCHEMA)
                || state.people() == null || state.receipts() == null
                || state.receipts().values().stream().anyMatch(r -> r == null || r.id() == null || r.player() == null))
            throw new IOException("Invalid special-friend data: " + file);
        if (state.schema() == 1) {
            // Schema 1 did not record a quantity: its only valid debit was always three.
            var migrated = new HashMap<String, Receipt>();
            state.receipts().forEach((team, old) -> migrated.put(team,
                    new Receipt(old.id(), old.player(), old.day(), old.complete(), LEGACY_COUNT, false)));
            state = new State(SCHEMA, state.people(), migrated, Map.of());
        }
        if (state.receipts().values().stream().anyMatch(r -> (r.quantity() != COUNT && r.quantity() != LEGACY_COUNT)
                || (r.rewardClaimed() && (!r.complete() || r.quantity() != COUNT))))
            throw new IOException("Invalid special-friend receipt: " + file);
        if (state.journalPages() == null) throw new IOException("Missing journal pages: " + file);
        return new SpecialFriendStore(file, state);
    }

    boolean accepted(UUID player) { return state.people().containsKey(player); }
    int readbacks(UUID player) { return state.people().getOrDefault(player, 0); }
    Receipt receipt(String team) { return state.receipts().get(team); }
    Map<String, Receipt> receipts() { return Map.copyOf(state.receipts()); }

    int journalPage(UUID player) {
        int page = state.journalPages().getOrDefault(player, 16);
        return page >= 16 && page <= 18 ? page : 16;
    }

    void rememberPage(UUID player, int page) throws IOException {
        if (page < 16 || page > 18 || journalPage(player) == page) return;
        var pages = new HashMap<>(state.journalPages());
        pages.put(player, page);
        write(new State(SCHEMA, state.people(), state.receipts(), pages));
    }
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
        write(new State(SCHEMA, people, state.receipts(), state.journalPages()));
    }

    Receipt reserve(String team, UUID player, long day) throws IOException {
        if (receipt(team) != null) return null;
        var receipt = new Receipt(UUID.randomUUID(), player, day, false, COUNT, false);
        replace(team, receipt);
        return receipt;
    }

    void recover(String team, Receipt intent, boolean paid) throws IOException {
        if (intent.complete() || !intent.equals(receipt(team))) return;
        replace(team, paid ? new Receipt(intent.id(), intent.player(), intent.day(), true, intent.quantity(), false) : null);
    }

    void finishReward(String team, Receipt receipt, UUID recipient) throws IOException {
        if (!receipt.rewardPending() || !receipt.player().equals(recipient) || !receipt.equals(receipt(team))) return;
        replace(team, new Receipt(receipt.id(), recipient, receipt.day(), true, receipt.quantity(), true));
    }
    private void replace(String team, Receipt receipt) throws IOException {
        var next = new HashMap<>(state.receipts());
        if (receipt == null) next.remove(team); else next.put(team, receipt);
        write(new State(SCHEMA, state.people(), next, state.journalPages()));
    }

    private void write(State next) throws IOException {
        AtomicFiles.writeString(file, GSON.toJson(next), false);
        state = next;
    }
}
