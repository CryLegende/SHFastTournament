package org.Cry_Legende.sHFastTournament;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Meilleur score de chaque joueur à chaque tournoi (records.yml : uuid, puis id du tournoi en minuscules, puis points arrondis).
 * Un score n'est un record que s'il dépasse le précédent d'au moins un point entier : deux scores qui s'affichent pareil
 * ne font jamais « Nouveau record ».
 * <p>
 * Tout est gardé en mémoire ; le fichier est écrit après chaque fin de tournoi, hors du fil principal. Les méthodes sont
 * utilisables depuis n'importe quel fil.
 */
final class RecordBook {

    /**
     * Ce que donne un score soumis.
     *
     * @param previous record d'avant, -1 s'il n'y en avait pas
     * @param record   vrai si ce score bat le record d'avant (ou s'il n'y en avait pas)
     */
    record Outcome(long previous, boolean record) {

        boolean first() {
            return previous < 0;
        }
    }

    private final File file;
    private final Logger logger;
    private final Map<UUID, Map<String, Long>> best = new HashMap<>();
    // Un record a changé depuis la dernière écriture
    private boolean dirty;
    // Une seule écriture du fichier à la fois, sans retenir le verrou des scores pendant qu'elle dure
    private final Object writeLock = new Object();

    RecordBook(File file, Logger logger) {
        this.file = file;
        this.logger = logger;
        load();
    }

    private void load() {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        synchronized (this) {
            for (String key : yaml.getKeys(false)) {
                UUID uuid;
                try {
                    uuid = UUID.fromString(key);
                } catch (IllegalArgumentException e) {
                    continue;
                }
                ConfigurationSection section = yaml.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                Map<String, Long> scores = new HashMap<>();
                for (String tournament : section.getKeys(false)) {
                    long points = section.getLong(tournament, -1L);
                    if (points >= 0) {
                        scores.put(tournament, points);
                    }
                }
                if (!scores.isEmpty()) {
                    best.put(uuid, scores);
                }
            }
        }
    }

    /** Record du joueur à ce tournoi, -1 s'il n'en a pas. */
    synchronized long best(UUID uuid, String tournamentId) {
        Map<String, Long> scores = best.get(uuid);
        return scores == null ? -1L : scores.getOrDefault(key(tournamentId), -1L);
    }

    /** Enregistre le score d'un joueur à la fin d'un tournoi et dit s'il bat son record. Un score de 0 ne compte pas. */
    synchronized Outcome submit(UUID uuid, String tournamentId, long points) {
        long previous = best(uuid, tournamentId);
        boolean record = points > 0 && points > previous;
        if (record) {
            best.computeIfAbsent(uuid, ignored -> new HashMap<>()).put(key(tournamentId), points);
            dirty = true;
        }
        return new Outcome(previous, record);
    }

    private static String key(String tournamentId) {
        return tournamentId.toLowerCase(Locale.ROOT);
    }

    /** Écrit records.yml (fichier temporaire puis remplacement : un arrêt en cours d'écriture ne laisse pas un fichier coupé). */
    void save() {
        Map<UUID, Map<String, Long>> copy = new LinkedHashMap<>();
        synchronized (this) {
            if (!dirty) {
                return;
            }
            dirty = false;
            best.forEach((uuid, scores) -> copy.put(uuid, new LinkedHashMap<>(scores)));
        }
        synchronized (writeLock) {
            YamlConfiguration yaml = new YamlConfiguration();
            copy.forEach((uuid, scores) -> {
                ConfigurationSection section = yaml.createSection(uuid.toString());
                scores.forEach(section::set);
            });
            File parent = file.getParentFile();
            File temp = new File(parent, file.getName() + ".tmp");
            try {
                if (parent != null) {
                    parent.mkdirs();
                }
                yaml.save(temp);
                try {
                    Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                synchronized (this) {
                    dirty = true;
                }
                logger.severe("Impossible d'écrire " + file.getName() + " : " + e.getMessage());
            }
        }
    }
}
