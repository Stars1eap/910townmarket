package com.starsleap.townmarket;

import java.nio.file.Files;
import java.util.UUID;

public final class ServerStoryTest {
    public static void main(String[] args) throws Exception {
        var tasks = ServerStoryPlan.load();
        check(tasks.size() == 40, "forty tasks");
        var root = Files.createTempDirectory("tm910-server-story-test");
        var player = UUID.randomUUID();
        var story = ServerStoryLedger.open(root);
        check(story.advance("team:a", 2) == false, "cannot skip task");
        for (int i = 1; i <= 6; i++) check(story.advance("team:a", i), "advance " + i);
        var receipt = story.reserve("team:a", 7, player, 10, java.util.Map.of("minecraft:cooked_cod", 2), 100);
        check(receipt != null, "reserve fish delivery");
        check(story.reserve("team:a", 7, UUID.randomUUID(), 10, java.util.Map.of("minecraft:cooked_cod", 2), 100) == null,
                "only one intent at a time");
        check(!story.advance("team:a", 7), "cannot skip pending delivery");
        story = ServerStoryLedger.open(root);
        story.resolve(receipt, false);
        check(story.progress("team:a") == 6, "unpaid intent cancels");
        receipt = story.reserve("team:a", 7, player, 10, java.util.Map.of("minecraft:cooked_cod", 2), 100);
        story.resolve(receipt, true);
        story = ServerStoryLedger.open(root);
        check(story.progress("team:a") == 7 && story.completed("team:a", 7).equals(receipt), "paid intent survives");
        check(story.reserve("team:a", 7, player, 11, java.util.Map.of("minecraft:cooked_cod", 2), 100) == null, "no duplicate payment");
        var isolated = ServerStoryLedger.open(root.resolve("other-save"));
        check(isolated.progress("team:a") == 0 && isolated.completed("team:a", 7) == null, "world isolation");
        var temp = root.resolve("data/townmarket910/server-story.json.tmp");
        Files.createDirectory(temp);
        try {
            try { story.advance("team:a", 8); throw new AssertionError("fault not injected"); }
            catch (java.io.IOException expected) { }
            check(story.progress("team:a") == 7, "failed write does not move in-memory state");
        } finally { Files.delete(temp); }
        check(story.advance("team:a", 8), "continue after write fault");
        story.remember(player, "warehouse-transfer");
        story = ServerStoryLedger.open(root);
        check(story.knows(player, "warehouse-transfer") && !story.knows(UUID.randomUUID(), "warehouse-transfer")
                && !isolated.knows(player, "warehouse-transfer"), "personal evidence survives reload and stays isolated");
        for (int i = 9; i < 33; i++) check(story.advance("team:a", i), "advance " + i);
        check(story.pick("team:a", false, "soup"), "pick trial");
        check(story.advance("team:a", 34), "verify soup stock");
        check(story.reviseTrial("team:a", "pastry") && story.progress("team:a") == 33, "changed trial must recheck stock");
        check(story.advance("team:a", 34), "verify new stock");
        var trial = story.reserve("team:a", 35, player, 10, java.util.Map.of("townmarket910:night_market_pastry", 3), 0);
        check(!story.reviseTrial("team:a", "soup"), "can't revise once debit reserved");
        story.resolve(trial, true);
        for (int i = 36; i <= 38; i++) check(story.advance("team:a", i), "advance " + i);
        check(story.pick("team:a", true, "pastry") && story.openMarket("team:a", 10, 2), "record first opening");
        var themes = java.util.List.of("fish_soup", "tree_baking", "north_delivery", "repair_crate");
        for (int i = 0; i < themes.size(); i++) {
            long day = 10 + i * 2;
            var period = NightMarket.current(10, day, 2);
            check(period.id().equals(i + "/" + themes.get(i)) && period.expiresDay() == day + 2, "rotation start and expiry " + i);
            var goods = java.util.Map.of("minecraft:apple", 1);
            var night = story.reserveRotation("team:a", period.id(), player, day, goods, 0);
            check(night != null, "reserve current rotation");
            story = ServerStoryLedger.open(root);
            check(story.reserveRotation("team:a", period.id(), UUID.randomUUID(), day, goods, 0) == null, "pending blocks second actor");
            story.resolve(night, true);
            check(story.reserveRotation("team:a", period.id(), player, day, goods, 0) == null, "rotation completed once");
            check(story.completedRotation("team:a", period.id()).equals(night), "order receipt saved");
        }
        check(NightMarket.current(10, 18, 2).id().equals("4/fish_soup"), "theme repeats but order ID does not");
        check(story.progress("team:a") == 40 && story.recentRotations("team:a", 8).size() == 4 && isolated.opening() == null,
                "night receipts don't mutate chapter progress or another world");
        System.out.println("ServerStoryTest passed: 40 steps, personal evidence, trial change, first opening and four rotating receipts");
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
