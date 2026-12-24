package org.Cry_Legende.sHFastTournament;

import java.util.Locale;

/** Type d'un tournoi (clé « type » de config.yml), lu une fois : les écouteurs comparent une énumération, pas des chaînes. */
enum Kind {
    BLOCK_BREAK, BLOCK_PLACE, KILL_ENTITY, TAKE_DAMAGE, MAKE_DAMAGE, FISHING, JUMP, WALK, ITEM_PICKUP, SMELT,
    CROPS_BREAK, CRAFT, CUSTOM, PLACEHOLDER,
    /** Type inconnu ou absent : le tournoi ne compte rien tout seul. */
    OTHER;

    /** Vrai si « objective » dit ce qui compte ; les autres types ne le lisent pas. */
    boolean readsObjective() {
        return switch (this) {
            case JUMP, WALK, TAKE_DAMAGE, OTHER -> false;
            default -> true;
        };
    }

    /** Insensible à la casse ; un nom inconnu donne OTHER. */
    static Kind of(String type) {
        if (type == null) {
            return OTHER;
        }
        try {
            return valueOf(type.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return OTHER;
        }
    }
}
