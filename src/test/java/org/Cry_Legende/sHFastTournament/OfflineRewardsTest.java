package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Récompenses d'un absent : titre en premier, chaque commande passée par le modèle. */
class OfflineRewardsTest {

    private static final String QUEUE = "shqueuecommand queue %player% %command%";

    @Test
    void titleThenEachRewardThroughTheTemplate() {
        assertEquals(List.of(
                "shqueuecommand queue Bob sm Bob Pro de la pêche fini 1er",
                "shqueuecommand queue Bob eco give Bob 10000",
                "shqueuecommand queue Bob shcrates givekey Bob ordinaire 2 physical"),
            OfflineRewards.commands(QUEUE, "sm %player% %tournament% fini %place%",
                List.of("eco give %player% 10000", " ", "shcrates givekey %player% ordinaire 2 physical"), "Bob", "Pro de la pêche", 1));
    }

    @Test
    void otherPlaceholdersAreLeftForLater() {
        assertEquals(List.of("shqueuecommand queue Bob sm Bob +5 exp%shnetworklevel_bonus_texte%"),
            OfflineRewards.commands(QUEUE, "", List.of("sm %player% +5 exp%shnetworklevel_bonus_texte%"), "Bob", "T", 3));
    }
}
