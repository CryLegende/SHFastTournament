package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** La pause des tournois automatiques : son nombre de minutes, et ce qui en reste. */
class PauseTest {

    @Test
    void minutesLues() {
        assertEquals(50, TournamentCommand.minutes("50"));
        assertEquals(0, TournamentCommand.minutes("0"));
        assertEquals(-1, TournamentCommand.minutes("-5"));
        assertEquals(-1, TournamentCommand.minutes("deux"));
        assertEquals(-1, TournamentCommand.minutes("99999"));
    }

    @Test
    void minutesRestantes() {
        assertEquals(50, TournamentManager.pauseMinutes(3_000_000L, 0L));
        assertEquals(1, TournamentManager.pauseMinutes(60_000L, 59_000L));
        assertEquals(0, TournamentManager.pauseMinutes(60_000L, 60_000L));
        assertEquals(0, TournamentManager.pauseMinutes(0L, 60_000L));
    }
}
