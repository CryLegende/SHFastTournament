package org.Cry_Legende.sHFastTournament;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TournamentOptionsTest {

    private static Tournament tournament(String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString("t:\n" + yaml.indent(2));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return new Tournament("t", config.getConfigurationSection("t"), TournamentOptionsTest::jeu);
    }

    /** Un petit jeu : deux bois et leur famille, la pierre. */
    private static Set<String> jeu(Kind kind, String nom) {
        return switch (nom) {
            case "#LOGS" -> Set.of("OAK_LOG", "PALE_OAK_LOG");
            case "OAK_LOG", "PALE_OAK_LOG", "STONE" -> Set.of(nom);
            default -> Set.of();
        };
    }

    @Test
    void optionsAreOffWhenAbsent() {
        Tournament t = tournament("type: BLOCK_BREAK\nobjective: NONE");
        assertFalse(t.ignorePluginBreaks());
        assertEquals(1.0, t.waitMultiplier());
    }

    @Test
    void optionsAreReadFromTheTournament() {
        Tournament t = tournament("type: FISHING\nignore-plugin-breaks: true\nwait-multiplier: 0.5");
        assertTrue(t.ignorePluginBreaks());
        assertEquals(0.5, t.waitMultiplier());
    }

    @Test
    void aFamilyCountsAllItsBlocksAndTheBlacklistRemovesFromIt() {
        Tournament t = tournament("type: BLOCK_BREAK\ntime: 10\nobjective: '#logs, stone'\nblacklist: PALE_OAK_LOG");
        assertTrue(t.acceptsObjective("OAK_LOG"));
        assertTrue(t.acceptsObjective("PALE_OAK_LOG"));
        assertTrue(t.isBlacklisted("PALE_OAK_LOG"));
        assertTrue(t.acceptsObjective("STONE"));
        assertFalse(t.acceptsObjective("DIRT"));
        assertEquals(List.of(), t.problems());
    }

    @Test
    void whatWillNotApplyIsSaid() {
        Tournament unknown = tournament("type: BLOCK_BREAK\ntime: 10\nobjective: OAK_LOG,AZALEA_LOG\nblacklist: '#sapins'");
        assertTrue(unknown.acceptsObjective("OAK_LOG"));
        assertFalse(unknown.acceptsObjective("AZALEA_LOG"));
        assertEquals(2, unknown.problems().size());
        assertTrue(unknown.problems().get(0).startsWith("objective : « AZALEA_LOG »"));
        assertTrue(unknown.problems().get(1).startsWith("blacklist : « #SAPINS »"));

        assertTrue(tournament("type: BLOCK_BRAKE\ntime: 10\nobjective: NONE").problems().getFirst().contains("« BLOCK_BRAKE »"));
        assertTrue(tournament("type: WALK\ntime: dix").problems().getFirst().startsWith("time"));
        assertEquals(List.of(), tournament("type: WALK\ntime: 10").problems());
    }

    /** « objective: #logs » sans guillemets est un commentaire pour YAML : tout compterait sans que personne le sache. */
    @Test
    void aFamilyWithoutQuotesIsSaid() {
        Tournament t = tournament("type: BLOCK_BREAK\ntime: 10\nobjective: #logs");
        assertTrue(t.acceptsObjective("DIRT"));
        assertTrue(t.problems().getFirst().contains("guillemets"));
    }

    /** Aucun objectif qui existe : le tournoi ne compte rien, il ne compte pas tout. */
    @Test
    void onlyUnknownNamesCountNothing() {
        assertFalse(tournament("type: BLOCK_BREAK\ntime: 10\nobjective: AZALEA_LOG").acceptsObjective("STONE"));
    }

    @Test
    void theIntervalIsANumberOrARange() {
        Logger log = Logger.getAnonymousLogger();
        log.setUseParentHandlers(false);
        for (int i = 0; i < 200; i++) {
            int usual = TournamentManager.parseInterval("24-40", log);
            assertTrue(usual >= 24 && usual <= 40, "" + usual);
            int reversed = TournamentManager.parseInterval("40 - 24", log);
            assertTrue(reversed >= 24 && reversed <= 40, "" + reversed);
        }
        assertEquals(3, TournamentManager.parseInterval(3, log));
        assertEquals(10, TournamentManager.parseInterval("une heure", log));
        assertEquals(10, TournamentManager.parseInterval("-5", log));
    }

    @Test
    void anUnusableMultiplierMeansNoChange() {
        assertEquals(1.0, tournament("type: FISHING\nwait-multiplier: 0").waitMultiplier());
        assertEquals(1.0, tournament("type: FISHING\nwait-multiplier: abc").waitMultiplier());
    }
}
