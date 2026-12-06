package org.Cry_Legende.sHFastTournament;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Codes « &x » des textes de config : mêmes couleurs et styles qu'avec ChatColor, sans l'API dépréciée. */
class TexteTest {

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    void translateKeepsTheChatColorBehaviour() {
        assertEquals("§aok §lgras §rfin", Texte.translate("&aok &lgras &rfin"));
        // majuscules ramenées en minuscules, comme ChatColor
        assertEquals("§a§b", Texte.translate("&A&B"));
        // un « & » qui n'est pas un code reste tel quel
        assertEquals("a & b &z fin&", Texte.translate("a & b &z fin&"));
        assertEquals("", Texte.translate(null));
    }

    @Test
    void colorsAndStylesAreApplied() {
        Component component = Texte.component("&a&lVert gras&r nu");
        assertEquals("Vert gras nu", plain(component));
        Component first = component.children().isEmpty() ? component : component.children().get(0);
        assertEquals(NamedTextColor.GREEN, first.color());
        assertTrue(first.hasDecoration(TextDecoration.BOLD));
    }

    @Test
    void plainTextDropsEveryCode() {
        assertEquals("« SH » Mini tournoi", Texte.plain("&7&l« &c&lSH &8&l» &7Mini tournoi"));
        assertEquals("🌱 Plantation", Texte.plain("&a🌱 Plantation"));
    }

    @Test
    void hexColorsInTheLongFormAreUnderstood() {
        Component component = Texte.component("&x&f&f&0&0&0&0rouge");
        assertEquals("rouge", plain(component));
        assertEquals(TextColor.color(0xff0000), component.color() != null ? component.color() : component.children().get(0).color());
    }

    @Test
    void emptyStringGivesAnEmptyComponent() {
        assertEquals("", plain(Texte.component("")));
    }
}
