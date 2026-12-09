package com.starsleap.townmarket;

import com.ibm.icu.text.Transliterator;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

final class PinyinSearch {
    private static final int MAX_CACHE_SIZE = 20_000;
    private static final UnaryOperator<String> HAN_TO_LATIN = createTransliterator();

    private static UnaryOperator<String> createTransliterator() {
        try {
            return OptionalIcu.create();
        } catch (LinkageError unavailableOnDedicatedServer) {
            return UnaryOperator.identity();
        }
    }

    // Keep ICU references out of the class that must load on a dedicated server.
    private static final class OptionalIcu {
        static UnaryOperator<String> create() {
            return Transliterator.getInstance("Han-Latin; NFD; [:Nonspacing Mark:] Remove; NFC; Lower()")::transliterate;
        }
    }
    private static final Map<String, MatchIndex> INDEX_CACHE = new ConcurrentHashMap<>();

    private PinyinSearch() {
    }

    static boolean matches(String text, String query) {
        return matchesNormalized(text, normalizeQuery(query));
    }

    static boolean matchesNormalized(String text, String needle) {
        if (needle.isBlank()) {
            return true;
        }
        MatchIndex index = index(text);
        if (index.source().contains(needle)) {
            return true;
        }
        if (index.pinyin().contains(needle)) {
            return true;
        }
        return index.initials().contains(needle);
    }

    static String normalizeQuery(String value) {
        return normalize(value);
    }

    static MatchIndex index(String text) {
        String value = text == null ? "" : text;
        MatchIndex cached = INDEX_CACHE.get(value);
        if (cached != null) {
            return cached;
        }
        if (INDEX_CACHE.size() > MAX_CACHE_SIZE) {
            INDEX_CACHE.clear();
        }
        String source = normalize(value);
        String pinyin = containsHan(value)
                ? normalize(HAN_TO_LATIN.apply(value))
                : source;
        StringBuilder initials = new StringBuilder();
        for (String part : pinyin.split("\\s+")) {
            if (!part.isBlank()) {
                initials.append(part.charAt(0));
            }
        }
        MatchIndex created = new MatchIndex(source, pinyin, initials.toString());
        INDEX_CACHE.put(value, created);
        return created;
    }

    private static boolean containsHan(String value) {
        return value.codePoints().anyMatch(code -> code >= 0x4E00 && code <= 0x9FFF);
    }

    private static String normalize(String value) {
        return value == null
                ? ""
                : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\p{IsHan}]", "");
    }

    record MatchIndex(String source, String pinyin, String initials) {
    }
}
