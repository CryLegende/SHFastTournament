package org.Cry_Legende.sHFastTournament;

import org.bukkit.event.inventory.InventoryAction;

import java.util.EnumSet;
import java.util.Set;

/** Combien d'objets un clic de fabrication donne vraiment (sans serveur, pour être testé seul). */
final class CraftCount {

    /**
     * Actions sur le résultat qui ne fabriquent rien : clic sans effet (objet incompatible au curseur, case de destination
     * occupée), double clic (le jeu ne ramasse jamais le résultat ainsi, seul un client modifié l'envoie), copie en créatif.
     */
    private static final Set<InventoryAction> NO_CRAFT = EnumSet.of(
        InventoryAction.NOTHING, InventoryAction.UNKNOWN, InventoryAction.COLLECT_TO_CURSOR, InventoryAction.CLONE_STACK);

    private CraftCount() {
    }

    /** Vrai si cette action sur le résultat fabrique quelque chose. */
    static boolean crafts(InventoryAction action) {
        return action != null && !NO_CRAFT.contains(action);
    }

    /**
     * Objets fabriqués par un clic majuscule sur le résultat : autant de fabrications que la plus petite pile de la grille
     * (chaque fabrication retire un objet de chaque case occupée), tant que l'inventaire peut recevoir au moins un objet. La
     * dernière fabrication peut n'y entrer qu'en partie (le reste tombe aux pieds du joueur) : elle compte entière.
     *
     * @param matrixAmounts quantité de chaque case de la grille (0 ou négatif : case vide)
     * @param perCraft      objets du résultat pour une fabrication
     * @param capacity      objets du résultat que l'inventaire du joueur peut encore recevoir
     */
    static int shiftAmount(int[] matrixAmounts, int perCraft, int capacity) {
        if (perCraft <= 0 || capacity <= 0) {
            return 0;
        }
        int crafts = crafts(matrixAmounts);
        long bySpace = ((long) capacity + perCraft - 1) / perCraft;
        return (int) Math.min((long) Math.min(crafts, bySpace) * perCraft, Integer.MAX_VALUE);
    }

    /** Objets fabriqués par Ctrl+Q sur le résultat : le jeu fabrique et jette tout ce que permet la plus petite pile de la grille. */
    static int dropAllAmount(int[] matrixAmounts, int perCraft) {
        return shiftAmount(matrixAmounts, perCraft, Integer.MAX_VALUE);
    }

    /** Fabrications possibles : la plus petite pile de la grille. */
    private static int crafts(int[] matrixAmounts) {
        int crafts = 0;
        for (int amount : matrixAmounts) {
            if (amount > 0) {
                crafts = crafts == 0 ? amount : Math.min(crafts, amount);
            }
        }
        return crafts;
    }
}
