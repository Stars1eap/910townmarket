package com.starsleap.townmarket;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

public final class TownFrontageRoutesTest {
    public static void main(String[] args) {
        marketAislesJoinMainStreets();
        routeLeavesThroughTheFront();
        var start = new TownFrontageRoutes.Cell(3, 0);
        var near = new TownFrontageRoutes.Cell(0, 0);
        var far = new TownFrontageRoutes.Cell(0, 8);
        equal(List.of(TownFrontageRoutes.Face.WEST), TownFrontageRoutes.facesToward(start, near));
        equal(List.of(TownFrontageRoutes.Face.SOUTH, TownFrontageRoutes.Face.WEST),
                TownFrontageRoutes.facesToward(start, far));
        var roads = Map.of(near, 10, far, 3);
        var blocked = new HashSet<>(List.of(new TownFrontageRoutes.Cell(2, 0), new TownFrontageRoutes.Cell(2, 1)));
        var route = TownFrontageRoutes.find(start, 0, 18, roads::get,
                c -> Math.abs(c.x()) <= 12 && Math.abs(c.z()) <= 12 && !blocked.contains(c), c -> 0);
        if (route == null) throw new AssertionError("Walkable road detour was not found");
        equal(start, route.steps().getFirst().cell());
        equal(far, route.steps().getLast().cell());
        equal(0, route.steps().getFirst().level());
        equal(3, route.steps().getLast().level());
        for (int i = 1; i < route.steps().size(); i++) {
            var a = route.steps().get(i - 1);
            var b = route.steps().get(i);
            equal(1, Math.abs(a.cell().x() - b.cell().x()) + Math.abs(a.cell().z() - b.cell().z()));
            if (Math.abs(b.level() - a.level()) > 1 || blocked.contains(b.cell())) {
                throw new AssertionError("Door route crosses an obstacle or has a full-block step");
            }
        }
        equal(null, TownFrontageRoutes.find(start, 0, 3, roads::get, c -> true, c -> 0));
        equal(null, TownFrontageRoutes.find(start, 0, 9, roads::get, c -> c.equals(start), c -> 0));
        var stub = new TownFrontageRoutes.Cell(1, 0);
        var joined = new HashMap<TownFrontageRoutes.Cell, Integer>();
        joined.put(near, 0);
        var first = TownFrontageRoutes.find(stub, 0, 8, joined::get, c -> true, c -> 0);
        for (var step : first.steps()) joined.put(step.cell(), step.level());
        var shared = TownFrontageRoutes.find(start, 0, 8, joined::get, c -> true, c -> 0);
        equal(stub, shared.steps().getLast().cell());
        equal(null, TownFrontageRoutes.find(start, 0, 8, c -> null, c -> true, c -> 0));
    }

    private static void routeLeavesThroughTheFront() {
        var entrance = new TownFrontageRoutes.Cell(0, 0);
        var sideStreet = new TownFrontageRoutes.Cell(1, 0);
        var frontStreet = new TownFrontageRoutes.Cell(0, 4);
        var firstPace = entrance.toward(TownFrontageRoutes.Face.SOUTH);
        var roads = Map.of(sideStreet, 2, frontStreet, 2);
        var route = TownFrontageRoutes.find(entrance, 2, 8, TownFrontageRoutes.Face.SOUTH,
                roads::get, c -> c.x() == 0 && c.z() >= 0, c -> 0);
        equal(firstPace, route.steps().get(1).cell());
        equal(frontStreet, route.steps().getLast().cell());
        equal(null, TownFrontageRoutes.find(entrance, 2, 8, TownFrontageRoutes.Face.SOUTH,
                roads::get, c -> !c.equals(firstPace), c -> 0));
    }

    private static void marketAislesJoinMainStreets() {
        // On z=38 the two northern arms end around x=±25. At the south end the main road is on x=0.
        var square = new HashMap<TownFrontageRoutes.Cell, Integer>();
        for (int z = 32; z <= 77; z++) {
            for (int x = -32; x <= 32; x++) {
                if (Math.abs(x) + Math.max(0, 38 - z) * 2 + Math.max(0, z - 72) <= 33) {
                    square.put(new TownFrontageRoutes.Cell(x, z), 12);
                }
            }
        }
        var south = new TownFrontageRoutes.Cell(0, 78);
        for (int side : new int[]{-1, 1}) {
            var arm = new TownFrontageRoutes.Cell(side * 26, 31);
            for (int z = 31; z <= 38; z++) {
                int center = side * (32 - (z - 24) / 2);
                for (int x = center - 4; x <= center + 4; x++) {
                    square.put(new TownFrontageRoutes.Cell(x, z), 12);
                }
            }
            var route = TownFrontageRoutes.find(arm, 12, 90, c -> c.equals(south) ? 12 : null,
                    c -> square.containsKey(c) && (c.z() < 32 || TownFrontageRoutes.isMarketPublicAisle(c.x(), c.z())),
                    c -> 5);
            if (route == null) throw new AssertionError("Northern market approach does not join the south street: " + arm);
        }
        // The signs and first pavilion posts must not be used as road targets.
        equal(false, TownFrontageRoutes.isMarketPublicAisle(-5, 36));
        equal(false, TownFrontageRoutes.isMarketPublicAisle(6, 39));
        equal(false, TownFrontageRoutes.isMarketPublicAisle(-7, 76));
    }

    private static void equal(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) throw new AssertionError("Expected " + expected + "; got " + actual);
    }
}
