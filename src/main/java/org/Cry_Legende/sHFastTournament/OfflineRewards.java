package org.Cry_Legende.sHFastTournament;

import java.util.ArrayList;
import java.util.List;

/** Récompenses d'un joueur absent à la fin du tournoi : ses commandes attendent sa prochaine connexion. */
final class OfflineRewards {

    private OfflineRewards() {
    }

    /**
     * Les commandes à lancer pour un absent : le titre, puis ses récompenses dans l'ordre, chacune passée par le modèle.
     *
     * @param template commande qui en met une autre en attente : %player%, %command%
     * @param title    commande qui écrit la ligne de titre : %player%, %tournament%, %place% (« 2e ») ; vide = aucune
     */
    static List<String> commands(String template, String title, List<String> rewards, String player, String tournament, int place) {
        List<String> all = new ArrayList<>(rewards.size() + 1);
        if (title != null) {
            all.add(title.replace("%tournament%", tournament).replace("%place%", EndLines.ordinal(place)));
        }
        all.addAll(rewards);
        List<String> queued = new ArrayList<>(all.size());
        for (String raw : all) {
            String command = raw.trim().replace("%player%", player);
            if (!command.isEmpty()) {
                queued.add(template.trim().replace("%player%", player).replace("%command%", command));
            }
        }
        return queued;
    }
}
