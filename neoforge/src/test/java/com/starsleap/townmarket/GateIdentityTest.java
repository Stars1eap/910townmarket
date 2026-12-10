package com.starsleap.townmarket;

import java.nio.file.Files;
import java.util.UUID;

public final class GateIdentityTest {
    public static void main(String[] args) throws Exception {
        var choices = TownVisitProfile.Identity.values();
        if (choices.length != 4) throw new AssertionError("four admissible identities");
        for (int i = 0; i < choices.length; i++) {
            var choice = choices[i];
            if (choice.eligible(false, false, false) != (i == 0)) throw new AssertionError(choice);
            if (!choice.eligible(true, true, true)) throw new AssertionError(choice);
        }
        if (!choices[1].eligible(true, false, false) || choices[1].eligible(false, true, true)) throw new AssertionError("template history");
        if (!choices[2].eligible(false, true, false) || choices[2].eligible(true, false, true)) throw new AssertionError("End entry history");
        if (!choices[3].eligible(false, false, true) || choices[3].eligible(true, true, false)) throw new AssertionError("dragon history");
        var profile = new TownVisitProfile();
        if (!profile.register(choices[0]) || profile.register(choices[3])) throw new AssertionError("one registration");

        var dir = Files.createTempDirectory("tm910-gate");
        var a = dir.resolve("a/data/townmarket910/teams.json");
        var b = dir.resolve("b/data/townmarket910/teams.json");
        UUID player = UUID.randomUUID(), second = UUID.randomUUID(), third = UUID.randomUUID();
        TeamStore store = new TeamStore();
        check(store.save(a), "baseline save");
        check(new TeamStore().save(b), "separate world");
        store.pendingInvites.put(player.toString(), "old-invite");
        var blocked = a.resolveSibling("teams.json.tmp");
        Files.createDirectory(blocked);
        check(!store.finishGateRegistration(a, player, "Tester", choices[0], "Test-team"), "reject failed write");
        check(!store.hasTeam(player) && store.visitor(player).identity() == null, "rollback both team and identity");
        check("old-invite".equals(store.pendingInvites.get(player.toString())), "restore pending invite");
        Files.delete(blocked);
        check(!store.finishGateRegistration(a, player, "Tester", choices[0], "bad name"), "reject invalid name");
        check(store.finishGateRegistration(a, player, "Tester", choices[0], "Test-team"), "register and create together");
        check(!store.finishGateRegistration(a, player, "Tester", choices[3], "Test-team2"), "reject repeated submission");
        check(!store.finishGateRegistration(a, second, "Other", choices[0], "test-team"), "reject case-insensitive duplicate");
        var oldTeam = store.createTeam(second, "Existing");
        check(store.finishGateRegistration(a, second, "Other", choices[2], ""), "confirm existing team");
        check(store.teamFor(second) == oldTeam, "keep existing team data");
        check(store.visitor(third).register(choices[3]) && store.save(a), "save legacy identity");
        var loaded = TeamStore.load(a);
        check(loaded.hasTeam(player) && loaded.visitor(player).identity() == choices[0], "both survived reload");
        check(loaded.visitor(player).standing() == 2 && loaded.visitor(second).standing() == 6, "record affinity");
        check(loaded.visitor(third).standing() == choices[3].standing, "retain legacy affinity");
        var independent = TeamStore.load(b);
        check(!independent.hasTeam(player) && independent.visitor(player).identity() == null, "save isolation");
        System.out.println("Gate identities, registration transaction, legacy compatibility and world isolation passed");
    }

    private static void check(boolean pass, String message) {
        if (!pass) throw new AssertionError(message);
    }
}
