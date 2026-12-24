package org.Cry_Legende.sHFastTournament;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Points d'un tournoi. Alimenté depuis le thread de chaque monde (mort d'un mob, dégâts, ramassage) : toutes les
 * méthodes sont utilisables depuis n'importe quel fil.
 */
interface ScoreBook {

    /** Ajoute des points à un joueur (il devient participant). */
    void add(UUID uuid, String name, double amount);

    /** Points du joueur, 0 s'il n'a pas encore marqué. */
    double get(UUID uuid);

    /** Vrai si le joueur a marqué au moins une fois. */
    boolean has(UUID uuid);

    /** Nombre de participants. */
    int size();

    /**
     * Copie des points de tous les participants, du premier au dernier : le plus de points d'abord, arrondis comme ils
     * s'affichent ; à égalité, le premier arrivé à ce score. La boss bar, la commande status, la mi-temps, le podium, les
     * récompenses, la victoire et les records suivent tous cet ordre.
     */
    List<Map.Entry<UUID, Double>> ranking();

    /** Pseudo d'un participant tel qu'il était à son premier point, ou null s'il n'est pas connu. */
    default String nameOf(UUID uuid) {
        return null;
    }
}
