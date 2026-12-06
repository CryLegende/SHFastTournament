package org.Cry_Legende.sHFastTournament;

import org.Cry_Legende.sHFastTournament.network.TournamentDatabase.Result;
import org.Cry_Legende.sHFastTournament.network.TournamentDatabase.Score;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import static org.Cry_Legende.sHFastTournament.network.TournamentDatabase.NO_TIER;

/**
 * Classement final d'un tournoi en réseau, avec les mêmes règles qu'un tournoi local : points décroissants, à égalité
 * l'ordre alphabétique des pseudos ; les trois premiers ont leur récompense, les suivants celle de participation s'ils
 * atteignent une part des points du troisième (settings.participation-threshold, sans seuil quand ils ne sont pas trois).
 */
final class Ranking {

    private Ranking() {
    }

    /**
     * Classe tous les participants. La première place est la 1.
     *
     * @param participationRatio part des points du 3e à atteindre pour la participation (0.5 = la moitié)
     */
    static List<Result> rank(Collection<Score> scores, double participationRatio) {
        List<Score> sorted = new ArrayList<>(scores);
        sorted.sort(Comparator.comparingDouble(Score::score).reversed()
            .thenComparing(Score::name, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(s -> s.uuid().toString()));
        double threshold = sorted.size() >= 3 ? sorted.get(2).score() * participationRatio : 0;
        List<Result> out = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            Score s = sorted.get(i);
            int place = i + 1;
            out.add(new Result(s.uuid(), s.name(), place, s.score(), tier(place, s.score(), threshold), false));
        }
        return out;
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
