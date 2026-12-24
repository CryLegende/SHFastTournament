package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RankingTest {

    @Test
    void podiumThenParticipationFromTheThreshold() {
        assertEquals("top1", Ranking.tier(1, 30, 5));
        assertEquals("top3", Ranking.tier(3, 10, 5));
        assertEquals("participation", Ranking.tier(4, 9, 5));
        assertEquals("none", Ranking.tier(5, 4, 5));
    }

    @Test
    void scoreEqualToTheThresholdIsRewarded() {
        assertEquals("participation", Ranking.tier(4, 5, 5));
        assertEquals(Ranking.NO_TIER, Ranking.tier(5, 4.9, 5));
    }

    @Test
    void withoutThresholdEveryParticipantIsRewarded() {
        assertEquals("participation", Ranking.tier(4, 0, 0));
    }
}
