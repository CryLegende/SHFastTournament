package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Lignes de fin de tournoi : place en phrase, nombres, record battu, premier passage, record pas battu. */
class EndLinesTest {

    private static final EndLines.RecordTexts TEXTS = new EndLines.RecordTexts(
        "NEW %points% %points-name% / avant %record% / %event-name%", "FIRST %points% %points-name%", "CURRENT %record% %points-name%");

    @Test
    void ordinals() {
        assertEquals("1er", EndLines.ordinal(1));
        assertEquals("2e", EndLines.ordinal(2));
        assertEquals("4e", EndLines.ordinal(4));
        assertEquals("21e", EndLines.ordinal(21));
    }

    @Test
    void thousandsAreSeparatedBySpaces() {
        assertEquals("12", EndLines.nombre(12));
        assertEquals("1 240", EndLines.nombre(1240));
        assertEquals("1 234 567", EndLines.nombre(1234567));
    }

    @Test
    void placeSentence() {
        assertEquals("Vous finissez 4e avec 1 240 bloc(s).",
            EndLines.place("Vous finissez %place% avec %points% %points-name%.", 4, 1240, "bloc(s)"));
    }

    @Test
    void newRecordShowsThePreviousOne() {
        String line = EndLines.record(new RecordBook.Outcome(1100, true), 1240, "bloc(s)", "Bucheron", TEXTS);
        assertEquals("NEW 1 240 bloc(s) / avant 1 100 / Bucheron", line);
    }

    @Test
    void firstPassageHasItsOwnText() {
        String line = EndLines.record(new RecordBook.Outcome(-1, true), 240, "bloc(s)", "Bucheron", TEXTS);
        assertEquals("FIRST 240 bloc(s)", line);
    }

    @Test
    void missedRecordShowsTheRecordToBeat() {
        String line = EndLines.record(new RecordBook.Outcome(1510, false), 1240, "bloc(s)", "Bucheron", TEXTS);
        assertEquals("CURRENT 1 510 bloc(s)", line);
    }

    @Test
    void emptyTextMeansNoLine() {
        EndLines.RecordTexts silent = new EndLines.RecordTexts("", "", "");
        assertEquals("", EndLines.record(new RecordBook.Outcome(10, true), 20, "p", "T", silent));
        assertEquals("", EndLines.record(new RecordBook.Outcome(10, false), 5, "p", "T", silent));
    }

    @Test
    void halftimeSaysParticipantsAndPlaceOnly() {
        String template = "Mi-temps %participants%, vous etes %place%";
        assertEquals("Mi-temps 12 participants, vous etes 3e",
            EndLines.halftime(template, 12, 3, "%count% participant", "%count% participants"));
        assertEquals("Mi-temps 1 participant, vous etes 1er",
            EndLines.halftime(template, 1, 1, "%count% participant", "%count% participants"));
    }
}
