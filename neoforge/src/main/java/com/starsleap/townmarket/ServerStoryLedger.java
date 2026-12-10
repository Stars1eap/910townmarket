package com.starsleap.townmarket;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Server-thread ledger. A pending receipt does not advance progress before its inventory witness is saved. */
final class ServerStoryLedger {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    record Receipt(UUID id, String account, int task, UUID actor, long day, Map<String, Integer> goods, long cents,
                   String order, Long marketDay, String source) {
        boolean repeating() { return order != null; }
    }
    record Opening(String account, String stall, long day, int periodDays) {
        Opening { periodDays = periodDays > 0 && periodDays <= 30 ? periodDays : 2; }
    }
    private record State(int schema, Map<String, Integer> progress, Map<String, Receipt> pending,
                         Map<String, Receipt> receipts, Map<String, String> trials, Map<String, String> stalls,
                         Opening opening, Map<UUID, Set<String>> personal) {
        State {
            if (personal == null) personal = Map.of();
        }
    }
    private final Path file;
    private State state;

    private ServerStoryLedger(Path file, State state) { this.file = file; this.state = state; }

    static ServerStoryLedger open(Path world) throws IOException {
        var file = world.resolve("data/townmarket910/server-story.json");
        try {
            State state = Files.notExists(file) ? new State(1, Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), null, Map.of())
                    : GSON.fromJson(Files.readString(file), State.class);
            if (state == null || state.schema != 1 || state.progress == null || state.pending == null
                    || state.receipts == null || state.trials == null || state.stalls == null
                    || state.progress.values().stream().anyMatch(n -> n == null || n < 1 || n > 40)
                    || state.pending.entrySet().stream().anyMatch(e -> !valid(e.getValue())
                        || !e.getKey().equals(e.getValue().account()) || !e.getValue().repeating()
                        && e.getValue().task() != state.progress.getOrDefault(e.getKey(), 0) + 1)
                    || state.receipts.entrySet().stream().anyMatch(e -> !valid(e.getValue()) || !savedReceipt(state, e.getKey(), e.getValue())))
                throw new IOException("Invalid server story ledger " + file);
            return new ServerStoryLedger(file, state);
        } catch (RuntimeException e) { throw new IOException("Cannot read server story ledger " + file, e); }
    }

    private static String batchKey(Receipt receipt) { return key(receipt) + "/batch/" + receipt.id(); }
    private static boolean savedReceipt(State state, String savedKey, Receipt r) {
        int progress = state.progress.getOrDefault(r.account(), 0);
        if (savedKey.equals(batchKey(r))) return r.task() == 23 && r.cents() == 0 && progress >= 22
                && r.goods().equals(Map.of(TeamWarehouse.PRESERVES, 1));
        return savedKey.equals(key(r)) && (r.repeating() || progress >= r.task());
    }

    private static boolean valid(Receipt r) {
        return r != null && r.id() != null && r.actor() != null && r.account() != null && !r.account().isBlank()
                && (r.repeating() ? r.task() == 0 && r.order().matches("[0-9]+/[a-z_]+") : r.task() >= 1 && r.task() <= 40)
                && r.cents() >= 0 && r.goods() != null && !r.goods().isEmpty()
                && r.goods().values().stream().allMatch(n -> n != null && n > 0);
    }

    private static String key(String account, int task) { return account + "/" + task; }
    private static String key(Receipt receipt) {
        return receipt.repeating() ? rotationKey(receipt.account(), receipt.order()) : key(receipt.account(), receipt.task());
    }
    private static String rotationKey(String account, String order) { return account + "/night/" + order; }
    Receipt completedRotation(String account, String order) { return state.receipts.get(rotationKey(account, order)); }
    Receipt actorRotation(UUID actor, String order) {
        for (var r : state.pending.values()) if (actor.equals(r.actor()) && order.equals(r.order())) return r;
        for (var r : state.receipts.values()) if (actor.equals(r.actor()) && order.equals(r.order())) return r;
        return null;
    }
    enum RotationState { OPEN, COMPLETED, PENDING, OTHER_ACCOUNT }
    record RotationStatus(RotationState state, Receipt receipt) {}

    RotationStatus rotationStatus(String account, String order, UUID actor) {
        var completed = completedRotation(account, order);
        if (completed != null) return new RotationStatus(RotationState.COMPLETED, completed);
        var earlier = actorRotation(actor, order);
        if (earlier != null && !account.equals(earlier.account())) return new RotationStatus(RotationState.OTHER_ACCOUNT, earlier);
        var pending = pending(account);
        if (pending != null) return new RotationStatus(RotationState.PENDING, pending);
        return new RotationStatus(RotationState.OPEN, null);
    }

    java.util.List<Receipt> recentRotations(String account, int limit) {
        return state.receipts.values().stream().filter(r -> r.repeating() && r.account().equals(account))
                .sorted(java.util.Comparator.comparingLong(Receipt::day).reversed().thenComparing(Receipt::order))
                .limit(limit).toList();
    }
    int progress(String account) { return state.progress.getOrDefault(account, 0); }
    boolean unlocked(int task) { return state.progress.values().stream().anyMatch(done -> done >= task); }
    Receipt pending(String account) { return state.pending.get(account); }
    Map<String, Receipt> pending() { return Map.copyOf(state.pending); }
    java.util.List<Receipt> preservesBatches(String account) {
        return state.receipts.values().stream().filter(r -> account.equals(r.account()) && r.task() == 23 && !r.repeating())
                .distinct().sorted(java.util.Comparator.comparingLong(Receipt::day).thenComparing(Receipt::id)).toList();
    }
    int preservesDue(String account) {
        if (completed(account, 23) != null) return 0;
        return Math.max(0, 2 - preservesBatches(account).stream().mapToInt(r -> r.goods().getOrDefault(TeamWarehouse.PRESERVES, 0)).sum());
    }
    private boolean validPreserves(String account, Map<String, Integer> goods, long cents) {
        int count = goods.getOrDefault(TeamWarehouse.PRESERVES, 0);
        return goods.size() == 1 && count >= 1 && count <= preservesDue(account) && cents == 0;
    }
    Receipt completed(String account, int task) { return state.receipts.get(key(account, task)); }
    String trial(String account) { return state.trials.get(account); }
    String stall(String account) { return state.stalls.get(account); }
    Opening opening() { return state.opening; }

    boolean knows(UUID player, String key) {
        return state.personal.getOrDefault(player, Set.of()).contains(key);
    }

    Set<String> evidence(UUID player) {
        return state.personal.getOrDefault(player, Set.of());
    }

    void setEvidence(UUID player, String prefix, String value) throws IOException {
        var evidence = new java.util.HashSet<>(evidence(player));
        evidence.removeIf(key -> key.startsWith(prefix));
        evidence.add(prefix + value);
        save(new State(1, state.progress, state.pending, state.receipts, state.trials, state.stalls,
                state.opening, put(state.personal, player, Set.copyOf(evidence))));
    }

    void remember(UUID player, String key) throws IOException {
        if (knows(player, key)) return;
        var evidence = new java.util.HashSet<>(state.personal.getOrDefault(player, Set.of()));
        evidence.add(key);
        save(new State(1, state.progress, state.pending, state.receipts, state.trials, state.stalls,
                state.opening, put(state.personal, player, Set.copyOf(evidence))));
    }

    boolean reviseTrial(String account, String choice) throws IOException {
        int step = progress(account);
        if ((step != 33 && step != 34) || pending(account) != null
                || !(choice.equals("soup") || choice.equals("pastry"))) return false;
        if (choice.equals(trial(account))) return true;
        save(new State(1, put(state.progress, account, 33), state.pending, state.receipts,
                put(state.trials, account, choice), state.stalls, state.opening, state.personal));
        return true;
    }

    boolean advance(String account, int task) throws IOException {
        if (task != progress(account) + 1 || task >= 40 || pending(account) != null) return false;
        save(new State(1, put(state.progress, account, task), state.pending, state.receipts, state.trials, state.stalls, state.opening, state.personal));
        return true;
    }

    boolean pick(String account, boolean finalStall, String choice) throws IOException {
        int task = finalStall ? 39 : 33;
        if (task != progress(account) + 1 || pending(account) != null || !(choice.equals("soup") || choice.equals("pastry"))) return false;
        var trials = finalStall ? state.trials : put(state.trials, account, choice);
        var stalls = finalStall ? put(state.stalls, account, choice) : state.stalls;
        save(new State(1, put(state.progress, account, task), state.pending, state.receipts, trials, stalls, state.opening, state.personal));
        return true;
    }

    boolean openMarket(String account, long day, int periodDays) throws IOException {
        var stall = stall(account);
        if (progress(account) != 39 || stall == null || pending(account) != null) return false;
        var opening = state.opening == null ? new Opening(account, stall, day, periodDays) : state.opening;
        save(new State(1, put(state.progress, account, 40), state.pending, state.receipts, state.trials, state.stalls, opening, state.personal));
        return true;
    }

    Receipt reserve(String account, int task, UUID actor, long day, Map<String, Integer> goods, long cents) throws IOException {
        if (task != progress(account) + 1 || task >= 40 || pending(account) != null
                || task == 23 && !validPreserves(account, goods, cents)) return null;
        return reserve(new Receipt(UUID.randomUUID(), account, task, actor, day, Map.copyOf(goods), cents, null, null, null));
    }

    Receipt reserveWarehouse(String account, UUID actor, long day, Map<String, Integer> goods, String source)
            throws IOException {
        if (!account.startsWith("team:") || progress(account) != 22 || pending(account) != null
                || !validPreserves(account, goods, 0) || source == null || !source.startsWith("ae2/")) return null;
        return reserve(new Receipt(UUID.randomUUID(), account, 23, actor, day, Map.copyOf(goods), 0, null, null, source));
    }

    Receipt reserveRotation(String account, String order, UUID actor, long day, Map<String, Integer> goods, long cents)
            throws IOException {
        return reserveRotation(account, order, actor, day, goods, cents, null);
    }

    Receipt reserveRotation(String account, String order, UUID actor, long day, Map<String, Integer> goods, long cents,
                            Long marketDay) throws IOException {
        if (opening() == null || rotationStatus(account, order, actor).state() != RotationState.OPEN) return null;
        return reserve(new Receipt(UUID.randomUUID(), account, 0, actor, day, Map.copyOf(goods), cents, order, marketDay, null));
    }

    private Receipt reserve(Receipt receipt) throws IOException {
        if (!valid(receipt)) throw new IllegalArgumentException("Invalid supply receipt");
        save(new State(1, state.progress, put(state.pending, receipt.account(), receipt), state.receipts, state.trials, state.stalls, state.opening, state.personal));
        return receipt;
    }

    void resolve(Receipt receipt, boolean debited) throws IOException {
        if (!receipt.equals(pending(receipt.account()))) return;
        finish(receipt, debited, state.personal);
    }

    private static final UUID RECOVERY_AUDIT = UUID.nameUUIDFromBytes("townmarket910/recovery-audit".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    boolean reconcileWarehouse(UUID id, int actual, String operator, String evidence) throws IOException {
        for (var receipt : state.pending.values()) {
            if (!receipt.id().equals(id) || receipt.task() != 23 || receipt.source() == null || !receipt.source().startsWith("ae2/")) continue;
            if (actual < 0 || actual > receipt.goods().getOrDefault(TeamWarehouse.PRESERVES, 0) || evidence.isBlank()) return false;
            var adjusted = actual == 0 ? receipt : new Receipt(receipt.id(), receipt.account(), 23, receipt.actor(), receipt.day(),
                    Map.of(TeamWarehouse.PRESERVES, actual), 0L, null, null, receipt.source());
            var audit = new java.util.HashSet<>(state.personal.getOrDefault(RECOVERY_AUDIT, Set.of()));
            audit.add(id + " · " + operator + " · actor " + receipt.actor() + " · " + receipt.source() + " · confirmed " + actual + " · " + evidence);
            finish(adjusted, actual != 0, put(state.personal, RECOVERY_AUDIT, Set.copyOf(audit)));
            return true;
        }
        return false;
    }

    private void finish(Receipt receipt, boolean debited, Map<UUID, Set<String>> personal) throws IOException {
        var account = receipt.account();
        var pending = new HashMap<>(state.pending);
        pending.remove(account);
        boolean partial = receipt.task() == 23 && !receipt.repeating()
                && receipt.goods().getOrDefault(TeamWarehouse.PRESERVES, 0) < preservesDue(account);
        String receiptKey = partial ? batchKey(receipt) : key(receipt);
        save(new State(1, debited && !receipt.repeating() && !partial ? put(state.progress, account, receipt.task()) : state.progress, pending,
                debited ? put(state.receipts, receiptKey, receipt) : state.receipts,
                state.trials, state.stalls, state.opening, personal));
    }

    private static <K,V> Map<K,V> put(Map<K,V> prior, K key, V value) {
        var next = new HashMap<>(prior);
        next.put(key, value);
        return next;
    }

    private void save(State next) throws IOException {
        AtomicFiles.writeString(file, GSON.toJson(next), false);
        state = next;
    }
}
