package com.starsleap.townmarket;

import java.util.EnumMap;

/** Ephemeral player state; an unstable candidate never replaces the current region. */
final class TownRegionPresence {
    private static final int ENTER_TICKS = 8;
    private static final int EXIT_TICKS = 16;
    private static final int REPEAT_TICKS = 100;
    private final EnumMap<TownRegion, Long> lastAnnouncement = new EnumMap<>(TownRegion.class);
    private TownRegion current = TownRegion.NONE;
    private TownRegion candidate = TownRegion.NONE;
    private long candidateSince;

    TownRegion sample(TownRegion region, long tick) {
        if (region != candidate) {
            candidate = region;
            candidateSince = tick;
        }
        if (candidate == current || tick - candidateSince < (candidate == TownRegion.NONE ? EXIT_TICKS : ENTER_TICKS)) {
            return TownRegion.NONE;
        }
        current = candidate;
        if (current == TownRegion.NONE) return TownRegion.NONE;
        Long previous = lastAnnouncement.get(current);
        if (previous != null && tick - previous < REPEAT_TICKS) return TownRegion.NONE;
        lastAnnouncement.put(current, tick);
        return current;
    }

    void reset() {
        current = candidate = TownRegion.NONE;
        candidateSince = 0;
        lastAnnouncement.clear();
    }
}
