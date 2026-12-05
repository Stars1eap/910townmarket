package com.starsleap.townmarket.client;

final class ResponsiveLayout {
    private ResponsiveLayout() {
    }

    static int size(
            int available,
            int preferred,
            int maximum,
            int expansionPercent
    ) {
        int safeAvailable = Math.max(1, available);
        int expanded = Math.max(
                preferred,
                safeAvailable * Math.max(0, Math.min(100, expansionPercent)) / 100
        );
        return Math.min(safeAvailable, Math.min(maximum, expanded));
    }
}
