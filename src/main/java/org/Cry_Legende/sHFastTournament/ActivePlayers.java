package org.Cry_Legende.sHFastTournament;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.metadata.MetadataValue;

import java.util.Collection;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

/**
 * Les joueurs qui comptent pour {@code settings.minimum-players} : ni les inactifs, ni le staff en vanish.
 * <p>
 * Un joueur est inactif quand le placeholder {@code settings.active-players.idle-placeholder} (lu pour lui par PlaceholderAPI,
 * un nombre de secondes écoulées sans présence) dépasse {@code max-idle-seconds}. Sur Opale c'est
 * {@code %shafkdetect_inactif_secondes%} : l'horloge d'inactivité de SHAFKDetect, arrêtée par un pas, une rotation, un message,
 * un bloc cassé ou un poisson pêché, au même seuil que son blocage (300 s). Le vanish est la métadonnée {@code vanished} que
 * posent les plugins de vanish. Aucun de ces plugins n'est une dépendance : un placeholder vide, absent ou qui ne donne pas un
 * nombre laisse le joueur compter.
 * <p>
 * Lu depuis le fil principal (le planificateur des tournois), une fois par seconde tant qu'aucun tournoi n'est en cours.
 */
final class ActivePlayers {

    private static final String VANISH_METADATA = "vanished";

    private final String placeholder;
    private final double maxIdleSeconds;
    private final boolean ignoreVanished;
    private final Logger log;
    // Un seul avertissement par chargement de la config : le planificateur lit chaque joueur chaque seconde
    private final AtomicBoolean warned = new AtomicBoolean();

    ActivePlayers(String placeholder, double maxIdleSeconds, boolean ignoreVanished, Logger log) {
        this.placeholder = placeholder == null ? "" : placeholder.trim();
        this.maxIdleSeconds = maxIdleSeconds;
        this.ignoreVanished = ignoreVanished;
        this.log = log;
    }

    static ActivePlayers from(FileConfiguration config, Logger log) {
        String base = "settings.active-players.";
        return new ActivePlayers(config.getString(base + "idle-placeholder", ""), config.getDouble(base + "max-idle-seconds", 300),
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
        return placeholder.isEmpty() || !isIdle(player);
    }

    private static boolean isVanished(Player player) {
        for (MetadataValue value : player.getMetadata(VANISH_METADATA)) {
            if (value.asBoolean()) {
                return true;
            }
        }
        return false;
    }

    private boolean isIdle(Player player) {
        if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            warnOnce("PlaceholderAPI absent : aucun joueur n'est compté inactif.");
            return false;
        }
        String shown = PlaceholderHook.parse(player, placeholder);
        double seconds = seconds(Texte.plain(shown == null ? "" : shown));
        if (Double.isNaN(seconds)) {
            warnOnce("le placeholder " + placeholder + " ne donne pas un nombre de secondes (plugin absent ?) : aucun joueur n'est compté inactif.");
            return false;
        }
        return isIdle(seconds, maxIdleSeconds);
    }

    private void warnOnce(String message) {
        if (warned.compareAndSet(false, true)) {
            log.warning("settings.active-players : " + message);
        }
    }

    /** Vrai au-delà du seuil (strictement : un joueur à 300 s pile compte encore). */
    static boolean isIdle(double seconds, double maxIdleSeconds) {
        return seconds > maxIdleSeconds;
    }

    /** Le nombre de secondes écrit par le placeholder (virgule ou point), NaN si ce n'est pas un nombre ou s'il est négatif. */
    static double seconds(String shownWithoutColors) {
        if (shownWithoutColors == null) {
            return Double.NaN;
        }
        String text = shownWithoutColors.trim().replace(',', '.');
        if (text.isEmpty()) {
            return Double.NaN;
        }
        try {
            double value = Double.parseDouble(text);
            return Double.isFinite(value) && value >= 0 ? value : Double.NaN;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
