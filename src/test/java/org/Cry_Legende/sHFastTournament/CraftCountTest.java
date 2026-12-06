package org.Cry_Legende.sHFastTournament;

import org.bukkit.event.inventory.InventoryAction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Objets comptés par un clic de fabrication sur le résultat. */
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
        // 6 places pour des planches (4 par bûche) : le jeu fabrique 2 fois, la 2e n'entre qu'à moitié et le reste tombe au sol
        assertEquals(8, CraftCount.shiftAmount(new int[]{5, 0, 0, 0}, 4, 6));
        // vérifié en jeu : 2 places, 3 bûches : une fabrication, 2 planches rangées et 2 au sol
        assertEquals(4, CraftCount.shiftAmount(new int[]{3, 0, 0, 0}, 4, 2));
        assertEquals(8, CraftCount.shiftAmount(new int[]{5, 0, 0, 0}, 4, 8));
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
        assertEquals(Integer.MAX_VALUE, CraftCount.shiftAmount(new int[]{Integer.MAX_VALUE}, 64, Integer.MAX_VALUE));
        assertEquals(Integer.MAX_VALUE, CraftCount.dropAllAmount(new int[]{Integer.MAX_VALUE}, Integer.MAX_VALUE));
    }

    @Test
    void dropAllCraftsTheWholeGridWhateverTheInventory() {
        // vérifié en jeu : Ctrl+Q avec 64 bûches = 256 planches jetées
        assertEquals(256, CraftCount.dropAllAmount(new int[]{64, 0, 0, 0}, 4));
        assertEquals(5, CraftCount.dropAllAmount(new int[]{20, 20, 5}, 1));
        assertEquals(0, CraftCount.dropAllAmount(new int[]{0, 0, 0}, 1));
    }

    @Test
    void clicksThatCraftNothingDoNotCount() {
        // vérifié en jeu : un double clic sur le résultat (client modifié) ne fabrique rien et comptait le résultat à chaque paquet
        assertFalse(CraftCount.crafts(InventoryAction.NOTHING));
        assertFalse(CraftCount.crafts(InventoryAction.UNKNOWN));
        assertFalse(CraftCount.crafts(InventoryAction.COLLECT_TO_CURSOR));
        assertFalse(CraftCount.crafts(InventoryAction.CLONE_STACK));
        assertFalse(CraftCount.crafts(null));
        for (InventoryAction action : new InventoryAction[]{InventoryAction.PICKUP_ALL, InventoryAction.PICKUP_HALF,
            InventoryAction.MOVE_TO_OTHER_INVENTORY, InventoryAction.HOTBAR_SWAP, InventoryAction.DROP_ONE_SLOT,
            InventoryAction.DROP_ALL_SLOT}) {
            assertTrue(CraftCount.crafts(action), action.name());
        }
    }
}
