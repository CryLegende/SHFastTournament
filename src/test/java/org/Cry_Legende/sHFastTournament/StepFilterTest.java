package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tournoi WALK : un point par bloc où le joueur avance, rien pour qui tourne sur place. */
class StepFilterTest {

    private static final UUID JOUEUR = UUID.nameUUIDFromBytes("OfflinePlayer:A".getBytes());

    /** Points d'un chemin répété : chaque case est un bloc {x, z}, ou {x, z, y}. */
    private static int points(int tours, int[]... chemin) {
        StepFilter filtre = new StepFilter();
        int points = 0;
        int[] ici = chemin[0];
        for (int tour = 0; tour < tours; tour++) {
            for (int[] la : chemin) {
                if (la != ici) {
                    int y1 = ici.length > 2 ? ici[2] : 64;
                    int y2 = la.length > 2 ? la[2] : 64;
                    if (filtre.tryCount(JOUEUR, ici[0], y1, ici[1], la[0], y2, la[1])) {
                        points++;
                    }
                    ici = la;
                }
            }
        }
        return points;
    }

    @Test
    void aStraightLineCountsEveryBlock() {
        int[][] ligne = new int[101][];
        for (int i = 0; i <= 100; i++) {
            ligne[i] = new int[]{i, 0};
        }
        assertEquals(100, points(1, ligne));
    }

    @Test
    void goingBackAndForthOnALineCountsOnce() {
        assertEquals(1, points(500, new int[]{0, 0}, new int[]{1, 0}));
    }

    @Test
    void jumpingWhileGoingBackAndForthDoesNotHelp() {
        assertEquals(3, points(500, new int[]{0, 0, 64}, new int[]{1, 0, 65}, new int[]{0, 0, 65}, new int[]{1, 0, 64}));
    }

    @Test
    void turningAroundACornerDoesNotCount() {
        assertEquals(3, points(500, new int[]{0, 0}, new int[]{1, 0}, new int[]{1, 1}, new int[]{0, 1}));
    }

    @Test
    void lapsOfATrackCount() {
        // Un tour de 4 blocs sur 4 : 12 blocs, tous comptés à chaque tour
        int[][] piste = {{0, 0}, {1, 0}, {2, 0}, {3, 0}, {3, 1}, {3, 2}, {3, 3}, {2, 3}, {1, 3}, {0, 3}, {0, 2}, {0, 1}};
        assertEquals(12 * 50 - 1, points(50, piste));
    }

    @Test
    void aUTurnCostsFourPoints() {
        int[][] allerRetour = new int[41][];
        for (int i = 0; i <= 20; i++) {
            allerRetour[i] = new int[]{i, 0};
            allerRetour[40 - i] = new int[]{i, 0};
        }
        assertEquals(36, points(1, allerRetour));
    }

    @Test
    void aSpiralStaircaseCounts() {
        int[][] escalier = new int[40][];
        int[][] tour = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        for (int i = 0; i < 40; i++) {
            escalier[i] = new int[]{tour[i % 4][0], tour[i % 4][1], 64 + i};
        }
        assertEquals(39, points(1, escalier));
    }

    @Test
    void farAndNegativeBlocksAreNotConfused() {
        assertEquals(3, points(1, new int[]{-1, -1}, new int[]{-1, 0}, new int[]{0, 0}, new int[]{0, -1}));
        assertEquals(1, points(1, new int[]{-2_000_000, 1_500_000}, new int[]{-2_000_001, 1_500_000}));
    }

    @Test
    void aPlayerWhoLeavesIsForgotten() {
        StepFilter filtre = new StepFilter();
        filtre.tryCount(JOUEUR, 0, 64, 0, 1, 64, 0);
        filtre.forget(JOUEUR);
        assertEquals(true, filtre.tryCount(JOUEUR, 1, 64, 0, 0, 64, 0));
    }
}
