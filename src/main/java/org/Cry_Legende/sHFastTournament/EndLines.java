package org.Cry_Legende.sHFastTournament;

import java.util.Locale;

/**
 * Les lignes personnelles de fin de tournoi : la place du joueur hors du podium et son record à ce tournoi. Textes de
 * messages.yml avec leurs codes « & » ; rien de Bukkit, donc testable seul.
 */
final class EndLines {

    /** Textes d'une ligne de record : battu, premier passage, pas battu. Un texte vide n'envoie aucune ligne. */
    record RecordTexts(String battu, String premier, String actuel) {
    }

    private EndLines() {
    }

    /** « 1er », puis « 2e », « 3e »... */
    static String ordinal(int place) {
        return place == 1 ? "1er" : place + "e";
    }

    /** Nombre avec une espace entre les milliers, comme partout sur le serveur : 1 240. */
    static String nombre(long value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    /**
     * Ligne de mi-temps d'un participant : le nombre de participants et sa place, jamais un score ni un écart.
     * %participants% = « 12 participants » (ou « 1 participant »), %place% = « 3e ».
     *
     * @param one  texte pour un seul participant, %count% = le nombre ; @param many texte pour plusieurs
     */
    static String halftime(String template, int participants, int place, String one, String many) {
        String count = (participants == 1 ? one : many).replace("%count%", String.valueOf(participants));
        return template
            .replace("%participants%", count)
            .replace("%place%", ordinal(place));
    }

    /** « Vous finissez 4e avec 1 240 points. » : %place%, %points%, %points-name%. */
    static String place(String template, int place, long points, String pointsName) {
        return template
            .replace("%place%", ordinal(place))
            .replace("%points%", nombre(points))
            .replace("%points-name%", pointsName);
    }

    /**
     * Ligne de record d'un joueur, ou vide : %points% ce score, %record% le record d'avant, %points-name%, %event-name%.
     * Record battu : « Nouveau record ! ». Premier passage : le score devient le record à battre. Sinon : le record à battre.
     */
    static String record(RecordBook.Outcome outcome, long points, String pointsName, String eventName, RecordTexts texts) {
        String template;
        if (outcome.record()) {
            template = outcome.first() ? texts.premier() : texts.battu();
        } else {
            template = texts.actuel();
        }
        if (template == null || template.isBlank()) {
            return "";
        }
        return template
            .replace("%points%", nombre(points))
            .replace("%record%", nombre(Math.max(0, outcome.previous())))
            .replace("%points-name%", pointsName)
            .replace("%event-name%", eventName);
    }
}
