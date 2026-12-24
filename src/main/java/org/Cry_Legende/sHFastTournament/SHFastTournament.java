package org.Cry_Legende.sHFastTournament;

import org.Cry_Legende.socle.FichierConfig;
import org.Cry_Legende.socle.Socle;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class SHFastTournament extends JavaPlugin {

    /** Sections de contenu de config.yml : les exemples du jar n'y sont jamais ajoutés. */
    private static final String[] CONTENUS = {"tournaments", "settings.rewards", "settings.log.rewards"};

    private static SHFastTournament instance;
    // Remplacés par reload() pendant que les écouteurs des threads des régions lisent
    private volatile FileConfiguration config;
    private volatile JumpSettings jumpSettings = JumpSettings.DEFAULT;
    private volatile boolean capDamageToHealth = true;
    private volatile boolean countStacks = false;
    private volatile ActivePlayers activePlayers = new ActivePlayers("", 300, true, java.util.logging.Logger.getLogger("SHFastTournament"));
    private TournamentManager tournamentManager;
    private WinsManager winsManager;
    private RecordBook recordBook;
    // Nul sans PlaceholderAPI
    private PlaceholderHook placeholders;

    @Override
    public void onEnable() {
        instance = this;
        Socle.demarrer(this);
        reloadConfig();
        Messages.apply(readOrJar("messages.yml"));

        // --- initialisation winsManager
        winsManager = new WinsManager(new File(getDataFolder(), "wins.yml"), getLogger(), this::runAsync);
        recordBook = new RecordBook(new File(getDataFolder(), "records.yml"), getLogger());

        // --- registration PlaceholderAPI
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            placeholders = new PlaceholderHook(this);
            placeholders.register();
        }

        tournamentManager = new TournamentManager();
        tournamentManager.loadTournaments();
        tournamentManager.startAutoScheduler();

        PluginCommand command = getCommand("shfasttournament");
        if (command != null) {
            command.setExecutor(new TournamentCommand());
            command.setTabCompleter(new TournamentTabCompleter());
        } else {
            getLogger().warning("La commande 'shfasttournament' n'est pas définie dans plugin.yml");
        }

        getServer().getPluginManager().registerEvents(new TournamentListener(this), this);
    }

    @Override
    public void onDisable() {
        if (placeholders != null) {
            placeholders.unregister();
        }
        if (tournamentManager != null) {
            tournamentManager.shutdown();
        }
        if (recordBook != null) {
            recordBook.save();
        }
        if (winsManager != null) {
            winsManager.save();
        }
    }

    /**
     * Relit config.yml et messages.yml. Les deux fichiers sont lus avant de remplacer quoi que ce soit : si l'un est
     * invalide, l'ancienne configuration reste active. Les définitions de tournois sont remplacées dans le gestionnaire
     * existant ; un tournoi en cours finit avec les anciennes. wins.yml n'est pas touché.
     *
     * @return null si tout est rechargé, sinon le fichier et l'erreur
     */
    String reload() {
        FileConfiguration loadedConfig;
        FileConfiguration loadedMessages;
        try {
            loadedConfig = FichierConfig.charger(this, "config.yml", CONTENUS);
            loadedMessages = FichierConfig.charger(this, "messages.yml");
        } catch (IOException | InvalidConfigurationException e) {
            return e.getMessage();
        }
        applyConfig(loadedConfig);
        Messages.apply(loadedMessages);
        tournamentManager.loadTournaments();
        return null;
    }

    /**
     * config.yml du serveur, complété des options nouvelles du jar (les tournois et les récompenses du jar ne sont jamais
     * ajoutés), avec celui du jar en valeurs par défaut.
     */
    @Override
    public FileConfiguration getConfig() {
        if (config == null) {
            reloadConfig();
        }
        return config;
    }

    /** Relit config.yml. Illisible : les valeurs du jar s'appliquent et l'erreur est écrite dans la console. */
    @Override
    public void reloadConfig() {
        applyConfig(readOrJar("config.yml", CONTENUS));
    }

    /** Le fichier du serveur, ou celui du jar s'il est illisible (dit dans la console, le fichier n'est pas touché). */
    private FileConfiguration readOrJar(String name, String... contents) {
        try {
            return FichierConfig.charger(this, name, contents);
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe(e.getMessage() + ". Les valeurs du jar s'appliquent en attendant.");
            YamlConfiguration jar = new YamlConfiguration();
            try (InputStream in = getResource(name)) {
                if (in != null) {
                    jar.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
                }
            } catch (IOException ex) {
                getLogger().warning(name + " du jar illisible : " + ex.getMessage());
            }
            return jar;
        }
    }

    private void applyConfig(FileConfiguration loaded) {
        config = loaded;
        jumpSettings = JumpSettings.from(loaded.getConfigurationSection("settings.jump"));
        capDamageToHealth = loaded.getBoolean("settings.damage.cap-to-health", true);
        countStacks = loaded.getBoolean("settings.kills.count-stacks", false);
        activePlayers = ActivePlayers.from(loaded, getLogger());
    }

    /** Réglages des tournois JUMP, lus une fois par chargement de la config. */
    JumpSettings jumpSettings() {
        return jumpSettings;
    }

    /** settings.damage.cap-to-health, lu une fois par chargement de la config. */
    boolean capDamageToHealth() {
        return capDamageToHealth;
    }

    /** settings.kills.count-stacks, lu une fois par chargement de la config. */
    boolean countStacks() {
        return countStacks;
    }

    /** Les joueurs qui comptent pour settings.minimum-players. */
    ActivePlayers activePlayers() {
        return activePlayers;
    }

    /** Écriture de fichier hors du fil principal ; sur place si le plugin n'est plus actif (arrêt). */
    private void runAsync(Runnable task) {
        if (isEnabled()) {
            getServer().getScheduler().runTaskAsynchronously(this, task);
        } else {
            task.run();
        }
    }

    /** Part des points du 3e qu'un joueur classé après lui doit atteindre pour la récompense de participation. */
    static double participationThreshold() {
        return getInstance().getConfig().getDouble("settings.participation-threshold", 0.5);
    }

    public WinsManager getWinsManager() {
        return winsManager;
    }

    /** Meilleur score de chaque joueur à chaque tournoi de ce serveur. */
    RecordBook getRecordBook() {
        return recordBook;
    }

    /** Victoires d'un joueur, d'après wins.yml. */
    public int getWins(UUID uuid) {
        return winsManager.getWins(uuid);
    }

    public static SHFastTournament getInstance() {
        return instance;
    }

    public TournamentManager getTournamentManager() {
        return tournamentManager;
    }
}
