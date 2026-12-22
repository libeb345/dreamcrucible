package com.dreamcrucible.run;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Two players in the same arena build over each other's bell, well and altar, so the slot a run gets
 * is pinned here: the first free one, and nothing else, until the arenas really run out.
 */
class ArenaSlotTest {

    @Test
    void theFirstFreeSlotIsTaken() {
        assertEquals(0, RunSession.pickSlot(List.of(), 16, 7));
        assertEquals(1, RunSession.pickSlot(List.of(0), 16, 7));
        assertEquals(0, RunSession.pickSlot(List.of(1, 2), 16, 7));
        assertEquals(3, RunSession.pickSlot(List.of(0, 1, 2), 16, 7));
    }

    @Test
    void aSlotThatIsHeldIsNeverHandedOutTwice() {
        List<Integer> held = List.of(0, 2, 5);
        int slot = RunSession.pickSlot(held, 16, 7);

        assertEquals(1, slot);
        for (Integer other : held) {
            assertEquals(false, other == slot);
        }
    }

    @Test
    void everySlotTakenFallsBackToTheHashButStaysInRange() {
        List<Integer> full = List.of(0, 1, 2, 3);

        assertEquals(2, RunSession.pickSlot(full, 4, 6));
        assertEquals(2, RunSession.pickSlot(full, 4, -6));
    }

    @Test
    void slotsOutsideTheConfiguredRangeAreIgnored() {
        // A run that started when the pack had more arenas must not shift a fresh player out of range.
        assertEquals(0, RunSession.pickSlot(java.util.Arrays.asList(9, -1, null), 4, 3));
    }

    @Test
    void aPackThatConfiguredNoArenasStillGetsOne() {
        assertEquals(0, RunSession.pickSlot(List.of(), 0, 3));
    }
}
