package com.example.legendaryshop.util;

import java.util.Locale;

public final class ShopSearchMatcher {
    private ShopSearchMatcher() {
    }

    /**
     * Matches every query token against the combined searchable text. Underscores
     * and hyphens are treated as spaces so material keys are easy to search.
     */
    public static boolean matches(String query, String... candidates) {
        String normalizedQuery = normalize(query);
        if (normalizedQuery.isBlank() || candidates == null || candidates.length == 0) return false;

        StringBuilder searchable = new StringBuilder();
        for (String candidate : candidates) {
            if (candidate == null || candidate.isBlank()) continue;
            if (!searchable.isEmpty()) searchable.append(' ');
            searchable.append(normalize(candidate));
        }
        if (searchable.isEmpty()) return false;

        String searchableText = searchable.toString();
        for (String token : normalizedQuery.split("\\s+")) {
            if (!searchableText.contains(token)) return false;
        }
        return true;
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return value.toLowerCase(Locale.ROOT)
                .replace('_', ' ')
                .replace('-', ' ')
                .replaceAll("\\s+", " ")
                .trim();
    }
}