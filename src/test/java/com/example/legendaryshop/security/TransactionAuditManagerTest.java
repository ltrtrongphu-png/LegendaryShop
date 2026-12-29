package com.example.legendaryshop.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
