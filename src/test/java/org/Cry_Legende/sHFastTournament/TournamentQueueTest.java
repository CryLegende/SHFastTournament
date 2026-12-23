package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** File de « start <id> queue » : ordre, pause après la fin, pas deux fois le même. */
class TournamentQueueTest {

    @Test
    void startsInOrderAfterThePause() {
        TournamentQueue queue = new TournamentQueue();
        assertTrue(queue.add("a"));
        assertTrue(queue.add("b"));
        queue.ended(1_000);
        assertNull(queue.next(10_999, 10_000));
        assertEquals("a", queue.next(11_000, 10_000));
        // b attend la fin de a, puis une nouvelle pause
        queue.ended(60_000);
        assertNull(queue.next(65_000, 10_000));
        assertEquals("b", queue.next(70_000, 10_000));
        assertTrue(queue.isEmpty());
        assertNull(queue.next(90_000, 10_000));
    }

    @Test
    void sameTournamentWaitsOnce() {
        TournamentQueue queue = new TournamentQueue();
        assertTrue(queue.add("a"));
        assertFalse(queue.add("a"));
        assertEquals(List.of("a"), queue.waiting());
    }

    @Test
    void noPauseBeforeTheFirstTournament() {
        TournamentQueue queue = new TournamentQueue();
        queue.add("a");
        assertEquals("a", queue.next(5, 10_000));
    }
}
