package org.Cry_Legende.sHFastTournament;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.logging.Logger;

/**
 * Victoires de chaque joueur (wins.yml : uuid, puis nombre de victoires). Tout est gardé en mémoire ; le fichier est écrit hors du
 * fil principal à chaque victoire, par un fichier temporaire puis un remplacement. Les méthodes sont utilisables depuis n'importe
 * quel fil (PlaceholderAPI interroge hors du fil principal).
 */
public class WinsManager {

    private final File file;
    private final Logger logger;
    // Lance l'écriture du fichier : un fil asynchrone du plugin, ou sur place quand le plugin n'est plus actif
    private final Executor writer;
    private final FileConfiguration config;
    // Une victoire n'est pas encore dans le fichier
    private boolean dirty;
    // Une seule écriture du fichier à la fois, sans retenir le verrou des victoires pendant qu'elle dure
    private final Object writeLock = new Object();

    WinsManager(File file, Logger logger, Executor writer) {
        this.file = file;
        this.logger = logger;
        this.writer = writer;
        this.config = YamlConfiguration.loadConfiguration(file);
    }

    public synchronized int getWins(UUID uuid) {
        return config.getInt(uuid.toString(), 0);
    }

    public void addWin(UUID uuid) {
        synchronized (this) {
            config.set(uuid.toString(), getWins(uuid) + 1);
            dirty = true;
        }
        writer.execute(this::save);
    }

    /** Copie de toutes les victoires enregistrées (uuid -> total), pour l'importation en base du réseau. */
    public synchronized Map<UUID, Integer> snapshot() {
        Map<UUID, Integer> out = new LinkedHashMap<>();
        for (String key : config.getKeys(false)) {
            try {
                out.put(UUID.fromString(key), config.getInt(key, 0));
            } catch (IllegalArgumentException ignored) {
                // clé qui n'est pas un uuid : ignorée
            }
        }
        return out;
    }

    /** Écrit wins.yml s'il a changé depuis la dernière écriture. À appeler aussi à l'arrêt du plugin. */
    void save() {
        synchronized (writeLock) {
            String text;
            synchronized (this) {
                if (!dirty) {
                    return;
                }
                dirty = false;
                text = config.saveToString();
            }
            try {
                EcritureAtomique.ecrire(file, text);
            } catch (IOException e) {
                synchronized (this) {
                    dirty = true;
                }
                logger.severe("Impossible d'écrire " + file.getName() + " : " + e.getMessage());
            }
        }
    }
}
