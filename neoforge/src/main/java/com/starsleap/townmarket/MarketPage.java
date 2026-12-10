package com.starsleap.townmarket;

/** A clamped, nonempty page range, including for an empty catalog. */
record MarketPage(int current, int pages, int start, int end, int total) {
    static MarketPage of(int total, int requested, int size) {
        if (total < 0 || size <= 0) throw new IllegalArgumentException("Invalid catalog size");
        int pages = total == 0 ? 1 : 1 + (total - 1) / size;
        int current = Math.clamp(requested, 1, pages);
        int start = (current - 1) * size;
        int end = start + Math.min(size, total - start);
        return new MarketPage(current, pages, start, end, total);
    }
}
