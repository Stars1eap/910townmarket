package com.starsleap.townmarket;

public final class PinyinDedicatedTest {
    public static void main(String[] args) {
        var index = PinyinSearch.index("城镇手册");
        if (!PinyinSearch.matches("城镇手册", "手册") || !index.pinyin().equals(index.source())
                || !PinyinSearch.matches("market_terminal", "terminal")) {
            throw new AssertionError("Direct search must keep working without ICU");
        }
        System.out.println("Dedicated search works without ICU");
    }
}
