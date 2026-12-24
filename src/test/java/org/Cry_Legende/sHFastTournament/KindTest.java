package org.Cry_Legende.sHFastTournament;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Type, couleur de la boss bar et mondes exclus d'un tournoi, lus une fois depuis la config. */
class KindTest {

    private static Tournament tournament(String yaml) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("t:\n" + yaml.indent(2));
        return new Tournament("t", config.getConfigurationSection("t"), (kind, name) -> java.util.Set.of(name));
    }

    @Test
    void typeIsCaseInsensitiveAndUnknownIsOther() {
        assertEquals(Kind.BLOCK_BREAK, Kind.of("block_break"));
        assertEquals(Kind.CROPS_BREAK, Kind.of("CROPS_BREAK"));
        assertEquals(Kind.PLACEHOLDER, Kind.of("Placeholder"));
        assertEquals(Kind.OTHER, Kind.of("NONE"));
        assertEquals(Kind.OTHER, Kind.of("nimporte"));
        assertEquals(Kind.OTHER, Kind.of(null));
    }

    @Test
    void everyDocumentedTypeIsKnown() {
        for (String type : "BLOCK_BREAK BLOCK_PLACE KILL_ENTITY TAKE_DAMAGE MAKE_DAMAGE FISHING JUMP WALK ITEM_PICKUP SMELT CROPS_BREAK CRAFT CUSTOM PLACEHOLDER".split(" ")) {
            assertEquals(type, Kind.of(type).name());
        }
    }

    @Test
    void tournamentKeepsItsRawTypeAndItsKind() throws Exception {
        Tournament t = tournament("type: Jump\nboss-bar: red\nworlds-blacklist:\n- spawn\n- arene\n");
        assertEquals("Jump", t.getType());
        assertEquals(Kind.JUMP, t.kind());
        assertTrue(t.isWorldBlacklisted("arene"));
        assertFalse(t.isWorldBlacklisted("Arene"));
        assertFalse(t.isWorldBlacklisted("world"));
    }

    @Test
    void validBarColorIsKeptInvalidOneFallsBackToWhiteAndIsReported() throws Exception {
        Tournament red = tournament("type: WALK\ntime: 5\nboss-bar: RED\n");
        assertEquals(net.kyori.adventure.bossbar.BossBar.Color.RED, red.barColor());
        assertEquals(java.util.List.of(), red.problems());

        Tournament orange = tournament("type: WALK\ntime: 5\nboss-bar: ORANGE\n");
        assertEquals(net.kyori.adventure.bossbar.BossBar.Color.WHITE, orange.barColor());
        assertEquals(1, orange.problems().size());
        assertTrue(orange.problems().getFirst().contains("« ORANGE »"), orange.problems().toString());

        // NONE (valeur par défaut) reste une barre blanche, sans avertissement
        Tournament none = tournament("type: WALK\ntime: 5\n");
        assertEquals(net.kyori.adventure.bossbar.BossBar.Color.WHITE, none.barColor());
        assertEquals(java.util.List.of(), none.problems());
    }

    @Test
    void jumpSettingsReadTheSectionOrFallBackToDefaults() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("jump:\n  min-interval-ticks: 4\n  max-rise: 0.6\n  gamemodes:\n  - survival\n");
        JumpSettings jump = JumpSettings.from(config.getConfigurationSection("jump"));
        assertEquals(200L, jump.minIntervalMillis());
        assertEquals(0.6, jump.maxRise());
        assertEquals(java.util.Set.of("SURVIVAL"), jump.gameModes());

        assertEquals(JumpSettings.DEFAULT, JumpSettings.from(null));
        assertEquals(500L, JumpSettings.DEFAULT.minIntervalMillis());
        assertEquals(0.5, JumpSettings.DEFAULT.maxRise());

        // une section vide donne les mêmes valeurs que le défaut ; une durée négative est ramenée à 0
        YamlConfiguration empty = new YamlConfiguration();
        empty.loadFromString("jump:\n  min-interval-ticks: -3\n");
        JumpSettings partial = JumpSettings.from(empty.getConfigurationSection("jump"));
        assertEquals(0L, partial.minIntervalMillis());
        assertEquals(java.util.Set.of("SURVIVAL", "ADVENTURE"), partial.gameModes());
    }
}
