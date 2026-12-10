package com.starsleap.townmarket;

/** Defaults for the current browsing session; not an economy or save-data reset. */
record MarketBrowseHome(String category, int page, String query, boolean hideLocked) {
    static MarketBrowseHome forCounter(boolean counter) {
        return new MarketBrowseHome("all", 1, "", !counter);
    }
}
