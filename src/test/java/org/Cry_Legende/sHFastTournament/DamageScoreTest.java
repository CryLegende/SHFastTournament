package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DamageScoreTest {

    @Test
    void aHitOnAFullTargetCountsItsDamage() {
        assertEquals(7.5, DamageScore.capped(7.5, 20));
    }

    @Test
    void anOverkillCountsOnlyTheHealthLeft() {
        assertEquals(20, DamageScore.capped(200_000, 20));
        assertEquals(1, DamageScore.capped(9, 1));
    }

    @Test
    void aHitOnADeadOrUnhurtableTargetCountsNothing() {
        assertEquals(0, DamageScore.capped(9, 0));
        assertEquals(0, DamageScore.capped(0, 20));
        assertEquals(0, DamageScore.capped(-3, 20));
        assertEquals(0, DamageScore.capped(Double.NaN, 20));
        assertEquals(0, DamageScore.capped(5, Double.NaN));
    }

    @Test
    void theSameTargetCannotPayMoreThanItsHealthOverSuccessiveHits() {
        double health = 20;
        double total = 0;
        for (int hit = 0; hit < 5; hit++) {
            double counted = DamageScore.capped(1_000, health);
            total += counted;
            health -= counted;
        }
        assertEquals(20, total);
    }
}
