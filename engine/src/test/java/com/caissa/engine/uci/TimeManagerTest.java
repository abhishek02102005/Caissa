package com.caissa.engine.uci;

import com.caissa.engine.board.Colour;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimeManagerTest {
    private final TimeManager manager = new TimeManager();

    @Test
    void moveTimeUsesMostOfRequestedTimeAsHardLimit() {
        GoParams params = new GoParams();
        params.moveTimeMillis = 1_000L;

        TimeBudget budget = manager.computeBudget(params, Colour.WHITE);

        assertEquals(970L, budget.hardMillis());
        assertEquals(873L, budget.softMillis());
    }

    @Test
    void clockBudgetPreservesEmergencyReserve() {
        GoParams params = new GoParams();
        params.whiteTimeMillis = 10_000L;
        params.whiteIncrementMillis = 1_000L;
        params.movesToGo = 20;

        TimeBudget budget = manager.computeBudget(params, Colour.WHITE);

        assertTrue(budget.softMillis() > 0L);
        assertTrue(budget.hardMillis() >= budget.softMillis());
        assertTrue(budget.hardMillis() <= 4_925L);
    }

    @Test
    void blackUsesBlackClock() {
        GoParams params = new GoParams();
        params.whiteTimeMillis = 100_000L;
        params.blackTimeMillis = 3_000L;
        params.blackIncrementMillis = 500L;
        params.movesToGo = 10;

        TimeBudget budget = manager.computeBudget(params, Colour.BLACK);

        assertTrue(budget.hardMillis() <= 1_425L);
        assertTrue(budget.softMillis() <= budget.hardMillis());
    }

    @Test
    void noClockMeansNoTimeBudget() {
        GoParams params = new GoParams();

        TimeBudget budget = manager.computeBudget(params, Colour.WHITE);

        assertEquals(0L, budget.softMillis());
        assertEquals(0L, budget.hardMillis());
    }

    @Test
    void compatibilityMethodReturnsHardLimit() {
        GoParams params = new GoParams();
        params.moveTimeMillis = 500L;

        assertEquals(
                470L,
                manager.computeBudgetMillis(params, Colour.WHITE));
    }
}
