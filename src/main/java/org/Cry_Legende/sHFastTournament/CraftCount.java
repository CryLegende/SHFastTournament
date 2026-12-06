package org.Cry_Legende.sHFastTournament;

/** Combien d'objets un clic de fabrication donne vraiment (sans Bukkit, pour être testé seul). */
final class CraftCount {

    private CraftCount() {
    }

    /**
     * Objets fabriqués par un clic majuscule sur le résultat : autant de fabrications que la plus petite pile de la grille
     * (chaque fabrication retire un objet de chaque case occupée), et jamais plus que ce que l'inventaire peut recevoir.
     *
     * @param matrixAmounts quantité de chaque case de la grille (0 ou négatif : case vide)
     * @param perCraft      objets du résultat pour une fabrication
     * @param capacity      objets du résultat que l'inventaire du joueur peut encore recevoir
     */
    static int shiftAmount(int[] matrixAmounts, int perCraft, int capacity) {
        if (perCraft <= 0 || capacity <= 0) {
            return 0;
        }
        int crafts = 0;
        for (int amount : matrixAmounts) {
            if (amount > 0) {
                crafts = crafts == 0 ? amount : Math.min(crafts, amount);
            }
        }
        if (crafts == 0) {
            return 0;
        }
        return (int) Math.min((long) crafts * perCraft, capacity);
    }
}
