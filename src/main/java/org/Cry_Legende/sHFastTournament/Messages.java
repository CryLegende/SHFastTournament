package org.Cry_Legende.sHFastTournament;

import org.Cry_Legende.socle.FichierConfig;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.List;

/** Lecture de messages.yml. */
public final class Messages {

    // Remplacé par /shfasttournament reload pendant que les écouteurs des autres threads lisent
    private static volatile FileConfiguration messages = new YamlConfiguration();

    private Messages() {
    }

    /** Lit messages.yml au démarrage. Illisible : les textes par défaut du code sont utilisés et l'erreur est écrite dans la console. */
    public static void load(JavaPlugin plugin) {
        try {
            messages = read(plugin);
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().severe("messages.yml illisible, textes par défaut utilisés : " + describe(e));
            messages = new YamlConfiguration();
        }
    }

    /**
     * Lit messages.yml sans rien remplacer : à appliquer avec {@link #apply} une fois tous les fichiers relus. Un texte
     * ajouté dans une nouvelle version est écrit dans le fichier du serveur avec le texte du jar.
     */
    public static FileConfiguration read(JavaPlugin plugin) throws IOException, InvalidConfigurationException {
        return FichierConfig.charger(plugin, "messages.yml");
    }

    public static void apply(FileConfiguration loaded) {
        messages = loaded;
    }

    /** Message d'une exception de lecture YAML sur une seule ligne. */
    public static String describe(Exception e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        return message.replaceAll("\\s*\\R\\s*", " ").trim();
    }

    public static String get(String key, String def) {
        // Sans valeur par défaut explicite, getString lit celle du jar ; la valeur du code ne sert que si le jar n'a pas la clé
        String value = messages.getString(key);
        return value != null ? value : def;
    }

    /** Texte du fichier du serveur ou, à défaut, du jar ; vide si la clé n'existe nulle part (aucune ligne n'est alors envoyée). */
    public static String get(String key) {
        return get(key, "");
    }

    public static List<String> getList(String key) {
        return messages.getStringList(key);
    }
}
