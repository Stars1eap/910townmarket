package com.starsleap.townmarket;

import java.nio.file.Files;
import java.util.UUID;

public final class SpecialFriendTest {
    public static void main(String[] args) throws Exception {
        var root = Files.createTempDirectory("townmarket-special-test");
        var first = root.resolve("first");
        var config = first.resolve("data/townmarket910/config/special-friend.properties");
        check(!SpecialFriend.readEnabled(first), "new save defaults to disabled");
        check(Files.readString(config).contains("enabled=false"), "new save gets an editable config");
        String existing = "# Keep player settings\nenabled=true\n";
        Files.writeString(config, existing);
        check(SpecialFriend.readEnabled(first), "existing enabled world stays enabled");
        check(Files.readString(config).equals(existing), "existing config is not rewritten");
        check(!SpecialFriend.readEnabled(root.resolve("second")), "enabled state does not leak across worlds");
        Files.writeString(config, "# No explicit opt-in\n");
        check(!SpecialFriend.readEnabled(first), "missing opt-in defaults to disabled");
        Files.writeString(config, "enabled=maybe\n");
        try { SpecialFriend.readEnabled(first); throw new AssertionError("invalid flag accepted"); }
        catch (java.io.IOException expected) { /* fail closed */ }
        var player = UUID.randomUUID();
        var teammate = UUID.randomUUID();
        var store = SpecialFriendStore.open(first);
        check(store.accept(player), "first acceptance");
        check(!store.accept(player), "repeat acceptance");
        var reserved = store.reserve("team", player, 17);
        check(reserved != null && !reserved.complete(), "pending receipt");
        check(Files.readString(first.resolve("data/townmarket910/special-friend.json")).contains("\"quantity\": 1"), "new intent records one portion");
        check(store.reserve("team", teammate, 17) == null, "same team cannot reserve again");
        store = SpecialFriendStore.open(first);
        check(store.accepted(player), "acceptance survives restart");
        check(store.receipt("team").equals(reserved), "pending receipt survives restart");
        store.recover("team", reserved, false);
        check(store.receipt("team") == null, "unspent intent releases the order");
        var paid = store.reserve("team", teammate, 18);
        store.recover("team", paid, true);
        store = SpecialFriendStore.open(first);
        check(store.receipt("team").complete() && store.receipt("team").player().equals(teammate), "paid intent finalizes after restart");
        check(store.reserve("team", player, 19) == null, "completed team cannot deliver twice");
        check(store.readBack(player, 1) && !store.readBack(player, 1), "personal repeat read");
        check(store.readBack(player, 2) && store.readbacks(player) == 3, "two independent replies");
        check(SpecialFriendStore.open(first).readbacks(player) == 3, "personal readback persists after restart");
        var second = SpecialFriendStore.open(root.resolve("second"));
        check(!second.accepted(player) && second.receipt("team") == null && second.readbacks(player) == 0, "world isolation");
        var reservedAgain = store.reserve("failure-test", player, 20);
        var temp = first.resolve("data/townmarket910/special-friend.json.tmp");
        Files.createDirectory(temp);
        try {
            try { store.recover("failure-test", reservedAgain, true); throw new AssertionError("write unexpectedly succeeded"); }
            catch (java.io.IOException expected) { /* transaction remains pending */ }
            check(store.receipt("failure-test").equals(reservedAgain), "failed write cannot finalize in memory");
            check(SpecialFriendStore.open(first).receipt("failure-test").equals(reservedAgain), "failed write preserves the old file");
        } finally { Files.delete(temp); }
        store.recover("failure-test", reservedAgain, true);
        check(store.receipt("failure-test").complete(), "retry completes without a second reservation");
        check(store.receipt("team").quantity() == 1, "one portion on completed receipt");
        var pendingReward = store.receipt("team");
        check(pendingReward.rewardPending(), "reward remains pending across restart without an inventory witness");
        store.finishReward("team", pendingReward, player);
        check(store.receipt("team").equals(pendingReward), "teammate or late joiner cannot take the deliverer's reward");
        Files.createDirectory(temp);
        try {
            try { store.finishReward("team", pendingReward, teammate); throw new AssertionError("reward unexpectedly finalized"); }
            catch (java.io.IOException expected) { /* verify retry against persisted pending state */ }
            check(store.receipt("team").rewardPending(), "failed reward write keeps pending in memory");
            check(SpecialFriendStore.open(first).receipt("team").rewardPending(), "failed reward write keeps pending on disk");
        } finally { Files.delete(temp); }
        store = SpecialFriendStore.open(first);
        store.finishReward("team", pendingReward, teammate);
        store.finishReward("team", pendingReward, teammate);
        store = SpecialFriendStore.open(first);
        check(store.receipt("team").rewardClaimed() && !store.receipt("team").rewardPending(), "reward witness finalizes once after restart");
        check(store.readbacks(teammate) == 0 && store.readBack(teammate, 1), "teammate has independent first readback");
        check(store.readbacks(player) == 3, "teammate readback does not overwrite first reader");
        store.rememberPage(player, 18);
        check(SpecialFriendStore.open(first).journalPage(player) == 18, "journal resumes last page after restart");
        check(store.journalPage(teammate) == 16 && second.journalPage(player) == 16, "journal resume is personal and world-scoped");
        verifyLegacy(root.resolve("legacy"), player);
        verifyStructureProtection();
        System.out.println("SpecialFriendTest passed");
    }

    private static void verifyLegacy(java.nio.file.Path world, UUID player) throws Exception {
        var file = world.resolve("data/townmarket910/special-friend.json");
        UUID done = UUID.randomUUID();
        UUID pending = UUID.randomUUID();
        Files.createDirectories(file.getParent());
        String schemaOne = """
                {"schema":1,"people":{"%s":3},"receipts":{
                  "old-complete":{"id":"%s","player":"%s","day":101,"complete":true},
                  "old-pending":{"id":"%s","player":"%s","day":102,"complete":false}
                }}
                """.formatted(player, done, player, pending, player);
        Files.writeString(file, schemaOne);
        var legacy = SpecialFriendStore.open(world);
        var complete = legacy.receipt("old-complete");
        check(complete.complete() && complete.quantity() == 3 && complete.id().equals(done)
                && complete.day() == 101 && !complete.rewardPending(), "legacy receipt is valid, not a new reward");
        check(Files.readString(file).equals(schemaOne), "reading old worlds does not rewrite history");
        check(legacy.reserve("old-complete", player, 110) == null, "legacy team stays completed");
        legacy.recover("old-pending", legacy.receipt("old-pending"), true);
        legacy = SpecialFriendStore.open(world);
        check(legacy.receipt("old-pending").quantity() == 3 && !legacy.receipt("old-pending").rewardPending(), "old saved debit finalizes with original count");
        check(legacy.receipt("old-complete").equals(complete) && legacy.readbacks(player) == 3, "conversion preserves completed receipt and personal reads");
        check(legacy.reserve("new-order", player, 110).quantity() == 1, "new teams in upgraded worlds still debit one");
    }
    private static void verifyStructureProtection() {
        var chunk = new net.minecraft.world.level.levelgen.structure.BoundingBox(0, -64, 0, 15, 319, 15);
        var marker = new net.minecraft.core.BlockPos(8, -64, 8);
        var overlapping = new net.minecraft.world.level.levelgen.structure.BoundingBox(15, 60, 0, 48, 95, 20);
        var underground = new net.minecraft.world.level.levelgen.structure.BoundingBox(0, 8, 0, 15, 32, 15);
        var adjacent = new net.minecraft.world.level.levelgen.structure.BoundingBox(16, 60, 0, 48, 95, 20);
        var atMarker = new net.minecraft.world.level.levelgen.structure.BoundingBox(0, -64, 0, 15, -60, 15);
        check(TownStructureCompatibility.overlaps(chunk, 60, marker, overlapping), "touching structure must be preserved");
        check(!TownStructureCompatibility.overlaps(chunk, 60, marker, underground), "unaffected underground structure");
        check(!TownStructureCompatibility.overlaps(chunk, 60, marker, adjacent), "adjacent is not an overlap");
        check(TownStructureCompatibility.overlaps(chunk, Integer.MAX_VALUE, marker, atMarker), "completion marker must not overwrite another structure");
    }

    private static void check(boolean result, String label) {
        if (!result) throw new AssertionError(label);
    }
}
