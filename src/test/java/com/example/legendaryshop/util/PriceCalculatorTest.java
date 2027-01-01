package com.example.legendaryshop.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PriceCalculatorTest {
    @Test
    void calculatesFiniteTotal() {
        assertEquals(37.5, PriceCalculator.total(2.5, 15), 0.000001);
    }

    @Test
    void rejectsNonPositivePrices() {
        assertTrue(Double.isNaN(PriceCalculator.total(0.0, 1)));
        assertTrue(Double.isNaN(PriceCalculator.total(-1.0, 2)));
    }

    @Test
    void rejectsInvalidQuantityAndNonFinitePrice() {
        assertTrue(Double.isNaN(PriceCalculator.total(1.0, 0)));
        assertTrue(Double.isNaN(PriceCalculator.total(Double.NaN, 1)));
        assertTrue(Double.isNaN(PriceCalculator.total(Double.POSITIVE_INFINITY, 1)));
    }

    @Test
    void rejectsMultiplicationOverflow() {
        assertTrue(Double.isNaN(PriceCalculator.total(Double.MAX_VALUE, 64)));
    }

    @Test
    void shardsPricesMustBePositiveWholeNumbers() {
        assertTrue(PriceCalculator.isValidWholeNumberUnitPrice(1.0));
        assertTrue(PriceCalculator.isValidWholeNumberUnitPrice(250.0));
        assertFalse(PriceCalculator.isValidWholeNumberUnitPrice(1.5));
        assertFalse(PriceCalculator.isValidWholeNumberUnitPrice(0.0));
        assertFalse(PriceCalculator.isValidWholeNumberUnitPrice(Double.NaN));
        assertFalse(PriceCalculator.isValidWholeNumberUnitPrice(0x1.0p53 + 2));
    }
}
