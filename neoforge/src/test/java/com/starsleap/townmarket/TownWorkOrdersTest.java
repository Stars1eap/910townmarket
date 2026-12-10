package com.starsleap.townmarket;

import java.nio.file.Files;
import java.util.HashMap;
import java.util.UUID;

final class TownWorkOrdersTest {
    public static void main(String[] args) throws Exception {
        var state = new HashMap<String, String>();
        var player = UUID.fromString("00000000-0000-0000-0000-000000000001");
        var other = UUID.fromString("00000000-0000-0000-0000-000000000002");
        check(TownWorkPlan.step(state, player, "innkeeper", 4) == null, "needs Ajiu's introduction");
        move(state, player, "vendor", 4, TownWorkPlan.INTRO);
        check(TownWorkPlan.step(state, player, "innkeeper", 4) == null, "finish the first order before follow-ups");
        var delivery = TownWorkPlan.step(state, player, "vendor", 4);
        check(delivery != null && delivery.name().equals("FIRST_SUPPLY") && delivery.count() == 4,
                "accepting the ledger opens an immediate four-cobblestone order");
        check(TownWorkPlan.journal(state, player, 4).getFirst().contains("4 个圆石"), "journal names the material");
        move(state, player, "vendor", 4, delivery);
        var reward = TownWorkPlan.step(state, player, "vendor", 4);
        check(reward != null && reward.name().equals("FIRST_REWARD"), "delivery unlocks a same-day reward");
        check(TownWorkPlan.step(new HashMap<>(state), player, "vendor", 5) == reward, "pending reward survives reload");
        check(TownWorkPlan.step(state, other, "vendor", 4) == TownWorkPlan.INTRO, "first order does not leak to teammates");
        move(state, player, "vendor", 4, reward);
        check(TownWorkPlan.step(state, player, "vendor", 4) == null, "no second first-order reward");
        var legacy = new HashMap<String, String>();
        legacy.put(player + "|civic-work:ledger", "open");
        legacy.put(player + "|civic-work:lamp", "prepared");
        check(TownWorkPlan.step(legacy, player, "town_patrol", 4) == TownWorkPlan.PATROL_REVIEW,
                "upgraded players may finish their already-prepared lamp");
        check(TownWorkPlan.step(legacy, player, "vendor", 4) == null, "old open ledgers never repeat onboarding");
        check(TownWorkPlan.step(state, player, "guard", 4) == null, "ordinary guard cannot sign");
        check(TownWorkPlan.step(state, player, "town_patrol", 4) == null, "cannot sign before smith prepares the lamp");
        move(state, player, "innkeeper", 4, TownWorkPlan.INN_START);
        var meal = TownWorkPlan.step(state, player, "innkeeper", 4);
        check(meal == TownWorkPlan.INN_SUPPLY && meal.count() == 6 && meal.count() > 5, "wheat requirement is explicit");
        move(state, player, "innkeeper", 4, meal);
        check(TownWorkPlan.step(state, player, "innkeeper", 4) == null, "no same-day meal reward");
        check(TownWorkPlan.step(state, player, "innkeeper", 3) == null, "rewinding time cannot release reward");
        move(state, player, "innkeeper", 5, TownWorkPlan.INN_REVIEW);
        check(TownWorkPlan.step(state, player, "innkeeper", 6) == null, "no duplicate meal reward");
        move(state, player, "blacksmith", 5, TownWorkPlan.SMITH_START);
        move(state, player, "blacksmith", 5, TownWorkPlan.SMITH_SUPPLY);
        move(state, player, "town_patrol", 5, TownWorkPlan.PATROL_REVIEW);
        check(TownWorkPlan.step(state, player, "town_patrol", 5) == null, "all patrols share a single sign-off");
        move(state, player, "vendor", 5, TownWorkPlan.CLOSE);
        check(TownWorkPlan.step(state, player, "vendor", 5) == null, "no duplicate closing reward");
        check(TownWorkPlan.step(state, other, "vendor", 5) == TownWorkPlan.INTRO, "another player is independent");
        check(TownWorkPlan.step(new HashMap<>(), player, "vendor", 5) == TownWorkPlan.INTRO, "another save is independent");
        check(TownWorkPlan.step(new HashMap<>(state), player, "vendor", 5) == null, "reload preserves progress");
        check(!state.containsKey(player + "|errand:innkeeper"), "legacy errands remain untouched");
        var a = Files.createTempDirectory("tm910-civic-save-a").resolve("data/townmarket910/teams.json");
        var b = Files.createTempDirectory("tm910-civic-save-b").resolve("data/townmarket910/teams.json");
        check(!TownErrandProgress.advance(state, player, "fisher", false, () -> false), "failed acceptance");
        check(!TownErrandProgress.advance(state, player, "fisher", true, () -> true), "cannot finish an unaccepted task");
        check(TownErrandProgress.advance(state, player, "fisher", false, () -> true), "accept independent career task");
        check(!TownErrandProgress.advance(state, player, "fisher", true, () -> false), "failed settlement can be retried");
        check(!TownErrandProgress.advance(state, other, "fisher", true, () -> true), "another player cannot claim it");
        check(TownErrandProgress.advance(state, player, "fisher", true, () -> true), "settle once");
        check(!TownErrandProgress.advance(state, player, "fisher", true, () -> true), "no duplicate settlement");
        check("delivered".equals(TownErrandProgress.current(state, player, "fisher")), "payment leaves a story follow-up");
        var firstSave = new TeamStore();
        firstSave.dialogueNodes.putAll(state);
        firstSave.dialogueNodes.put(player + "|errand:innkeeper", "done");
        check(firstSave.save(a), "persist the civic work and legacy errand together");
        check(new TeamStore().save(b), "persist an independent world");
        var reloaded = TeamStore.load(a).dialogueNodes;
        check(TownWorkPlan.step(reloaded, player, "vendor", 6) == null, "actual save keeps the completed route");
        check(!TownErrandProgress.advance(reloaded, player, "fisher", true, () -> true), "completed career task survives reload");
        check(!TownErrandProgress.close(reloaded, player, "fisher", () -> false), "failed closure can be retried");
        check(TownErrandProgress.close(reloaded, player, "fisher", () -> true), "follow up after restart");
        check(!TownErrandProgress.close(reloaded, player, "fisher", () -> true), "no repeated closure");
        check(!TownErrandProgress.close(reloaded, player, "innkeeper", () -> true), "legacy paid work stays complete");
        check("done".equals(reloaded.get(player + "|errand:innkeeper")), "legacy key survives round trip");
        check(TownWorkPlan.step(TeamStore.load(b).dialogueNodes, player, "vendor", 6) == TownWorkPlan.INTRO,
                "actual second save has no civic progress");
        check(TownWorkPlan.journal(reloaded, player, 6).getFirst().contains("已合上"), "journal reflects completion");
        System.out.println("Three civic story routes passed progression and isolation checks");
    }

    private static void move(HashMap<String, String> state, UUID player, String role, long day, TownWorkPlan expected) {
        var step = TownWorkPlan.step(state, player, role, day);
        check(step == expected, "expected " + expected + " from " + role + ", got " + step);
        check(!step.commit(state, player, day, () -> false), "reject persistence failure");
        check(TownWorkPlan.step(state, player, role, day) == step, "failed save must leave the same step available");
        check(step.commit(state, player, day, () -> true), "apply " + step);
        check(!step.commit(state, player, day, () -> true), "stale quote cannot advance again");
    }

    private static void check(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }
}
