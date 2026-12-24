package org.Cry_Legende.sHFastTournament;

/**
 * Ce que vaut une place à la fin d'un tournoi ({@link ScoreBook#ranking()}) : les trois premiers ont leur récompense, les
 * suivants celle de participation s'ils atteignent une part des points du troisième (settings.participation-threshold, sans
 * seuil quand ils ne sont pas trois).
 */
final class Ranking {

    /** Palier d'un participant sans récompense. */
    static final String NO_TIER = "none";

    private Ranking() {
    }

    /** Palier de récompense : top1, top2, top3, participation, ou aucun. */
    static String tier(int place, double score, double threshold) {
        if (place <= 3) {
            return "top" + place;
        }
        return score >= threshold ? "participation" : NO_TIER;
    }
}
