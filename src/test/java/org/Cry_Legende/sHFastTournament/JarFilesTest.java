package org.Cry_Legende.sHFastTournament;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Les fichiers livrés : chaque texte employé par le code y est, chaque tournoi d'exemple est juste. */
class JarFilesTest {

    private static YamlConfiguration jar(String name) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(new File("src/main/resources", name));
        return yaml;
    }

    @Test
    void everyTextTheCodeUsesIsInMessagesYml() throws Exception {
        YamlConfiguration messages = jar("messages.yml");
        Pattern used = Pattern.compile("(?:\\bmessage|Messages\\.get|Messages\\.getList)\\(\"([^\"]+)\"");
        int count = 0;
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Matcher m = used.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (m.find()) {
                    assertTrue(messages.isSet(m.group(1)), file.getFileName() + " : " + m.group(1));
                    count++;
                }
            }
        }
        assertTrue(count > 30, "" + count);
    }

    @Test
    void theExampleTournamentsAreRight() throws Exception {
        ConfigurationSection tournaments = jar("config.yml").getConfigurationSection("tournaments");
        for (String id : tournaments.getKeys(false)) {
            Tournament t = new Tournament(id, tournaments.getConfigurationSection(id), (kind, name) -> Set.of(name));
            assertEquals(List.of(), t.problems(), id);
        }
    }
}
