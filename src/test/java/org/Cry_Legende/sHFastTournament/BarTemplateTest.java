package org.Cry_Legende.sHFastTournament;

import org.Cry_Legende.sHFastTournament.BarTemplate.Slot;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Texte à trous de la boss bar : même résultat qu'une suite de replace, variables inutilisées repérées. */
class BarTemplateTest {

    private static String[] values(String event, String time, String points, String pointsName, String rank, String participants) {
        String[] values = new String[Slot.values().length];
        values[Slot.EVENT_NAME.ordinal()] = event;
        values[Slot.TIME.ordinal()] = time;
        values[Slot.POINTS.ordinal()] = points;
        values[Slot.POINTS_NAME.ordinal()] = pointsName;
        values[Slot.RANK.ordinal()] = rank;
        values[Slot.PARTICIPANTS.ordinal()] = participants;
        return values;
    }

    @Test
    void fillsEveryVariable() {
        String template = "&5&lMini tournoi: &e%event-name% &7- &e%points% &7%points-name% - (&f%time%&7) #%rank%/%participants%";
        BarTemplate parsed = BarTemplate.parse(template);
        String expected = template.replace("%event-name%", "Bûcheron").replace("%time%", "09:58").replace("%points%", "12")
            .replace("%points-name%", "bloc(s)").replace("%rank%", "3").replace("%participants%", "7");
        assertEquals(expected, parsed.render(values("Bûcheron", "09:58", "12", "bloc(s)", "3", "7")));
    }

    @Test
    void unknownTokensAndLoosePercentSignsStayAsTheyAre() {
        BarTemplate parsed = BarTemplate.parse("100% %foo% %points%% %");
        assertEquals("100% %foo% 5% %", parsed.render(values("e", "t", "5", "p", "r", "n")));
    }

    @Test
    void reportsWhichVariablesAreUsed() {
        BarTemplate parsed = BarTemplate.parse("&e%points% %time%");
        assertTrue(parsed.uses(Slot.POINTS));
        assertTrue(parsed.uses(Slot.TIME));
        assertFalse(parsed.uses(Slot.RANK));
        assertFalse(parsed.uses(Slot.PARTICIPANTS));
    }

    @Test
    void aVariableWithoutValueIsLeftInPlace() {
        assertEquals("a %rank% b", BarTemplate.parse("a %rank% b").render(new String[Slot.values().length]));
    }

    @Test
    void emptyTemplateRendersNothing() {
        assertEquals("", BarTemplate.parse("").render(new String[Slot.values().length]));
    }
}
