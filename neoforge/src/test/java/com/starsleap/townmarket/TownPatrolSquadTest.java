package com.starsleap.townmarket;

import java.util.Set;

public final class TownPatrolSquadTest {
    public static void main(String[] args) {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        String district = "townmarket910_population_district_patrol_2";
        var districtArcher = MarketGuard.patrolFollower("街区巡逻弓手", Set.of(district + "_member_4"));
        require(districtArcher != null && districtArcher.slot() == 4, "legacy archer must keep slot 4");
        require(districtArcher.matchesCaptain("街区巡逻队长", Set.of(district)), "legacy captain must be recognized");
        require(!districtArcher.matchesCaptain("街区巡逻队长", Set.of("townmarket910_population_district_patrol_4")),
                "a nearby captain with the same role must not lead another district squad");

        String civic = "townmarket910_population_city_patrol_civic_north";
        String south = "townmarket910_population_city_patrol_civic_south";
        var escort = MarketGuard.patrolFollower("城内巡逻近卫", Set.of(MarketGuard.GUARD_TAG, civic + "_1"));
        var archer = MarketGuard.patrolFollower("城内巡逻弓手", Set.of(civic + "_2"));
        require(escort != null && escort.slot() == 1, "r3 escort must recognize slot 1");
        require(archer != null && archer.slot() == 2, "r3 archer must recognize slot 2");
        require(escort.matchesCaptain("城内巡逻队长", Set.of(civic + "_0")), "r3 captain must be recognized");
        require(!escort.matchesCaptain("城内巡逻队长", Set.of(south + "_0")), "r3 squads must not cross-follow");
        require(!escort.matchesCaptain("城内巡逻近卫", Set.of(civic + "_0")), "a captain tag alone is insufficient");
        require(MarketGuard.patrolFollower("城内巡逻队长", Set.of(civic + "_0")) == null, "captains lead their own route");
        require(MarketGuard.patrolFollower("城墙弓手", Set.of("townmarket910_population_wall_guard_2")) == null,
                "a numbered wall sentry is not a squad follower");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
