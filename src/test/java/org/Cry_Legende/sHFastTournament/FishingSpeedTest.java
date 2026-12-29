package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FishingSpeedTest {

    @Test
    void halvesTheVanillaWaitAndKeepsItBelowTheMaximum() {
        assertArrayEquals(new int[]{50, 300}, FishingSpeed.scale(100, 600, 0, 0.5));
    }

    @Test
    void neverGoesBelowOneTickNorTheMaximumBelowTheMinimum() {
        assertArrayEquals(new int[]{1, 1}, FishingSpeed.scale(1, 1, 0, 0.1));
        int[] odd = FishingSpeed.scale(3, 3, 0, 0.5);
        assertEquals(odd[0], odd[1]);
    }

    @Test
    void anotherPluginsShorterWaitIsScaledFromItsOwnBounds() {
        // l'amélioration d'île (+25 %) a déjà ramené 100-600 à 80-480 : le tournoi divise ce résultat
        assertArrayEquals(new int[]{40, 240}, FishingSpeed.scale(80, 480, 0, 0.5));
    }

    @Test
    void lureThreeKeepsItsShareOfInstantBitesAndNeverBecomesAlwaysInstant() {
        // Appât III retire 300 ticks : l'attente réelle va de -200 à 300, elle devient -150 à 225
        assertArrayEquals(new int[]{150, 525}, FishingSpeed.scale(100, 600, 300, 0.75));
        assertArrayEquals(new int[]{135, 435}, FishingSpeed.scale(80, 480, 300, 0.75));
        // même un facteur très bas laisse le maximum au-dessus de l'Appât
        assertEquals(301, FishingSpeed.scale(100, 302, 300, 0.1)[1]);
    }

    @Test
    void aLureThatAlreadyCoversTheWholeWaitChangesNothing() {
        assertArrayEquals(new int[]{50, 300}, FishingSpeed.scale(50, 300, 300, 0.75));
    }

    @Test
    void percentTextSaysHowMuchShorterTheWaitIs() {
        assertEquals("25", FishingSpeed.percentText(0.75));
        assertEquals("0", FishingSpeed.percentText(1.5));
    }

    @Test
    void multiplierIsBoundedAndAnythingUnusableMeansNoChange() {
        assertEquals(0.5, FishingSpeed.multiplier(0.5));
        assertEquals(1.0, FishingSpeed.multiplier(0));
        assertEquals(1.0, FishingSpeed.multiplier(-2));
        assertEquals(1.0, FishingSpeed.multiplier(Double.NaN));
        assertEquals(1.0, FishingSpeed.multiplier(Double.POSITIVE_INFINITY));
        assertEquals(FishingSpeed.MIN_FACTOR, FishingSpeed.multiplier(0.001));
        assertEquals(FishingSpeed.MAX_FACTOR, FishingSpeed.multiplier(500));
    }

    @Test
    void speedTextIsTheInverseOfTheFactorInFrench() {
        assertEquals("2", FishingSpeed.speedText(0.5));
        assertEquals("1,5", FishingSpeed.speedText(0.667));
        assertEquals("4", FishingSpeed.speedText(0.25));
    }
}
