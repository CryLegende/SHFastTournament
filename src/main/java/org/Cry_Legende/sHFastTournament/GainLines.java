package org.Cry_Legende.sHFastTournament;

import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.Arrays;

/**
 * Les gains d'une place, écrits « 10000 SHCoins, 1 Clé » dans settings.log.rewards, mis en lignes pour un menu : une ligne
 * par gain et les milliers séparés. Une seule phrase à changer pour le journal et pour le menu.
 */
final class GainLines {
    private static final Pattern THOUSANDS = Pattern.compile("(?<=\\d)(?=(\\d{3})+(?!\\d))");

    static String of(String reward, String line) {
        return Arrays.stream(reward.split(","))
            .map(String::trim)
            .filter(gain -> !gain.isEmpty())
            .map(gain -> line.replace("%gain%", THOUSANDS.matcher(gain).replaceAll(" ")))
            .collect(Collectors.joining("\n"));
    }
}
