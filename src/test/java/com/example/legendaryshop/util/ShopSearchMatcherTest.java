package com.example.legendaryshop.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShopSearchMatcherTest {
    @Test
    void matchesMaterialNamesWithSeparators() {
        assertTrue(ShopSearchMatcher.matches("diamond sword", "DIAMOND_SWORD"));
    }

    @Test
    void requiresEveryQueryWord() {
        assertTrue(ShopSearchMatcher.matches("end pearl", "ENDER_PEARL", "end"));
        assertFalse(ShopSearchMatcher.matches("diamond sword", "DIAMOND_PICKAXE"));
    }

    @Test
    void matchesAcrossSeveralCandidates() {
        assertTrue(ShopSearchMatcher.matches("nether spawner", "Nether", "Zombie Spawner"));
    }

    @Test
    void rejectsEmptyQueryAndMissingCandidates() {
        assertFalse(ShopSearchMatcher.matches(" ", "DIAMOND"));
        assertFalse(ShopSearchMatcher.matches("diamond", (String[]) null));
        assertFalse(ShopSearchMatcher.matches("diamond"));
    }
}