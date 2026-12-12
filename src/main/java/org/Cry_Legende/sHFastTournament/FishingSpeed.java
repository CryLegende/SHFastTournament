package org.Cry_Legende.sHFastTournament;

/**
 * Délai avant la touche pendant un tournoi de pêche : un facteur appliqué aux deux bornes de l'attente du jeu
 * ({@code FishHook#getMinWaitTime} et {@code getMaxWaitTime}, en ticks). Le calcul de l'Appât se fait après, sur le résultat :
 * il reste appliqué.
 */
final class FishingSpeed {

    static final double MIN_FACTOR = 0.1;
    static final double MAX_FACTOR = 10;

    private FishingSpeed() {
    }

    /** Facteur lu dans la config : 1 (aucun changement) si la valeur n'est pas un nombre positif, sinon borné. */
    static double multiplier(double raw) {
        if (!Double.isFinite(raw) || raw <= 0) {
            return 1.0;
        }
        return Math.max(MIN_FACTOR, Math.min(MAX_FACTOR, raw));
    }

    /** Les deux bornes d'attente après le facteur : au moins 1 tick, et le maximum jamais sous le minimum. */
    static int[] scale(int minTicks, int maxTicks, double factor) {
        int min = Math.max(1, (int) Math.round(minTicks * factor));
        int max = Math.max(min, (int) Math.round(maxTicks * factor));
        return new int[]{min, max};
    }

    /** « 2 » pour 0,5, « 1,5 » pour 0,67 : de combien la touche est plus rapide, pour les messages. */
    static String speedText(double factor) {
        double speed = Math.round(10.0 / factor) / 10.0;
        return speed == Math.rint(speed) ? String.valueOf((long) speed) : String.valueOf(speed).replace('.', ',');
    }
}
