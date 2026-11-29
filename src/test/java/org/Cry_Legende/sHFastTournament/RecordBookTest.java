package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Records personnels par tournoi : premier passage, record battu ou non, un record par tournoi, fichier. */
class RecordBookTest {

    private static final UUID A = UUID.nameUUIDFromBytes("OfflinePlayer:A".getBytes());
    private static final UUID B = UUID.nameUUIDFromBytes("OfflinePlayer:B".getBytes());

    private static RecordBook book(File dir) {
        return new RecordBook(new File(dir, "records.yml"), Logger.getAnonymousLogger());
    }

    @Test
    void firstPassageIsARecordWithNoPrevious(@TempDir File dir) {
        RecordBook book = book(dir);
        RecordBook.Outcome outcome = book.submit(A, "Bucheron", 143);
        assertTrue(outcome.record());
        assertTrue(outcome.first());
        assertEquals(143, book.best(A, "Bucheron"));
    }

    @Test
    void beatingAndMissingTheRecord(@TempDir File dir) {
        RecordBook book = book(dir);
        book.submit(A, "Bucheron", 100);
        RecordBook.Outcome better = book.submit(A, "Bucheron", 130);
        assertTrue(better.record());
        assertFalse(better.first());
        assertEquals(100, better.previous());
        RecordBook.Outcome worse = book.submit(A, "Bucheron", 90);
        assertFalse(worse.record());
        assertEquals(130, worse.previous());
        assertEquals(130, book.best(A, "Bucheron"));
    }

    @Test
    void sameScoreIsNotARecord(@TempDir File dir) {
        RecordBook book = book(dir);
        book.submit(A, "Bucheron", 100);
        assertFalse(book.submit(A, "Bucheron", 100).record());
    }

    @Test
    void oneRecordPerTournamentAndPerPlayer(@TempDir File dir) {
        RecordBook book = book(dir);
        book.submit(A, "Bucheron", 100);
        assertTrue(book.submit(A, "Mineur-de-Fer", 20).first());
        assertTrue(book.submit(B, "Bucheron", 5).first());
        assertEquals(100, book.best(A, "Bucheron"));
        assertEquals(20, book.best(A, "Mineur-de-Fer"));
        assertEquals(5, book.best(B, "Bucheron"));
        assertEquals(-1, book.best(B, "Mineur-de-Fer"));
    }

    @Test
    void tournamentIdIgnoresCase(@TempDir File dir) {
        RecordBook book = book(dir);
        book.submit(A, "Mineur-de-Fer", 20);
        assertEquals(20, book.best(A, "mineur-de-fer"));
        assertFalse(book.submit(A, "MINEUR-DE-FER", 15).record());
    }

    @Test
    void zeroScoreNeverCounts(@TempDir File dir) {
        RecordBook book = book(dir);
        assertFalse(book.submit(A, "Bucheron", 0).record());
        assertEquals(-1, book.best(A, "Bucheron"));
    }

    @Test
    void recordsSurviveARestart(@TempDir File dir) {
        RecordBook first = book(dir);
        first.submit(A, "Bucheron", 143);
        first.submit(B, "Mineur-de-Fer", 7);
        first.save();
        assertTrue(new File(dir, "records.yml").isFile());
        assertFalse(new File(dir, "records.yml.tmp").exists());

        RecordBook second = book(dir);
        assertEquals(143, second.best(A, "Bucheron"));
        assertEquals(7, second.best(B, "mineur-de-fer"));
        RecordBook.Outcome outcome = second.submit(A, "Bucheron", 150);
        assertTrue(outcome.record());
        assertEquals(143, outcome.previous());
    }

    @Test
    void nothingIsWrittenWhenNothingChanged(@TempDir File dir) {
        RecordBook book = book(dir);
        book.save();
        assertFalse(new File(dir, "records.yml").exists());
        book.submit(A, "Bucheron", 1);
        book.save();
        assertTrue(new File(dir, "records.yml").exists());
    }
}
