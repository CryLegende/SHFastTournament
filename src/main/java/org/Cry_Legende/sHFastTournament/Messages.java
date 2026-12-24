package org.Cry_Legende.sHFastTournament;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.List;

/** Les textes de messages.yml. Une clé absente du fichier du serveur a le texte du jar. */
final class Messages {

    // Remplacé par /shfasttournament reload pendant que les écouteurs des autres fils lisent
    private static volatile FileConfiguration messages = new YamlConfiguration();

    private Messages() {
    }

    static void apply(FileConfiguration loaded) {
        messages = loaded;
    }

    /** Le texte de cette clé, vide si elle n'existe nulle part. */
    static String get(String key) {
        // getString(clé, valeur) ignorerait le texte du jar
        String value = messages.getString(key);
        return value != null ? value : "";
    }

    static List<String> getList(String key) {
        return messages.getStringList(key);
    }
}
