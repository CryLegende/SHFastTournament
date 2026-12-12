package org.Cry_Legende.sHFastTournament;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;

import java.util.Collection;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

/**
 * Les joueurs qui comptent pour {@code settings.minimum-players} : ni les AFK, ni le staff en vanish.
 * <p>
 * Un joueur est AFK quand le placeholder {@code settings.active-players.afk-placeholder} (lu pour lui par PlaceholderAPI)
 * donne un texte, sans ses couleurs, qui contient {@code afk-text}. C'est ce que le serveur affiche déjà à côté du pseudo d'un
 * joueur inactif : la même notion partout. Le vanish est la métadonnée {@code vanished} que posent les plugins de vanish.
 * Aucun de ces plugins n'est une dépendance : un placeholder vide, ou illisible, laisse le joueur compter.
 * <p>
 * Lu depuis le fil principal (le planificateur des tournois), une fois par seconde tant qu'aucun tournoi n'est en cours.
 */
final class ActivePlayers {

    private static final String VANISH_METADATA = "vanished";

    private final String placeholder;
    private final String afkText;
    private final boolean ignoreVanished;
    private final Logger log;
    // Un seul avertissement par chargement de la config : le planificateur lit chaque joueur chaque seconde
    private final AtomicBoolean warned = new AtomicBoolean();

    ActivePlayers(String placeholder, String afkText, boolean ignoreVanished, Logger log) {
        this.placeholder = placeholder == null ? "" : placeholder.trim();
        this.afkText = afkText == null ? "" : afkText;
        this.ignoreVanished = ignoreVanished;
        this.log = log;
    }

    static ActivePlayers from(FileConfiguration config, Logger log) {
        String base = "settings.active-players.";
        return new ActivePlayers(config.getString(base + "afk-placeholder", ""), config.getString(base + "afk-text", "AFK"),
            config.getBoolean(base + "ignore-vanished", true), log);
    }

    /** Vrai si au moins {@code minimum} joueurs en ligne sont actifs. S'arrête dès que le compte est atteint. */
    boolean atLeast(int minimum) {
        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        if (online.size() < minimum) {
            return false;
        }
        int active = 0;
        for (Player player : online) {
            if (isActive(player) && ++active >= minimum) {
                return true;
            }
        }
        return minimum <= 0;
    }

    /** Nombre de joueurs en ligne qui comptent (pour le journal du compte à rebours). */
    int count() {
        int active = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isActive(player)) {
                active++;
            }
        }
        return active;
    }

    boolean isActive(Player player) {
        if (ignoreVanished && isVanished(player)) {
            return false;
        }
        return placeholder.isEmpty() || !isAfk(player);
    }

    private static boolean isVanished(Player player) {
        for (MetadataValue value : player.getMetadata(VANISH_METADATA)) {
            if (value.asBoolean()) {
                return true;
            }
        }
        return false;
    }

    private boolean isAfk(Player player) {
        if (afkText.isEmpty() || !Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            warnOnce("PlaceholderAPI absent : aucun joueur n'est compté AFK.");
            return false;
        }
        String shown = PlaceholderHook.parse(player, placeholder);
        if (unresolved(placeholder, shown)) {
            warnOnce("le placeholder " + placeholder + " n'est pas résolu (plugin absent ?) : aucun joueur n'est compté AFK.");
            return false;
        }
        return isAfk(Texte.plain(shown), afkText);
    }

    private void warnOnce(String message) {
        if (warned.compareAndSet(false, true)) {
            log.warning("settings.active-players : " + message);
        }
    }

    /** Vrai si le texte lu contient le texte des AFK (majuscules et minuscules comptent : « AFK » n'est pas « isafk »). */
    static boolean isAfk(String shownWithoutColors, String afkText) {
        return shownWithoutColors != null && !afkText.isEmpty() && shownWithoutColors.contains(afkText);
    }

    /** PlaceholderAPI rend le texte tel quel quand le placeholder n'existe pas. */
    static boolean unresolved(String template, String shown) {
        return shown == null || shown.equals(template);
    }
}
