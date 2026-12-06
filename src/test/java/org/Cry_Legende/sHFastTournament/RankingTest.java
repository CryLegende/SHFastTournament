package org.Cry_Legende.sHFastTournament;

import org.Cry_Legende.sHFastTournament.network.TournamentDatabase.Result;
import org.Cry_Legende.sHFastTournament.network.TournamentDatabase.Score;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankingTest {

    private static Score score(String name, double points) {
        return new Score(UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes()), name, points);
    }

    private static List<String> names(List<Result> ranking) {
        return ranking.stream().map(Result::name).toList();
    }

    private static List<String> tiers(List<Result> ranking) {
        return ranking.stream().map(Result::tier).toList();
    }

    @Test
    void podiumThenParticipationFromHalfTheThirdScore() {
        // le 3e a 10 points : la participation commence à 5
        List<Result> ranking = Ranking.rank(List.of(score("a", 10), score("b", 30), score("c", 20), score("d", 9), score("e", 4)), 0.5);
        assertEquals(List.of("b", "c", "a", "d", "e"), names(ranking));
        assertEquals(List.of("top1", "top2", "top3", "participation", "none"), tiers(ranking));
        assertEquals(List.of(1, 2, 3, 4, 5), ranking.stream().map(Result::place).toList());
    }

    @Test
    void scoreEqualToTheThresholdIsRewarded() {
        List<Result> ranking = Ranking.rank(List.of(score("a", 10), score("b", 20), score("c", 30), score("d", 5), score("e", 4.9)), 0.5);
        assertEquals(List.of("top1", "top2", "top3", "participation", "none"), tiers(ranking));
    }

    @Test
    void tiesAreBrokenByNameIgnoringCase() {
        List<Result> ranking = Ranking.rank(List.of(score("zed", 5), score("Bob", 5), score("alice", 5)), 0.5);
        assertEquals(List.of("alice", "Bob", "zed"), names(ranking));
    }

    @Test
    void fewerThanThreePlayersAreAllOnTheirPodium() {
        assertEquals(List.of("top1", "top2"), tiers(Ranking.rank(List.of(score("a", 1), score("b", 2)), 0.5)));
        assertEquals(List.of("top1"), tiers(Ranking.rank(List.of(score("a", 0)), 0.5)));
    }

    @Test
    void thirdWithZeroPointsRewardsEveryParticipant() {
        List<Result> ranking = Ranking.rank(List.of(score("a", 3), score("b", 2), score("c", 0), score("d", 0)), 0.5);
        assertEquals("participation", ranking.get(3).tier());
    }

    @Test
    void nobodyMeansNoRanking() {
        assertTrue(Ranking.rank(List.of(), 0.5).isEmpty());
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
