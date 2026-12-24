package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LocalScoreBookTest {

    // Ni l'ordre des pseudos ni celui des uuid ne donne l'ordre attendu
    private static final UUID ALEX = new UUID(0, 1);
    private static final UUID MIA = new UUID(0, 2);
    private static final UUID ZOE = new UUID(0, 3);

    private final LocalScoreBook book = new LocalScoreBook();

    @Test
    void aTieGoesToTheFirstPlayerWhoReachedTheScore() {
        score("Zoe", ZOE, 1, 5);
        score("Alex", ALEX, 6);
        assertEquals(List.of(ZOE, ALEX), order());
        // Il arrive à 7 avant elle : la place change
        score("Alex", ALEX, 1);
        score("Zoe", ZOE, 1);
        assertEquals(List.of(ALEX, ZOE), order());
    }

    @Test
    void aPlayerWhoStopsScoringKeepsTheirPlace() {
        score("Mia", MIA, 9);
        score("Zoe", ZOE, 4);
        score("Alex", ALEX, 1, 1, 1, 1);
        assertEquals(List.of(MIA, ZOE, ALEX), order());
    }

    /** Dégâts : 12,2 et 12,4 s'affichent 12 tous les deux, c'est une égalité. */
    @Test
    void decimalsNobodySeesDoNotDecide() {
        score("Zoe", ZOE, 12.2);
        score("Alex", ALEX, 12.4);
        assertEquals(List.of(ZOE, ALEX), order());
        // Toujours 12 : marquer un dixième ne lui fait pas perdre sa place
        score("Zoe", ZOE, 0.1);
        assertEquals(List.of(ZOE, ALEX), order());
        assertEquals(12.3, book.get(ZOE), 1e-9);
        // 12,6 s'affiche 13
        score("Alex", ALEX, 0.2);
        assertEquals(List.of(ALEX, ZOE), order());
    }

    @Test
    void pointsFromSeveralWorldsAtOnceAreAllCounted() {
        IntStream.range(0, 40_000).parallel().forEach(i -> score("x", i % 4 == 0 ? ZOE : ALEX, 1));
        assertEquals(List.of(Map.entry(ALEX, 30_000.0), Map.entry(ZOE, 10_000.0)), book.ranking());
    }

    private void score(String name, UUID player, double... gains) {
        for (double gain : gains) {
            book.add(player, name, gain);
        }
    }

    private List<UUID> order() {
        return book.ranking().stream().map(Map.Entry::getKey).toList();
    }
}
