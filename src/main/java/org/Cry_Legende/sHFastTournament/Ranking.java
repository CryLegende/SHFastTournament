package org.Cry_Legende.sHFastTournament;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Classement final d'un tournoi : points décroissants, à égalité l'ordre alphabétique des pseudos ; les trois premiers
 * ont leur récompense, les suivants celle de participation s'ils atteignent une part des points du troisième
 * (settings.participation-threshold, sans seuil quand ils ne sont pas trois).
 */
final class Ranking {

    /** Palier d'un participant sans récompense. */
    static final String NO_TIER = "none";

    private Ranking() {
    }

    /**
     * Ordre d'un classement de ce serveur : points décroissants, à égalité l'ordre alphabétique des pseudos (sans tenir compte
     * de la casse), puis l'uuid. La boss bar, la commande status, le podium et les récompenses suivent tous cet ordre.
     */
    static Comparator<Map.Entry<UUID, Double>> order(Function<UUID, String> names) {
        return (a, b) -> {
            int cmp = Double.compare(b.getValue(), a.getValue());
            if (cmp != 0) {
                return cmp;
            }
            cmp = String.CASE_INSENSITIVE_ORDER.compare(names.apply(a.getKey()), names.apply(b.getKey()));
            return cmp != 0 ? cmp : a.getKey().toString().compareTo(b.getKey().toString());
        };
    }

    /** Palier de récompense : top1, top2, top3, participation, ou aucun. */
    static String tier(int place, double score, double threshold) {
        if (place <= 3) {
            return "top" + place;
        }
        return score >= threshold ? "participation" : NO_TIER;
    }
}
