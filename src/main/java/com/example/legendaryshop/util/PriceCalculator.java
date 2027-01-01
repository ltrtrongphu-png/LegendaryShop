package com.example.legendaryshop.util;

/** Validates unit prices and prevents invalid totals and multiplication overflow. */
public final class PriceCalculator {
    private PriceCalculator() {
    }

    public static double total(double unitPrice, int quantity) {
        if (!Double.isFinite(unitPrice) || unitPrice <= 0.0 || quantity < 1) return Double.NaN;
        double total = unitPrice * quantity;
        return Double.isFinite(total) && total > 0.0 ? total : Double.NaN;
    }

    public static boolean isValidUnitPrice(double unitPrice) {
        return Double.isFinite(unitPrice) && unitPrice > 0.0;
    }

    /** Shards are charged as integer units; fractional prices must not be advertised as purchasable. */
    public static boolean isValidWholeNumberUnitPrice(double unitPrice) {
        return isValidUnitPrice(unitPrice) && unitPrice == Math.rint(unitPrice) && unitPrice <= 0x1.0p53;
    }
}
