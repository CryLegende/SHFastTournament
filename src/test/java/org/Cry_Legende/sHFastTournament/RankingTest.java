package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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

    @Test
    void localOrderBreaksTiesByNameIgnoringCaseThenUuid() {
        // Bravo (uuid 789c...) et Charlie (07c2...) à égalité : l'ordre des pseudos, pas celui des uuid
        UUID bravo = UUID.nameUUIDFromBytes("OfflinePlayer:FtBravo".getBytes());
        UUID charlie = UUID.nameUUIDFromBytes("OfflinePlayer:FtCharlie".getBytes());
        UUID alpha = UUID.nameUUIDFromBytes("OfflinePlayer:FtAlpha".getBytes());
        Map<UUID, String> names = Map.of(alpha, "FtAlpha", bravo, "FtBravo", charlie, "ftcharlie");
        List<Map.Entry<UUID, Double>> entries = new ArrayList<>(List.of(
            Map.entry(charlie, 6.0), Map.entry(bravo, 6.0), Map.entry(alpha, 10.0)));
        entries.sort(Ranking.order(names::get));
        assertEquals(List.of(alpha, bravo, charlie), entries.stream().map(Map.Entry::getKey).toList());
    }

    @Test
    void localOrderFallsBackToTheUuidForTwoEqualNames() {
        UUID a = new UUID(0, 1);
        UUID b = new UUID(0, 2);
        List<Map.Entry<UUID, Double>> entries = new ArrayList<>(List.of(Map.entry(b, 1.0), Map.entry(a, 1.0)));
        entries.sort(Ranking.order(id -> "same"));
        assertEquals(List.of(a, b), entries.stream().map(Map.Entry::getKey).toList());
    }
}
