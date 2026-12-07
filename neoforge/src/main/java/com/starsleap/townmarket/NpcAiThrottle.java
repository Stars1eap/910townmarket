package com.starsleap.townmarket;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

final class NpcAiThrottle {
    private static final String LAST_REPATH_KEY = "townmarket910_last_repath";

    private NpcAiThrottle() {
    }

    static boolean shouldThink(Mob mob) {
        Player nearby = mob.level().getNearestPlayer(mob, 32.0);
        if (nearby != null) {
            return true;
        }
        return Math.floorMod(mob.tickCount + mob.getId(), 20) == 0;
    }

    static boolean canRepath(Mob mob) {
        if (mob.getNavigation().isInProgress()) {
            return false;
        }
        var server = mob.level().getServer();
        long now = server == null ? mob.level().getGameTime() : server.getTickCount();
        long last = mob.getPersistentData().getLongOr(LAST_REPATH_KEY, Long.MIN_VALUE);
        if (last == Long.MIN_VALUE || now < last || now - last >= 100L) {
            mob.getPersistentData().putLong(LAST_REPATH_KEY, now);
            return true;
        }
        return false;
    }

    static void markRepath(Mob mob) {
        var server = mob.level().getServer();
        long now = server == null ? mob.level().getGameTime() : server.getTickCount();
        mob.getPersistentData().putLong(LAST_REPATH_KEY, now);
    }
}
