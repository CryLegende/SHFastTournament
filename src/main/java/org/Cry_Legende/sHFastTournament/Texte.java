package org.Cry_Legende.sHFastTournament;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

/**
 * Textes de config.yml et de messages.yml (codes « &x ») vers des composants Adventure : sans passer par l'API ChatColor,
 * dépréciée, ni par les envois de chaînes brutes. Le rendu est celui de ChatColor.translateAlternateColorCodes.
 */
final class Texte {

    private static final String CODES = "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx";
    private static final LegacyComponentSerializer SECTION = LegacyComponentSerializer.builder()
        .character('§').hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    private Texte() {
    }

    /** « &a » devient « §a » : mêmes codes que ChatColor.translateAlternateColorCodes. */
    static String translate(String text) {
        if (text == null || text.indexOf('&') < 0) {
            return text == null ? "" : text;
        }
        char[] chars = text.toCharArray();
        for (int i = 0; i < chars.length - 1; i++) {
            if (chars[i] == '&' && CODES.indexOf(chars[i + 1]) > -1) {
                chars[i] = '§';
                chars[i + 1] = Character.toLowerCase(chars[i + 1]);
            }
        }
        return new String(chars);
    }

    static Component component(String text) {
        return SECTION.deserialize(translate(text));
    }

    /** Le texte sans ses codes de couleur. */
    static String plain(String text) {
        return PlainTextComponentSerializer.plainText().serialize(component(text));
    }

    static void send(CommandSender to, String text) {
        to.sendMessage(component(text));
    }

    static void broadcast(String text) {
        Bukkit.broadcast(component(text));
    }
}
