package com.caissa.engine.search;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TranspositionTableTest {
    @Test
    void storesAndRetrievesEntry() {
        TranspositionTable table = new TranspositionTable(1);
        long key = 0x1234_5678_9ABCL;

        table.store(
                key,
                7,
                123,
                TranspositionTable.EXACT,
                42);

        int index = table.find(key);

        assertTrue(index >= 0);
        assertEquals(7, table.depth(index));
        assertEquals(123, table.score(index));
        assertEquals(42, table.move(index));
        assertEquals(TranspositionTable.EXACT, table.flag(index));
    }

    @Test
    void clearRemovesEntries() {
        TranspositionTable table = new TranspositionTable(1);
        long key = 99L;

        table.store(
                key,
                2,
                10,
                TranspositionTable.LOWER_BOUND,
                7);

        table.clear();

        assertEquals(-1, table.find(key));
        assertEquals(0, table.hashFull());
    }
}
