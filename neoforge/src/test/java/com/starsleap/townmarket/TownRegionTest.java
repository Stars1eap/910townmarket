package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.List;

import static com.starsleap.townmarket.TownRegion.*;

public final class TownRegionTest {
    public static void main(String[] args) {
        var presence = new TownRegionPresence();
        expect(NONE, presence.sample(NORTH_GATE, 0));
        expect(NONE, presence.sample(NONE, 4));
        expect(NONE, presence.sample(NORTH_GATE, 8));
        expect(NONE, presence.sample(NORTH_GATE, 12));
        expect(NORTH_GATE, presence.sample(NORTH_GATE, 16));
        expect(NONE, presence.sample(NONE, 20));
        expect(NONE, presence.sample(NORTH_GATE, 24));
        expect(NONE, presence.sample(NONE, 28));
        expect(NONE, presence.sample(NONE, 44));
        expect(NONE, presence.sample(NORTH_GATE, 48));
        expect(NONE, presence.sample(NORTH_GATE, 56)); // Short excursion must not reannounce.
        expect(NONE, presence.sample(MARKET, 60));
        expect(MARKET, presence.sample(MARKET, 68));
        expect(NONE, presence.sample(NONE, 72));
        expect(NONE, presence.sample(NONE, 88));
        expect(NONE, presence.sample(MARKET, 176));
        expect(MARKET, presence.sample(MARKET, 184));
        presence.reset(); // Dimension/session transition, including a new level clock.
        expect(NONE, presence.sample(MARKET, 0));
        expect(MARKET, presence.sample(MARKET, 8));

        var shore = new MarketTownHeightGrid.Harbor(130, -10, 64, Direction.EAST);
        var unbuilt = index(null, List.of(), List.of());
        expect(NONE, unbuilt.sample(145, 67, -10, 64));
        expect(NONE, unbuilt.sample(30, 71, -186, 70));
        var town = index(shore, List.of(new BlockPos(40, 71, -186)), List.of(new BlockPos(-50, 71, 192)));
        expect(HARBOR, town.sample(145, 67, -10, 64));
        expect(NONE, town.sample(145, 120, -10, 64));
        expect(NORTH_VILLAGE, town.sample(30, 71, -186, 70));
        expect(SOUTH_VILLAGE, town.sample(-40, 71, 192, 70));
        expect(NORTH_GATE, town.sample(0, 71, -118, 70));
        expect(SOUTH_GATE, town.sample(0, 71, 138, 70));
        expect(MARKET, town.sample(0, 71, 55, 70));
        expect(NONE, town.sample(0, 33, 55, 70));
        expect(NONE, town.sample(0, 125, -118, 70));
        System.out.println("Town region and announcement debounce regressions passed");
    }

    private static TownRegionIndex index(MarketTownHeightGrid.Harbor builtHarbor, List<BlockPos> north, List<BlockPos> south) {
        return new TownRegionIndex(-100, 120, 70, true, north, south, builtHarbor);
    }

    private static void expect(TownRegion expected, TownRegion actual) {
        if (expected != actual) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
