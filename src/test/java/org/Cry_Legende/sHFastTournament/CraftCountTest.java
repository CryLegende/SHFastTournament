package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Objets comptés par un clic majuscule sur le résultat d'une fabrication. */
class CraftCountTest {

    @Test
    void countsTheSmallestStackOfTheGrid() {
        // trois blés par pain : 20, 20 et 5 blés = 5 pains
        assertEquals(5, CraftCount.shiftAmount(new int[]{20, 20, 5, 0, 0, 0, 0, 0, 0}, 1, 500));
    }

    @Test
    void sameIngredientInTwoSlotsFollowsEachSlot() {
        // deux bâtons, un dans chaque case, 10 et 2 : le jeu fabrique 2 fois (ce que comptait l'ancienne addition par matière : 6)
        assertEquals(2, CraftCount.shiftAmount(new int[]{10, 2, 0, 0}, 1, 500));
    }

    @Test
    void multipliesByTheResultOfOneCraft() {
        // une planche donne 4 bâtons... ici 3 fabrications de 4
        assertEquals(12, CraftCount.shiftAmount(new int[]{3, 0, 0, 0}, 4, 500));
    }

    @Test
    void neverMoreThanTheInventoryCanHold() {
        assertEquals(7, CraftCount.shiftAmount(new int[]{64, 64, 64}, 1, 7));
        // une fabrication à moitié reçue compte ce qui est arrivé
        assertEquals(2, CraftCount.shiftAmount(new int[]{5, 0, 0, 0}, 4, 2));
    }

    @Test
    void fullInventoryOrEmptyGridCountsNothing() {
        assertEquals(0, CraftCount.shiftAmount(new int[]{20, 20, 20}, 1, 0));
        assertEquals(0, CraftCount.shiftAmount(new int[]{0, 0, 0}, 1, 500));
        assertEquals(0, CraftCount.shiftAmount(new int[]{}, 1, 500));
        assertEquals(0, CraftCount.shiftAmount(new int[]{3}, 0, 500));
    }

    @Test
    void hugeStacksDoNotOverflow() {
        assertEquals(500, CraftCount.shiftAmount(new int[]{Integer.MAX_VALUE}, Integer.MAX_VALUE, 500));
    }
}
