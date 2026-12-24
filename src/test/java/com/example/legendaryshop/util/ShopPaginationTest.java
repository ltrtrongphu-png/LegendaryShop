package com.example.legendaryshop.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShopPaginationTest {
    @Test
    void alwaysProvidesAtLeastOnePage() {
        assertEquals(1, ShopPagination.pageCount(0));
        assertEquals(1, ShopPagination.pageCount(1));
    }

    @Test
    void pageCountIncreasesAtThirtySevenEntries() {
        assertEquals(1, ShopPagination.pageCount(36));
        assertEquals(2, ShopPagination.pageCount(37));
        assertEquals(3, ShopPagination.pageCount(73));
    }

    @Test
    void clampsPageAndCalculatesVisibleRange() {
        assertEquals(0, ShopPagination.clampPage(-5, 37));
        assertEquals(1, ShopPagination.clampPage(20, 37));
        assertEquals(36, ShopPagination.startIndex(1));
        assertEquals(1, ShopPagination.visibleCount(37, 1));
        assertEquals(0, ShopPagination.visibleCount(37, 2));
    }
}
