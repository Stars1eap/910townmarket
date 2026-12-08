package com.starsleap.townmarket;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** Finds an uncommitted, cardinal route with compatible collision heights at both ends. */
final class TownFrontageRoutes {
    private TownFrontageRoutes() {}

    enum Face {
        NORTH(0, -1), SOUTH(0, 1), WEST(-1, 0), EAST(1, 0);
        final int dx, dz;
        Face(int dx, int dz) { this.dx = dx; this.dz = dz; }
    }

    private static final Face[] FACES = Face.values();
    record Cell(int x, int z) {
        Cell toward(Face face) { return new Cell(x + face.dx, z + face.dz); }
    }
    record Step(Cell cell, int level) {}
    record Route(List<Step> steps) {}
    private record Visit(Cell cell, int distance, Visit previous) {}

    private record Heading(Cell cell, Face inbound) {}
    private record ContourVisit(Heading heading, int distance, int cost, long order, ContourVisit previous) {}

    /** For district streets, a little extra distance is cheaper than a deep cut or a staircase. */
    static Route followTerrain(Cell start, int level, int reach, Face entrance, Function<Cell, Integer> connectedRoad,
                               Predicate<Cell> canPave, ToIntFunction<Cell> terrain, ToIntFunction<Cell> guideOffset) {
        if (!canPave.test(start)) return null;
        var targets = new HashMap<Cell, Integer>();
        var clearance = new HashMap<Cell, Boolean>();
        var elevation = new HashMap<Cell, Integer>();
        var costByHeading = new HashMap<Heading, Integer>();
        var queue = new PriorityQueue<>(Comparator.comparingInt(ContourVisit::cost).thenComparingLong(ContourVisit::order));
        var source = new Heading(start, entrance);
        costByHeading.put(source, 0);
        queue.add(new ContourVisit(source, 0, 0, 0, null));
        long ordinal = 0;
        int expanded = 0;
        while (!queue.isEmpty() && expanded < 18000) {
            ContourVisit current = queue.remove();
            if (current.cost != costByHeading.get(current.heading)) continue;
            expanded++;
            Cell cell = current.heading.cell;
            int target = targets.computeIfAbsent(cell, c -> {
                Integer road = connectedRoad.apply(c);
                return road == null ? Integer.MIN_VALUE : road;
            });
            if (target != Integer.MIN_VALUE && current.distance > 0) {
                if (Math.abs(target - level) <= current.distance) {
                    var steps = new ArrayList<Step>();
                    for (ContourVisit item = current; item != null; item = item.previous) {
                        steps.add(new Step(item.heading.cell, TownRoadGrades.halfStepAt(level, target, item.distance, current.distance)));
                    }
                    Collections.reverse(steps);
                    return new Route(List.copyOf(steps));
                }
                continue;
            }
            if (current.distance >= reach) continue;
            int height = elevation.computeIfAbsent(cell, terrain::applyAsInt);
            for (Face face : FACES) {
                if (current.distance == 0 && entrance != null && face != entrance) continue;
                Cell next = cell.toward(face);
                int road = targets.computeIfAbsent(next, c -> {
                    Integer existing = connectedRoad.apply(c);
                    return existing == null ? Integer.MIN_VALUE : existing;
                });
                if (road == Integer.MIN_VALUE && !clearance.computeIfAbsent(next, canPave::test)) continue;
                int nextHeight = road == Integer.MIN_VALUE ? elevation.computeIfAbsent(next, terrain::applyAsInt)
                        : TownRoadGrades.pavementY(road);
                int rise = Math.abs(nextHeight - height);
                int turn = current.heading.inbound == null || current.heading.inbound == face ? 0 : 5;
                int cost = current.cost + 9 + 10 * rise + rise * rise + guideOffset.applyAsInt(next) + turn;
                var heading = new Heading(next, face);
                if (cost >= costByHeading.getOrDefault(heading, Integer.MAX_VALUE)) continue;
                costByHeading.put(heading, cost);
                queue.add(new ContourVisit(heading, current.distance + 1, cost, ++ordinal, current));
            }
        }
        return null;
    }

    static List<Face> facesToward(Cell from, Cell road) {
        int dx = road.x - from.x, dz = road.z - from.z;
        Face x = dx == 0 ? null : dx < 0 ? Face.WEST : Face.EAST;
        Face z = dz == 0 ? null : dz < 0 ? Face.NORTH : Face.SOUTH;
        if (x == null) return z == null ? List.of() : List.of(z);
        if (z == null) return List.of(x);
        return Math.abs(dx) >= Math.abs(dz) ? List.of(x, z) : List.of(z, x);
    }

    /** Clear cross aisles between the market signs and pavilion rows, plus the central spine. */
    static boolean isMarketPublicAisle(int x, int z) {
        return Math.abs(x) <= 4 || (z >= 37 && z <= 38) || (z >= 32 && z < 37 && Math.abs(x) >= 8)
                || (z >= 74 && z <= 75);
    }

    static Route find(Cell start, int level, int reach, Function<Cell, Integer> connectedRoad,
                      Predicate<Cell> canPave, ToIntFunction<Cell> terrain) {
        return find(start, level, reach, null, connectedRoad, canPave, terrain);
    }

    static Route find(Cell start, int level, int reach, Face entrance, Function<Cell, Integer> connectedRoad,
                      Predicate<Cell> canPave, ToIntFunction<Cell> terrain) {
        Integer existing = connectedRoad.apply(start);
        // The start itself is owned by the destination building, and may not be regraded if already paved.
        if (existing != null) return Math.abs(existing - level) <= 1
                ? new Route(List.of(new Step(start, existing))) : null;
        if (!canPave.test(start)) return null;
        var visited = new HashMap<Cell, Visit>();
        var queue = new ArrayDeque<Visit>();
        var source = new Visit(start, 0, null);
        visited.put(start, source);
        queue.add(source);
        while (!queue.isEmpty() && visited.size() < 18000) {
            Visit current = queue.removeFirst();
            Integer target = connectedRoad.apply(current.cell);
            if (target != null && current.distance > 0) {
                if (Math.abs(target - level) <= current.distance) {
                    var route = new ArrayList<Step>();
                    for (Visit item = current; item != null; item = item.previous) {
                        route.add(new Step(item.cell, TownRoadGrades.halfStepAt(level, target, item.distance, current.distance)));
                    }
                    Collections.reverse(route);
                    return new Route(List.copyOf(route));
                }
                continue; // Existing pavement is never cut or crossed at an incompatible height.
            }
            if (current.distance >= reach) continue;
            int natural = terrain.applyAsInt(current.cell);
            // Grow by distance; prefer flatter neighbors when alternative routes are equally short.
            var ordered = new ArrayList<Cell>(4);
            for (Face face : FACES) {
                if (current.distance == 0 && entrance != null && face != entrance) continue;
                Cell next = current.cell.toward(face);
                if (!visited.containsKey(next) && (connectedRoad.apply(next) != null || canPave.test(next))) ordered.add(next);
            }
            ordered.sort(java.util.Comparator.comparingInt(c -> Math.abs(terrain.applyAsInt(c) - natural)));
            for (Cell next : ordered) {
                Visit item = new Visit(next, current.distance + 1, current);
                visited.put(next, item);
                queue.addLast(item);
            }
        }
        return null;
    }
}
