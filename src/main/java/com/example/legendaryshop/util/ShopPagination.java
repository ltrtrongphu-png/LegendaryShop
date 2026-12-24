package com.example.legendaryshop.util;

/** Shared page calculations for inventory menus. A chest has 36 content slots per paged view. */
public final class ShopPagination {
    public static final int PAGE_SIZE = 36;
    public static final int PREVIOUS_SLOT = 45;
    public static final int NEXT_SLOT = 53;
    public static final int PAGE_INFO_SLOT = 48;

    private ShopPagination() {
    }

    public static int pageCount(int itemCount) {
        if (itemCount <= 0) return 1;
        return (itemCount + PAGE_SIZE - 1) / PAGE_SIZE;
    }

    public static int clampPage(int page, int itemCount) {
        return Math.max(0, Math.min(page, pageCount(itemCount) - 1));
    }

    public static int startIndex(int page) {
        return Math.max(0, page) * PAGE_SIZE;
    }

    public static int visibleCount(int itemCount, int page) {
        int remaining = itemCount - startIndex(page);
        return Math.max(0, Math.min(PAGE_SIZE, remaining));
    }
}
