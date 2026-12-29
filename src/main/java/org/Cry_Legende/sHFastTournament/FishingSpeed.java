package org.Cry_Legende.sHFastTournament;

/**
 * Délai avant la touche pendant un tournoi de pêche : un facteur appliqué à l'attente réelle, celle qui reste une fois l'Appât
 * retranché. Le jeu tire une attente entre deux bornes ({@code FishHook#getMinWaitTime} et {@code getMaxWaitTime}, en ticks),
 * puis en retire {@link #LURE_TICKS} par niveau d'Appât. Réduire les bornes seules rendait la touche immédiate avec Appât III.
 */
final class FishingSpeed {

    static final double MIN_FACTOR = 0.1;
    static final double MAX_FACTOR = 10;

    /** Ce que le jeu retire à l'attente pour chaque niveau d'Appât (5 secondes). */
    static final int LURE_TICKS = 100;

    private FishingSpeed() {
    }

    /** Facteur lu dans la config : 1 (aucun changement) si la valeur n'est pas un nombre positif, sinon borné. */
    static double multiplier(double raw) {
        if (!Double.isFinite(raw) || raw <= 0) {
            return 1.0;
        }
        return Math.max(MIN_FACTOR, Math.min(MAX_FACTOR, raw));
    }

    /**
     * Les deux bornes à donner au crochet pour que l'attente restante après l'Appât soit multipliée par le facteur : au moins
     * 1 tick, et le maximum jamais sous le minimum. Un Appât qui couvre déjà toute l'attente laisse les bornes telles quelles.
     */
    static int[] scale(int minTicks, int maxTicks, int lureTicks, double factor) {
        if (lureTicks >= maxTicks) {
            return new int[]{minTicks, maxTicks};
        }
        int min = Math.max(1, (int) Math.round(lureTicks + (minTicks - lureTicks) * factor));
        // Strictement au-dessus de l'Appât : à égalité, le jeu fait mordre dès le premier tick
        int max = Math.max(Math.max(min, lureTicks + 1), (int) Math.round(lureTicks + (maxTicks - lureTicks) * factor));
        return new int[]{min, max};
    }

    /** « 25 » pour 0,75 : de combien de pour cent l'attente baisse, pour les messages (0 si elle ne baisse pas). */
    static String percentText(double factor) {
        return String.valueOf(Math.max(0, Math.round(100 * (1 - factor))));
    }

    /** « 2 » pour 0,5, « 1,5 » pour 0,67 : de combien la touche est plus rapide, pour les messages. */
    static String speedText(double factor) {
        double speed = Math.round(10.0 / factor) / 10.0;
        return speed == Math.rint(speed) ? String.valueOf((long) speed) : String.valueOf(speed).replace('.', ',');
    }
}
