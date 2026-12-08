package com.starsleap.townmarket;

import java.nio.file.Files;
import java.util.UUID;

public final class SpecialFriendTest {
    public static void main(String[] args) throws Exception {
        var root = Files.createTempDirectory("townmarket-special-test");
        var first = root.resolve("first");
        var player = UUID.randomUUID();
        var teammate = UUID.randomUUID();
        var store = SpecialFriendStore.open(first);
        check(store.accept(player), "first acceptance");
        check(!store.accept(player), "repeat acceptance");
        var reserved = store.reserve("team", player, 17);
        check(reserved != null && !reserved.complete(), "pending receipt");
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
        verifyStructureProtection();
        System.out.println("SpecialFriendTest passed");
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
