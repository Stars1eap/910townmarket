package com.starsleap.townmarket;

final class MarketPageTest {
    public static void main(String[] args) {
        check(MarketPage.of(0, 9, 15).equals(new MarketPage(1, 1, 0, 0, 0)));
        check(MarketPage.of(15, 1, 15).equals(new MarketPage(1, 1, 0, 15, 15)));
        check(MarketPage.of(31, 2, 15).equals(new MarketPage(2, 3, 15, 30, 31)));
        check(MarketPage.of(31, 99, 15).equals(new MarketPage(3, 3, 30, 31, 31)));
        check(MarketPage.of(4, 3, 15).equals(new MarketPage(1, 1, 0, 4, 4)));
        check(MarketPage.of(16, -8, 15).equals(new MarketPage(1, 2, 0, 15, 16)));
        var remote = MarketBrowseHome.forCounter(false);
        var counter = MarketBrowseHome.forCounter(true);
        check(remote.category().equals("all") && remote.page() == 1 && remote.query().isEmpty() && remote.hideLocked());
        check(counter.category().equals("all") && counter.page() == 1 && counter.query().isEmpty() && !counter.hideLocked());
        System.out.println("Market pagination boundaries passed");
    }

    private static void check(boolean passed) {
        if (!passed) throw new AssertionError("Invalid market pagination");
    }
}
