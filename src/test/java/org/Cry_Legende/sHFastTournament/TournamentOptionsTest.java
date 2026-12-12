package org.Cry_Legende.sHFastTournament;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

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
        return new Tournament("t", config.getConfigurationSection("t"));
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
    void anUnusableMultiplierMeansNoChange() {
        assertEquals(1.0, tournament("type: FISHING\nwait-multiplier: 0").waitMultiplier());
        assertEquals(1.0, tournament("type: FISHING\nwait-multiplier: abc").waitMultiplier());
    }
}
