package org.Cry_Legende.sHFastTournament;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Tournois demandés par « start &lt;id&gt; queue » : ils partent dans l'ordre, l'un après l'autre, une pause après la fin du
 * précédent. Seul l'id est gardé : un rechargement pendant l'attente donne la nouvelle définition du tournoi.
 */
final class TournamentQueue {

    private final Set<String> ids = new LinkedHashSet<>();
    private long lastEnd = Long.MIN_VALUE;

    /** @return faux si ce tournoi attend déjà */
    synchronized boolean add(String id) {
        return ids.add(id);
    }

    synchronized boolean isEmpty() {
        return ids.isEmpty();
    }

    /** Un tournoi vient de finir ou d'être arrêté : la pause commence. */
    synchronized void ended(long nowMillis) {
        lastEnd = nowMillis;
    }

    /** Retire et rend le prochain tournoi ; null tant que la pause n'est pas finie, ou si aucun n'attend. */
    synchronized String next(long nowMillis, long pauseMillis) {
        if (ids.isEmpty() || (lastEnd != Long.MIN_VALUE && nowMillis - lastEnd < pauseMillis)) {
            return null;
        }
        String id = ids.iterator().next();
        ids.remove(id);
        return id;
    }

    /** Les ids en attente, le prochain en premier. */
    synchronized List<String> waiting() {
        return List.copyOf(ids);
    }
}
