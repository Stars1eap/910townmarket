package com.starsleap.townmarket;

import java.nio.file.Files;
import java.util.UUID;

import static com.starsleap.townmarket.TownChapterRules.*;

public final class TownChapterTest {
    public static void main(String[] args) throws Exception {
        same(0L, day(17_999));
        same(1L, day(18_000));
        same(1L, day(24_000));
        same(2L, day(42_000));
        same(-1L, day(-6_001));
        same(false, chapterOne(true, true, false));
        same(false, chapterOne(false, true, true));
        same(true, chapterOne(true, true, true));

        same(Beat.INN, Beat.INN.after("blacksmith", Phase.OPEN));
        same(Beat.BREAD, Beat.INN.after("innkeeper", Phase.OPEN));
        same(Beat.BRIDGE, Beat.BRIDGE.after("bridgekeeper", Phase.BUILDING));
        same(Beat.WATCH, Beat.BRIDGE.after("bridgekeeper", Phase.DONE));
        same(Beat.RETURN, Beat.LAMPS.after("lamplighter", Phase.DONE));
        same(Beat.DONE, Beat.RETURN.after("vendor", Phase.OPEN));
        same(false, canFund(Beat.FORGE, Project.BRIDGE, Works.OPEN));
        same(false, canFund(Beat.BRIDGE, Project.LAMPS, Works.OPEN));
        same(true, canFund(Beat.BRIDGE, Project.BRIDGE, Works.OPEN));

        var a = Files.createTempDirectory("town910-chapter-a-");
        var b = Files.createTempDirectory("town910-chapter-b-");
        var player = UUID.randomUUID();
        var other = UUID.randomUUID();
        var store = TownChapterStore.open(a);
        store.writePlayer(player, Personal.FRESH.withTerminal().withBeat(Beat.BRIDGE));
        var bridge = Works.funded(9);
        store.writeWorks(256L, Project.BRIDGE, bridge);
        same(false, canFund(Beat.BRIDGE, Project.BRIDGE, store.works(256L, Project.BRIDGE)));
        same(Phase.FUNDED, bridge.target(8));
        same(Phase.FUNDED, bridge.target(9));
        same(Phase.BUILDING, bridge.target(10));
        same(Phase.DONE, bridge.target(11));
        same(Phase.DONE, bridge.target(99));
        same(Phase.BUILDING, bridge.withPhase(Phase.BUILDING).target(1));
        same(Phase.DONE, bridge.withPhase(Phase.DONE).target(1));
        same(Phase.OPEN, Works.OPEN.target(99));
        same(true, store.player(player).withThanks(Project.BRIDGE).hasThanks(Project.BRIDGE));
        same(false, store.player(other).hasThanks(Project.BRIDGE));

        store = TownChapterStore.open(a);
        same(true, store.player(player).terminal());
        same(Beat.BRIDGE, store.player(player).beat());
        same(bridge, store.works(256L, Project.BRIDGE));
        same(Works.OPEN, store.works(256L, Project.LAMPS));
        same(Works.OPEN, store.works(512L, Project.BRIDGE));
        store = TownChapterStore.open(b);
        same(Personal.FRESH, store.player(player));
        same(Works.OPEN, store.works(256L, Project.BRIDGE));
        Files.writeString(a.resolve("data/townmarket910/chapter-two.json"), "{bad");
        try {
            TownChapterStore.open(a);
            throw new AssertionError("broken state must not reopen as a fresh project");
        } catch (java.io.IOException expected) {
            // Fail closed; do not reopen donations or overwrite the only save copy.
        }
        System.out.println("Chapter sequence, midnight/rollback, reload and cross-world isolation passed.");
    }

    private static void same(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
