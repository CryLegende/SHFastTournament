package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActivePlayersTest {

    @Test
    void theAfkTagMarksAnAfkPlayer() {
        assertTrue(ActivePlayers.isAfk("(AFK)", "AFK"));
        assertTrue(ActivePlayers.isAfk(" (AFK) ", "AFK"));
    }

    @Test
    void aBlankAnswerMeansPresent() {
        assertFalse(ActivePlayers.isAfk("", "AFK"));
        assertFalse(ActivePlayers.isAfk(null, "AFK"));
    }

    @Test
    void caseCountsSoThePlaceholderNameIsNotAnAfkTag() {
        assertFalse(ActivePlayers.isAfk("%jetsantiafkpro_isafk%", "AFK"));
        assertFalse(ActivePlayers.isAfk("isafk", "AFK"));
    }

    @Test
    void anEmptyAfkTextNeverMatches() {
        assertFalse(ActivePlayers.isAfk("(AFK)", ""));
    }

    @Test
    void aPlaceholderLeftAsWrittenIsUnresolved() {
        assertTrue(ActivePlayers.unresolved("%jetsantiafkpro_isafk%", "%jetsantiafkpro_isafk%"));
        assertFalse(ActivePlayers.unresolved("%jetsantiafkpro_isafk%", ""));
        assertFalse(ActivePlayers.unresolved("%jetsantiafkpro_isafk%", "&7(&fAFK&7)"));
    }
}
