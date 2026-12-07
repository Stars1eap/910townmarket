package com.starsleap.townmarket;

import java.util.Set;

public final class TownLifeRulesTest {
    public static void main(String[] args) {
        var posts = Set.of("vendor", "innkeeper", "blacksmith", "gatekeeper");
        var story = TownLifeRules.Stage.START;
        eq(null, story.advance("vendor", Set.of("vendor", "innkeeper", "gatekeeper")));
        eq(null, story.advance("blacksmith", posts));
        for (String speaker : new String[]{"vendor", "innkeeper", "blacksmith", "gatekeeper", "vendor"}) {
            var next = story.advance(speaker, posts);
            if (next == null) throw new AssertionError("Missing transition from " + story);
            story = next;
        }
        eq(TownLifeRules.Stage.DONE, story);
        eq(null, story.advance("vendor", posts));
        eq("旧灯零件", TownLifeRules.Stage.FORGE.parcel());
        eq("修好的北门灯", TownLifeRules.Stage.GATE.parcel());
        eq(null, TownLifeRules.Stage.RETURN.parcel());
        eq(TownLifeRules.Stage.FORGE, TownLifeRules.Stage.read("FORGE"));
        eq(TownLifeRules.Stage.START, TownLifeRules.Stage.read("invalid"));
        eq(TownLifeRules.Stage.RETURN, TownLifeRules.Stage.GATE.advance("gatekeeper", Set.of("gatekeeper", "vendor")));
        var revised = Set.of("vendor", "innkeeper", "blacksmith", "captain");
        eq(TownLifeRules.Stage.INN, TownLifeRules.Stage.START.advance("vendor", revised));
        eq(null, TownLifeRules.Stage.GATE.advance("vendor", revised));
        eq(TownLifeRules.Stage.RETURN, TownLifeRules.Stage.GATE.advance("captain", revised));
        eq(TownLifeRules.Stage.RETURN, TownLifeRules.Stage.GATE.advance("vendor", Set.of("vendor")));
    }

    private static void eq(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) throw new AssertionError(expected + " != " + actual);
    }
}
