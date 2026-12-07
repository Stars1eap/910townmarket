package com.starsleap.townmarket;

/** Administrative footprint only: independent of altitude and with no restrictions. */
final class TownTerritory {
    private TownTerritory() {}

    static boolean contains(int originX, int originZ, int extent, int x, int z) {
        return Math.abs((long) x - originX) <= extent && Math.abs((long) z - originZ) <= extent;
    }

    static double distanceTo(int originX, int originZ, int extent, int x, int z) {
        long dx = Math.max(0L, Math.abs((long) x - originX) - extent);
        long dz = Math.max(0L, Math.abs((long) z - originZ) - extent);
        return Math.hypot(dx, dz);
    }
}
