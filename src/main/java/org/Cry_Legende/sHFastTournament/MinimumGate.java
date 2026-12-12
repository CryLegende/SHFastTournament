package org.Cry_Legende.sHFastTournament;

/**
 * Tolérance du nombre minimum de joueurs : un compte à rebours de tournoi n'est annulé que lorsque le nombre de joueurs
 * actifs reste sous le minimum pendant toute la durée de grâce (un joueur qui passe AFK une seconde ne doit pas le remettre
 * à zéro). Lu et écrit par le seul fil du planificateur.
 */
final class MinimumGate {

    private long belowSince = -1;

    /**
     * @param enough      vrai si le nombre de joueurs actifs atteint le minimum
     * @param graceMillis durée pendant laquelle un nombre insuffisant est toléré (0 = annulation immédiate)
     * @return vrai si le compte à rebours en cours doit être annulé
     */
    boolean mustCancel(boolean enough, long nowMillis, long graceMillis) {
        if (enough) {
            belowSince = -1;
            return false;
        }
        if (belowSince < 0) {
            belowSince = nowMillis;
        }
        return nowMillis - belowSince >= graceMillis;
    }

    /** Repart de zéro (nouveau compte à rebours ou fin d'un tournoi). */
    void reset() {
        belowSince = -1;
    }
}
