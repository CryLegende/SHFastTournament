package org.Cry_Legende.sHFastTournament;

import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Réglages des tournois JUMP (settings.jump), lus une fois au chargement de la config et non à chaque saut. */
record JumpSettings(long minIntervalMillis, double maxRise, Set<String> gameModes) {

    static final JumpSettings DEFAULT = new JumpSettings(10 * 50L, 0.5, Set.of("SURVIVAL", "ADVENTURE"));

    /** {@code section} peut être nulle : les valeurs par défaut s'appliquent. */
    static JumpSettings from(ConfigurationSection section) {
        if (section == null) {
            return DEFAULT;
        }
        List<String> modes = section.isList("gamemodes") ? section.getStringList("gamemodes") : List.of("SURVIVAL", "ADVENTURE");
        return new JumpSettings(
            Math.max(0, section.getInt("min-interval-ticks", 10)) * 50L,
            section.getDouble("max-rise", 0.5),
            modes.stream().map(mode -> mode.toUpperCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet()));
    }
}
