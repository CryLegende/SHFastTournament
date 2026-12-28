package org.Cry_Legende.sHFastTournament;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class TournamentManager {

    // Remplacé en place par /shfasttournament reload
    private final Map<String, Tournament> tournaments = new ConcurrentHashMap<>();
    private volatile ActiveTournament activeTournament = null;
    private BukkitRunnable autoSchedulerTask;
    private BukkitRunnable pendingTournamentTask;
    // Tolérance du nombre minimum de joueurs actifs (lue par le seul fil du planificateur)
    private final MinimumGate gate = new MinimumGate();
    private final TournamentQueue queue = new TournamentQueue();

    public void shutdown() {
        if (autoSchedulerTask != null) {
            autoSchedulerTask.cancel();
        }
        if (pendingTournamentTask != null) {
            pendingTournamentTask.cancel();
        }
        if (activeTournament != null) {
            activeTournament.stopTournament();
        }
    }

    void loadTournaments() {
        SHFastTournament plugin = SHFastTournament.getInstance();
        ConfigurationSection tournamentsSection = plugin.getConfig().getConfigurationSection("tournaments");
        if (tournamentsSection == null) {
            plugin.getLogger().warning("config.yml : la section tournaments est vide, aucun tournoi ne partira.");
            tournaments.clear();
            return;
        }
        Tournament.Names names = new GameNames();
        Map<String, Tournament> loaded = new HashMap<>();
        for (String key : tournamentsSection.getKeys(false)) {
            ConfigurationSection section = tournamentsSection.getConfigurationSection(key);
            if (section != null) {
                Tournament tournament = new Tournament(key, section, names);
                tournament.problems().forEach(problem -> plugin.getLogger().warning("config.yml, tournaments." + key + " : " + problem));
                loaded.put(key, tournament);
            }
        }
        // En place : un tournoi en cours garde son objet Tournament et finit avec ses anciennes définitions
        tournaments.keySet().retainAll(loaded.keySet());
        tournaments.putAll(loaded);
    }

    /** Le tournoi de cet id, écrit avec ou sans ses majuscules ; null s'il n'existe pas. */
    public Tournament getTournament(String id) {
        Tournament exact = tournaments.get(id);
        if (exact != null) {
            return exact;
        }
        return tournaments.values().stream().filter(t -> t.getId().equalsIgnoreCase(id)).findFirst().orElse(null);
    }

    public Map<String, Tournament> getTournaments() {
        return tournaments;
    }

    public ActiveTournament getActiveTournament() {
        return activeTournament;
    }

    public void setActiveTournament(ActiveTournament at) {
        activeTournament = at;
        if (at == null) {
            queue.ended(System.currentTimeMillis());
        }
    }

    /** Jusqu'à cet instant (en millisecondes), aucun tournoi ne part tout seul. */
    private volatile long pausedUntil;

    /**
     * Aucun tournoi automatique ni en attente ne part pendant ce nombre de minutes : une soirée garde le chat et l'écran des
     * joueurs. Celui qui tourne finit normalement, et un départ demandé par le staff reste possible. 0 : la pause s'arrête.
     */
    void pause(int minutes) {
        pausedUntil = System.currentTimeMillis() + Math.max(0, minutes) * 60_000L;
    }

    /** Minutes qui restent à la pause, 0 s'il n'y en a pas. */
    int pauseMinutes() {
        return pauseMinutes(pausedUntil, System.currentTimeMillis());
    }

    static int pauseMinutes(long until, long now) {
        return (int) Math.max(0, (until - now + 59_999L) / 60_000L);
    }

    /** Vrai si un tournoi demandé avec « queue » doit attendre : un autre tourne, ou d'autres attendent déjà. */
    boolean mustWait() {
        return activeTournament != null || !queue.isEmpty();
    }

    /**
     * Met un tournoi en attente : il part à la fin de celui en cours, après {@code settings.queue-delay} secondes.
     *
     * @return faux si ce tournoi attend déjà
     */
    boolean enqueue(Tournament tournament) {
        return queue.add(tournament.getId());
    }

    /** Ids des tournois en attente, le prochain en premier. */
    List<String> queued() {
        return queue.waiting();
    }

    /** Lance le prochain tournoi en attente, une fois la pause finie. */
    private void startQueued() {
        SHFastTournament plugin = SHFastTournament.getInstance();
        String id = queue.next(System.currentTimeMillis(), Math.max(0, plugin.getConfig().getLong("settings.queue-delay")) * 1000L);
        if (id == null) {
            return;
        }
        Tournament tournament = tournaments.get(id);
        if (tournament == null) {
            plugin.getLogger().warning("Le tournoi en attente '" + id + "' n'existe plus dans config.yml.");
            return;
        }
        startTournament(tournament);
    }

    /**
     * Démarre le tournoi demandé.
     */
    public void startTournament(Tournament tournament) {
        if (activeTournament != null) {
            SHFastTournament.getInstance().getLogger().warning("Tournoi " + tournament.getId() + " non lancé : un autre est en cours.");
            return;
        }
        if (pendingTournamentTask != null) {
            pendingTournamentTask.cancel();
            pendingTournamentTask = null;
        }
        activeTournament = new ActiveTournament(tournament);
        activeTournament.runTaskTimer(SHFastTournament.getInstance(), 20L, 20L);
    }

    /**
     * Lance une tâche récurrente pour démarrer automatiquement un tournoi si les conditions sont remplies : au moins
     * {@code settings.minimum-players} joueurs actifs (ni AFK, ni en vanish). Le compte à rebours n'est annulé que si le
     * nombre reste insuffisant pendant {@code settings.active-players.grace-seconds}, et le tournoi ne part que s'il y a
     * encore assez de joueurs à l'heure du tirage. Lance aussi les tournois en attente, avant tout tournoi automatique.
     */
    void startAutoScheduler() {
        autoSchedulerTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (activeTournament != null) {
                    gate.reset();
                    return;
                }
                // Une pause demandée par une soirée : les tournois en attente partent après elle
                if (System.currentTimeMillis() < pausedUntil) {
                    gate.reset();
                    return;
                }
                // Un tournoi en attente passe avant tout tournoi automatique
                if (!queue.isEmpty()) {
                    gate.reset();
                    startQueued();
                    return;
                }

                SHFastTournament plugin = SHFastTournament.getInstance();
                int minimumPlayers = plugin.getConfig().getInt("settings.minimum-players", 10);
                boolean enough = plugin.activePlayers().atLeast(minimumPlayers);
                long graceMillis = Math.max(0, plugin.getConfig().getLong("settings.active-players.grace-seconds", 30)) * 1000L;
                if (gate.mustCancel(enough, System.currentTimeMillis(), graceMillis) && pendingTournamentTask != null) {
                    pendingTournamentTask.cancel();
                    pendingTournamentTask = null;
                }
                if (!enough) return;

                if (pendingTournamentTask == null) {
                    int delayMinutes = parseInterval(plugin.getConfig().get("settings.interval"), plugin.getLogger());
                    plugin.getLogger().info("Tournoi automatique programmé dans " + delayMinutes + " minute(s) ("
                        + plugin.activePlayers().count() + " joueur(s) actif(s) sur " + Bukkit.getOnlinePlayers().size() + " en ligne).");
                    pendingTournamentTask = new BukkitRunnable() {
                        @Override
                        public void run() {
                            pendingTournamentTask = null;
                            // En pause : un nouveau délai est tiré une fois la pause finie
                            if (System.currentTimeMillis() < pausedUntil) {
                                return;
                            }
                            // Les joueurs sont peut-être partis ou passés AFK pendant l'attente : le compte à rebours se relance seul
                            if (!plugin.activePlayers().atLeast(plugin.getConfig().getInt("settings.minimum-players", 10))) {
                                return;
                            }
                            List<Tournament> enabledTournaments = tournaments.values().stream()
                                .filter(Tournament::isEnabled)
                                .collect(Collectors.toList());
                            if (enabledTournaments.isEmpty()) {
                                plugin.getLogger().warning("config.yml : aucun tournoi n'est activé (enabled: true), rien ne part.");
                                return;
                            }
                            Tournament randomTournament = enabledTournaments.get(ThreadLocalRandom.current().nextInt(enabledTournaments.size()));
                            startTournament(randomTournament);
                        }
                    };
                    pendingTournamentTask.runTaskLater(plugin, delayMinutes * 60L * 20L);
                }
            }
        };
        autoSchedulerTask.runTaskTimer(SHFastTournament.getInstance(), 20L, 20L);
    }

    /** Délai en minutes tiré dans settings.interval : un nombre (« 3 ») ou une plage (« 24-40 », lue aussi à l'envers). Illisible : 10 minutes. */
    static int parseInterval(Object interval, Logger logger) {
        String[] bounds = String.valueOf(interval).split("-", 2);
        try {
            int first = Integer.parseInt(bounds[0].trim());
            int last = bounds.length == 1 ? first : Integer.parseInt(bounds[1].trim());
            return ThreadLocalRandom.current().nextInt(Math.min(first, last), Math.max(first, last) + 1);
        } catch (NumberFormatException e) {
            logger.warning("config.yml, settings.interval : « " + interval + " » n'est ni un nombre de minutes ni une plage comme 24-40, 10 minutes prises.");
            return 10;
        }
    }
}
