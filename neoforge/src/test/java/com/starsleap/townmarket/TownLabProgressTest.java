package com.starsleap.townmarket;

import java.nio.file.Files;

public final class TownLabProgressTest {
    public static void main(String[] args) throws Exception {
        var parent = Files.createTempDirectory("910-lab-isolation-");
        var a = parent.resolve("world-a/data/townmarket910/labs");
        var b = parent.resolve("world-b/data/townmarket910/labs");
        var player = java.util.UUID.fromString("2b73885b-5097-4f41-9d68-707cd6cb86ca");
        var blank = TownLabProgress.load(a, player);
        demand(blank.finishStory() == null && blank.listenAtMill() == null, "out-of-order storytelling");
        var invitation = blank.meetMayor();
        var privateBranch = invitation.choose(false).listenAtMill().finishStory();
        var publicBranch = invitation.choose(true).listenAtMill().finishStory();
        demand(privateBranch.story() == 6 && publicBranch.story() == 7, "two remembered endings");
        demand(privateBranch.choose(true) == null && privateBranch.finishStory() == null, "cannot farm or overwrite story");
        demand(TownLabProgress.day(17_999) + 1 == TownLabProgress.day(18_000), "calendar really advances at game midnight");
        var stocked = privateBranch.takeKit().deliver(TownLabProgress.day(17_999));
        demand(stocked.buy() == null && stocked.deliver(TownLabProgress.day(17_999)) == null, "stage requires another game day");
        demand(stocked.deliver(TownLabProgress.day(17_999) - 1) == null, "time reversal cannot grant progress");
        stocked = stocked.deliver(TownLabProgress.day(18_000));
        demand(stocked.tier() == 2 && stocked.deliver(99) == null, "two real milestones, not unbounded points");
        stocked = stocked.buy();
        demand(stocked.bought() && stocked.buy() == null && stocked.takeKit() == null, "one-time sample stock and starter kit");
        stocked.save(a, player);
        demand(stocked.equals(TownLabProgress.load(a, player)), "reload preserves played choices");
        demand(blank.equals(TownLabProgress.load(b, player)), "another save starts blank for same UUID");
        demand(blank.equals(TownLabProgress.load(a, java.util.UUID.randomUUID())), "another player starts blank");
        var works = TownLabProgress.Works.SURVEYED;
        works.save(a);
        demand(works == TownLabProgress.Works.load(a), "shared project waiting for delivery survives reload");
        TownLabProgress.Works.BUILT.save(a);
        demand(TownLabProgress.Works.BUILT == TownLabProgress.Works.load(a), "shared bridge remains built after reload");
        demand(TownLabProgress.Works.BROKEN == TownLabProgress.Works.load(b), "no infrastructure leaks into another save");
        System.out.println("910 Lab: branching story, independent progression, game midnight, finite stock and cross-world isolation passed");
    }

    private static void demand(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }
}
