package com.starsleap.townmarket;

import java.nio.file.Files;
import java.util.UUID;

public final class ServerStoryTest {
    public static void main(String[] args) throws Exception {
        var tasks = ServerStoryPlan.load(ServerStory.class.getResourceAsStream("/townmarket910/server-story.json"));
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
        var marketFile = root.resolve("data/townmarket910/teams.json");
        var teams = TeamStore.load(marketFile);
        var team = new MarketState();
        teams.teams.put("a", team);
        team.setBalanceCents(500);
        check(teams.save(marketFile), "baseline balance saved");
        var paid = story.reserveRotation("team:a", "4/fish_soup", player, 18,
                java.util.Map.of("minecraft:cooked_cod", 4), 125, 20L);
        var blockedPath = marketFile.resolveSibling("teams.json.tmp");
        Files.createDirectory(blockedPath);
        try {
            check(!teams.creditStory(marketFile, paid, false, 20), "failed market write keeps receipt pending");
            check(team.balanceCents() == 500 && team.tradePrice("minecraft:cooked_cod", false).soldToday == 0,
                    "failed market write restores balance and quota");
        } finally { Files.delete(blockedPath); }
        check(teams.creditStory(marketFile, paid, false, 20), "retry pays the original team");
        teams = TeamStore.load(marketFile);
        check(teams.creditStory(marketFile, paid, false, 20), "credit replay is idempotent");
        team = teams.teams.get("a");
        check(team.balanceCents() == 625 && team.tradePrice("minecraft:cooked_cod", false).soldToday == 4,
                "balance and shared quota are committed exactly once");
        story = ServerStoryLedger.open(root);
        story.resolve(paid, true);
        check(story.completedRotation("team:a", paid.order()).marketDay().equals(20L), "paid receipt retains the quota day");
        var late = story.reserveRotation("team:a", "5/tree_baking", player, 20,
                java.util.Map.of("minecraft:egg", 2), 100, 20L);
        check(teams.creditStory(marketFile, late, false, 21), "late recovery pays original quote");
        check(team.balanceCents() == 725 && team.tradePrice("minecraft:egg", false).soldToday == 0,
                "late recovery leaves the new day's quota alone");
        check(story.rotationStatus("team:a", "6/road_delivery", player).state() == ServerStoryLedger.RotationState.PENDING,
                "an older unresolved delivery still blocks the current team round");
        var solo = UUID.randomUUID();
        var solo2 = UUID.randomUUID();
        check(story.rotationStatus("team:b", "6/road_delivery", solo).state() == ServerStoryLedger.RotationState.OPEN,
                "new rotation is offered");
        var soloOrder = story.reserveRotation("solo:" + solo, "6/road_delivery", solo, 22,
                java.util.Map.of("minecraft:lantern", 2), 87, 22L);
        check(soloOrder != null, "solo order is available");
        check(story.rotationStatus(soloOrder.account(), soloOrder.order(), solo).state() == ServerStoryLedger.RotationState.PENDING,
                "account views its pending receipt");
        check(story.rotationStatus("team:a", soloOrder.order(), solo).state() == ServerStoryLedger.RotationState.OTHER_ACCOUNT,
                "changing account shows the earlier receipt before buying or delivering");
        check(story.reserveRotation("team:a", soloOrder.order(), solo, 22, soloOrder.goods(), 87, 22L) == null,
                "changing account cannot bypass pending rotation");
        check(teams.creditStory(marketFile, soloOrder, false, 22), "solo paid into isolated market");
        story.resolve(soloOrder, true);
        var rotation = story.rotationStatus(soloOrder.account(), soloOrder.order(), solo);
        check(rotation.state() == ServerStoryLedger.RotationState.COMPLETED && rotation.receipt().id().equals(soloOrder.id()),
                "completed round exposes its original receipt instead of new quotes");
        check(story.rotationStatus("team:b", soloOrder.order(), solo2).state() == ServerStoryLedger.RotationState.OPEN,
                "an unrelated actor can fulfill the team order");
        check(story.reserveRotation("team:a", soloOrder.order(), solo, 22, soloOrder.goods(), 87, 22L) == null,
                "changing account cannot claim a second time");
        check(story.reserveRotation("solo:" + solo2, soloOrder.order(), solo2, 22, soloOrder.goods(), 87, 22L) != null,
                "different solo visitor can still settle");
        var reloaded = TeamStore.load(marketFile);
        check(reloaded.creditStory(marketFile, soloOrder, false, 22), "solo retry after restart is idempotent");
        check(reloaded.storyMarket(soloOrder.account()).balanceCents() == 87
                && reloaded.storyMarket("solo:" + solo2).balanceCents() == 0 && reloaded.defaultTeam().balanceCents() == 0,
                "players and default account have separate balances");
        check(reloaded.storyMarket(soloOrder.account()).tradePrice("minecraft:lantern", false).soldToday == 2,
                "solo replay did not double count quota");
        var secondWorldTeams = TeamStore.load(root.resolve("other-save/data/townmarket910/teams.json"));
        check(!secondWorldTeams.storySettlements.containsKey(paid.id().toString()), "payments stay in the original world");

        check(story.progress("team:a") == 40 && story.recentRotations("team:a", 8).size() == 5 && isolated.opening() == null,
                "night receipts don't mutate chapter progress or another world");
        var leader = UUID.randomUUID();
        var member = UUID.randomUUID();
        var privateTeam = reloaded.createTeam(leader, "Public warehouse");
        check(reloaded.joinTeam(member, privateTeam), "second member joins");
        String account = "team:" + privateTeam.id;
        var anchor = new TeamWarehouse.Anchor("minecraft:overworld", 123L, UUID.randomUUID());
        var grant = new TeamWarehouse.Grant(anchor, UUID.randomUUID(), leader);
        check(!reloaded.setWarehouseGrant(marketFile, member, grant), "ordinary member cannot grant");
        check(reloaded.setWarehouseGrant(marketFile, leader, grant), "leader authorizes marked anchor");
        reloaded = TeamStore.load(marketFile);
        check(grant.equals(reloaded.warehouseGrant(privateTeam.id)) && secondWorldTeams.warehouseGrant(privateTeam.id) == null,
                "grant survives reload and stays in world");
        check(reloaded.setWarehouseGrant(marketFile, leader, null), "leader can revoke");
        check(TeamStore.load(marketFile).warehouseGrant(privateTeam.id) == null, "revocation survives reload");
        for (int i = 1; i <= 22; i++) check(story.advance(account, i), "advance separate account " + i);
        var one = java.util.Map.of(TeamWarehouse.PRESERVES, 1);
        var two = java.util.Map.of(TeamWarehouse.PRESERVES, 2);
        var first = story.reserve(account, 23, leader, 23, one, 0);
        story.resolve(first, true);
        story = ServerStoryLedger.open(root);
        check(story.progress(account) == 22 && story.preservesDue(account) == 1, "partial survives reload without unlocking 024");
        check(story.reserve(account, 23, member, 24, two, 0) == null, "cannot deliver above amount due");
        var last = story.reserveWarehouse(account, member, 24, one, anchor.receiptSource());
        check(last != null && !story.reconcileWarehouse(last.id(), 2, "test", "observed"), "reject excess recovery");
        check(story.reconcileWarehouse(last.id(), 1, "test", "verified AE deltas"), "observed AE recovery");
        check(!story.reconcileWarehouse(last.id(), 1, "test", "same evidence"), "recovery is idempotent");
        story = ServerStoryLedger.open(root);
        check(story.progress(account) == 23 && story.preservesDue(account) == 0 && story.preservesBatches(account).size() == 2,
                "one desk batch + one AE batch complete once");
        var deposit = new TeamWarehouse.Deposit(UUID.randomUUID(), leader, anchor, TeamWarehouse.PRESERVES, 9, 3, -1);
        reloaded.pendingAeDeposits.put(leader, deposit);
        check(reloaded.save(marketFile), "persist ambiguous deposit");
        reloaded = TeamStore.load(marketFile);
        check(!reloaded.reconcileDeposit(marketFile, deposit.id(), 4, "test", "over the attempt"), "reject deposit over attempt");
        check(reloaded.reconcileDeposit(marketFile, deposit.id(), 2, "test", "two in AE and two debit"), "partial deposit audit");
        reloaded = TeamStore.load(marketFile);
        check(reloaded.lastAeDeposits.get(leader).applied() == 2 && !reloaded.pendingAeDeposits.containsKey(leader)
                && !reloaded.reconcileDeposit(marketFile, deposit.id(), 2, "test", "replay"), "deposit recovery persists once");
        System.out.println("ServerStoryTest passed: 40 steps, personal evidence, trial change, first opening, four rotating receipts, grant persistence, split warehouse delivery and recovery");
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
