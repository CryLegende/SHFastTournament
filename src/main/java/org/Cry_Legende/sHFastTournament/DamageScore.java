package org.Cry_Legende.sHFastTournament;

/** Points d'un coup du tournoi MAKE_DAMAGE. */
final class DamageScore {

    private DamageScore() {
    }

    /**
     * Les dégâts réellement retirés à la cible : ceux du coup (armure et absorption déjà déduites), jamais plus que la vie
     * qui lui reste avant le coup. Un coup sur une cible à 1 point de vie rapporte au plus 1, quelle que soit sa force.
     */
    static double capped(double finalDamage, double healthBeforeHit) {
        if (!(finalDamage > 0) || !(healthBeforeHit > 0)) {
            return 0;
        }
        return Math.min(finalDamage, healthBeforeHit);
    }
}
