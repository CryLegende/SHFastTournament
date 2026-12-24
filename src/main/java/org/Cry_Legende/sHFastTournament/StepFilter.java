package org.Cry_Legende.sHFastTournament;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Règle de comptage d'un tournoi WALK : un point par bloc où le joueur avance. Revenir sur l'un des derniers blocs quittés ne
 * compte pas : sans cela, un va-et-vient sur la ligne entre deux blocs rapporterait plus qu'une course. Un demi-tour coûte donc
 * quelques points, un tour de piste n'en coûte aucun. Sans état Bukkit, pour rester testable.
 */
final class StepFilter {

    /** Blocs quittés retenus par joueur : tourner sur place (moins de 3 blocs de large) ne rapporte rien. */
    private static final int REMEMBERED = 8;

    // Alimenté depuis le fil de chaque région : collection concurrente
    private final Map<UUID, long[]> left = new ConcurrentHashMap<>();

    /** Le joueur passe d'un bloc à l'autre : vrai si ce pas compte. */
    boolean tryCount(UUID player, int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        long from = key(fromX, fromY, fromZ);
        long to = key(toX, toY, toZ);
        boolean[] counted = {true};
        left.compute(player, (id, before) -> {
            long[] now = new long[REMEMBERED];
            now[0] = from;
            for (int i = 1; i < REMEMBERED; i++) {
                now[i] = before == null ? from : before[i - 1];
            }
            for (long block : now) {
                if (block == to) {
                    counted[0] = false;
                    break;
                }
            }
            return now;
        });
        return counted[0];
    }

    void forget(UUID player) {
        left.remove(player);
    }

    private static long key(int x, int y, int z) {
        return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | (y & 0xFFFL);
    }
}
