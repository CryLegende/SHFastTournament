package org.Cry_Legende.sHFastTournament;

import org.Cry_Legende.socle.FichierConfig;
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
import java.util.logging.Level;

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

    @Override
    public void onEnable() {
        instance = this;
        declarerPermissions();
        reloadConfig();
        Messages.load(this);

        // --- initialisation winsManager
        winsManager = new WinsManager(new File(getDataFolder(), "wins.yml"), getLogger(), this::runAsync);
        recordBook = new RecordBook(new File(getDataFolder(), "records.yml"), getLogger());

        // --- registration PlaceholderAPI
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new PlaceholderHook(this).register();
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
        try {
            loadedConfig = FichierConfig.charger(this, "config.yml", CONTENUS);
        } catch (IOException | InvalidConfigurationException e) {
            return "config.yml : " + Messages.describe(e).replaceFirst("^config\\.yml : ", "");
        }
        FileConfiguration loadedMessages;
        try {
            loadedMessages = Messages.read(this);
        } catch (IOException | InvalidConfigurationException e) {
            return "messages.yml : " + Messages.describe(e).replaceFirst("^messages\\.yml : ", "");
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
        try {
            applyConfig(FichierConfig.charger(this, "config.yml", CONTENUS));
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe("config.yml illisible, valeurs du jar utilisées : " + Messages.describe(e));
            YamlConfiguration empty = new YamlConfiguration();
            try (InputStream in = getResource("config.yml")) {
                if (in != null) {
                    empty.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
                }
            } catch (IOException ex) {
                getLogger().warning("config.yml du jar illisible : " + ex.getMessage());
            }
            applyConfig(empty);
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

    /**
     * Les permissions de plugin.yml que le serveur ne connaît pas encore. Un chargement à chaud (PlugMan) ne les déclare
     * pas, et une permission inconnue est refusée à tout joueur qui n'est pas op.
     */
    private void declarerPermissions() {
        var pm = getServer().getPluginManager();
        int n = 0;
        for (org.bukkit.permissions.Permission p : getPluginMeta().getPermissions()) {
            if (pm.getPermission(p.getName()) == null) {
                pm.addPermission(p);
                n++;
            }
        }
        if (n > 0) {
            getLogger().info(n + " permission(s) déclarée(s) au serveur, absentes après un chargement à chaud.");
        }
    }
}
