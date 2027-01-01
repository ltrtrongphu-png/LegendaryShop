package com.example.legendaryshop.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransactionAuditManagerTest {
    @Test
    void parsesQuotedFieldsAndCommas() {
        assertEquals(List.of("2026-12-29T10:00:00Z", "PURCHASE", "uuid", "Player",
                        "DIAMOND, BLOCK", "2", "MONEY", "50.0"),
                TransactionAuditManager.parseCsvLine("\"2026-12-29T10:00:00Z\",\"PURCHASE\",\"uuid\",\"Player\",\"DIAMOND, BLOCK\",2,\"MONEY\",50.0"));
    }

    @Test
    void parsesEscapedQuotes() {
        assertEquals(List.of("SELL_HAND", "Name \"Test\""),
                TransactionAuditManager.parseCsvLine("\"SELL_HAND\",\"Name \"\"Test\"\"\""));
    }
    
    @Test
    void rejectsMalformedOrImpossibleTransactionRows() {
        assertTrue(TransactionAuditManager.isValidHistoryRecord(
                "PURCHASE", 2, "MONEY", 15.0, "food:apple", "Player"));
        assertTrue(TransactionAuditManager.isValidHistoryRecord(
                "SELL_ALL", 64, "MONEY", 32.0, "sell-all", "Player"));
        assertFalse(TransactionAuditManager.isValidHistoryRecord(
                "PURCHASE", 0, "MONEY", 15.0, "food:apple", "Player"));
        assertFalse(TransactionAuditManager.isValidHistoryRecord(
                "PURCHASE", 2, "MONEY", Double.NaN, "food:apple", "Player"));
        assertFalse(TransactionAuditManager.isValidHistoryRecord(
                "REFUND", 2, "MONEY", 15.0, "food:apple", "Player"));
        assertFalse(TransactionAuditManager.isValidHistoryRecord(
                "SELL_FAKE", 2, "MONEY", 15.0, "food:apple", "Player"));
        assertFalse(TransactionAuditManager.isValidHistoryRecord(
                "PURCHASE", 2, "TOKENS", 15.0, "food:apple", "Player"));
    }
}
