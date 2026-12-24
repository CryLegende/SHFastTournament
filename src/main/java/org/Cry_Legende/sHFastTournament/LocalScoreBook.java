package org.Cry_Legende.sHFastTournament;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Points gardés en mémoire sur ce serveur. */
final class LocalScoreBook implements ScoreBook {

    /** Les points d'un joueur, et son ordre d'arrivée à ce score tel qu'il s'affiche (arrondi). */
    private record Score(double points, long arrival) {

        long shown() {
            return Math.round(points);
        }
    }

    private static final Comparator<Map.Entry<UUID, Score>> FIRST_TO_LAST = Map.Entry.comparingByValue(
        Comparator.comparingLong(Score::shown).reversed().thenComparingLong(Score::arrival));

    private final Map<UUID, Score> scores = new ConcurrentHashMap<>();
    private final AtomicLong arrivals = new AtomicLong();
    // Pseudo de chaque participant, pour le nommer à la fin du tournoi sans interroger les profils
    private final Map<UUID, String> names = new ConcurrentHashMap<>();

    @Override
    public void add(UUID uuid, String name, double amount) {
        if (name != null && !name.isEmpty()) {
            names.putIfAbsent(uuid, name);
        }
        scores.compute(uuid, (id, before) -> {
            double points = before == null ? amount : before.points() + amount;
            // Quelques dixièmes de dégâts ne changent pas le score affiché : le joueur garde son arrivée, donc sa place
            boolean sameScore = before != null && Math.round(points) == before.shown();
            return new Score(points, sameScore ? before.arrival() : arrivals.incrementAndGet());
        });
    }

    @Override
    public double get(UUID uuid) {
        Score score = scores.get(uuid);
        return score == null ? 0 : score.points();
    }

    @Override
    public boolean has(UUID uuid) {
        return scores.containsKey(uuid);
    }

    @Override
    public int size() {
        return scores.size();
    }

    @Override
    public List<Map.Entry<UUID, Double>> ranking() {
        return scores.entrySet().stream().sorted(FIRST_TO_LAST).map(e -> Map.entry(e.getKey(), e.getValue().points())).toList();
    }

    @Override
    public String nameOf(UUID uuid) {
        return names.get(uuid);
    }
}
