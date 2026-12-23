package org.Cry_Legende.sHFastTournament;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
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
        FileConfiguration config = SHFastTournament.getInstance().getConfig();
        ConfigurationSection tournamentsSection = config.getConfigurationSection("tournaments");
        if (tournamentsSection == null) {
            SHFastTournament.getInstance().getLogger().warning("Aucune configuration de tournois trouvée !");
            tournaments.clear();
            return;
        }
        Map<String, Tournament> loaded = new HashMap<>();
        for (String key : tournamentsSection.getKeys(false)) {
            ConfigurationSection section = tournamentsSection.getConfigurationSection(key);
            if (section != null) {
                Tournament tournament = new Tournament(key, section);
                if (tournament.invalidBarColor() != null) {
                    SHFastTournament.getInstance().getLogger().warning("Tournoi " + key + " : boss-bar '" + tournament.invalidBarColor()
                        + "' n'est pas une couleur de boss bar (BLUE, GREEN, PINK, PURPLE, RED, WHITE, YELLOW), la barre sera blanche.");
                }
                loaded.put(key, tournament);
            }
        }
        // En place : un tournoi en cours garde son objet Tournament et finit avec ses anciennes définitions
        tournaments.keySet().retainAll(loaded.keySet());
        tournaments.putAll(loaded);
    }

    public Tournament getTournament(String id) {
        return tournaments.get(id);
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
            Bukkit.getLogger().warning("Un tournoi est déjà en cours !");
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
                    Object intervalObj = plugin.getConfig().get("settings.interval", "10");
                    int delayMinutes = parseInterval(intervalObj);
                    Bukkit.getLogger().info("Tournoi automatique programmé dans " + delayMinutes + " minute(s) ("
                        + plugin.activePlayers().count() + " joueur(s) actif(s) sur " + Bukkit.getOnlinePlayers().size() + " en ligne).");
                    pendingTournamentTask = new BukkitRunnable() {
                        @Override
                        public void run() {
                            pendingTournamentTask = null;
                            // Les joueurs sont peut-être partis ou passés AFK pendant l'attente : le compte à rebours se relance seul
                            if (!plugin.activePlayers().atLeast(plugin.getConfig().getInt("settings.minimum-players", 10))) {
                                return;
                            }
                            List<Tournament> enabledTournaments = tournaments.values().stream()
                                .filter(Tournament::isEnabled)
                                .collect(Collectors.toList());
                            if (enabledTournaments.isEmpty()) {
                                Bukkit.getLogger().warning("Aucun tournoi activé dans la configuration !");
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

    /**
     * Analyse l'objet interval (chaîne ou nombre) et renvoie un délai en minutes.
     */
    int parseInterval(Object intervalObj) {
        String intervalStr = String.valueOf(intervalObj);
        if (intervalStr.contains("-")) {
            String[] parts = intervalStr.split("-");
            try {
                int min = Integer.parseInt(parts[0].trim());
                int max = Integer.parseInt(parts[1].trim());
                // Bornes inversées (ex. "40-24") : nextInt planterait à chaque seconde du planificateur
                if (max < min) {
                    int tmp = min;
                    min = max;
                    max = tmp;
                }
                return ThreadLocalRandom.current().nextInt(max - min + 1) + min;
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                return 10;
            }
        } else {
            try {
                return Integer.parseInt(intervalStr.trim());
            } catch (NumberFormatException e) {
                return 10;
            }
        }
    }
}
