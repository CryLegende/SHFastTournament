package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Victoires : comptées en mémoire, écrites hors du fil appelant, fichier jamais coupé, relu au démarrage. */
class WinsManagerTest {

    private static final UUID A = UUID.nameUUIDFromBytes("OfflinePlayer:A".getBytes());
    private static final UUID B = UUID.nameUUIDFromBytes("OfflinePlayer:B".getBytes());

    private static WinsManager manager(File file, List<Runnable> queued) {
        return new WinsManager(file, Logger.getAnonymousLogger(), queued::add);
    }

    @Test
    void addingAWinDoesNotWriteOnTheCallingThread(@TempDir File dir) {
        File file = new File(dir, "wins.yml");
        List<Runnable> queued = new ArrayList<>();
        WinsManager wins = manager(file, queued);
        wins.addWin(A);
        assertEquals(1, wins.getWins(A));
        assertFalse(file.exists());
        assertEquals(1, queued.size());
        queued.get(0).run();
        assertTrue(file.isFile());
    }

    @Test
    void winsSurviveARestart(@TempDir File dir) {
        File file = new File(dir, "wins.yml");
        WinsManager wins = new WinsManager(file, Logger.getAnonymousLogger(), Runnable::run);
        wins.addWin(A);
        wins.addWin(A);
        wins.addWin(B);
        WinsManager again = new WinsManager(file, Logger.getAnonymousLogger(), Runnable::run);
        assertEquals(2, again.getWins(A));
        assertEquals(1, again.getWins(B));
        assertEquals(0, again.getWins(UUID.randomUUID()));
    }

    @Test
    void saveIsIdempotentAndLeavesNoTemporaryFile(@TempDir File dir) {
        File file = new File(dir, "wins.yml");
        List<Runnable> queued = new ArrayList<>();
        WinsManager wins = manager(file, queued);
        wins.addWin(A);
        wins.save();
        long modified = file.lastModified();
        wins.save();
        assertEquals(modified, file.lastModified());
        assertFalse(new File(dir, "wins.yml.tmp").exists());
    }

    @Test
    void existingFileIsNeverReplacedByAHalfWrittenOne(@TempDir File dir) throws Exception {
        File file = new File(dir, "wins.yml");
        Files.writeString(file.toPath(), A + ": 5\nnot-a-uuid: 3\n", StandardCharsets.UTF_8);
        WinsManager wins = new WinsManager(file, Logger.getAnonymousLogger(), Runnable::run);
        wins.addWin(A);
        String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        assertTrue(text.contains(A + ": 6"), text);
        // une clé qui n'est pas un uuid est gardée dans le fichier
        assertTrue(text.contains("not-a-uuid: 3"), text);
        assertEquals(6, wins.getWins(A));
    }

    /** Une faute faite à la main dans wins.yml ne coûte pas les victoires de tout le monde à la victoire suivante. */
    @Test
    void anUnreadableFileIsKeptAside(@TempDir File dir) throws Exception {
        File file = new File(dir, "wins.yml");
        String broken = A + ": 5\n" + B + ": '3\n";
        Files.writeString(file.toPath(), broken, StandardCharsets.UTF_8);
        Logger quiet = Logger.getAnonymousLogger();
        quiet.setUseParentHandlers(false);
        WinsManager wins = new WinsManager(file, quiet, Runnable::run);
        wins.addWin(A);
        assertEquals(broken, Files.readString(new File(dir, "wins.yml.illisible").toPath(), StandardCharsets.UTF_8));
        assertEquals(1, new WinsManager(file, quiet, Runnable::run).getWins(A));
    }

    @Test
    void concurrentWinsAreAllCountedAndTheFileEndsComplete(@TempDir File dir) throws Exception {
        File file = new File(dir, "wins.yml");
        var pool = Executors.newFixedThreadPool(8);
        WinsManager wins = new WinsManager(file, Logger.getAnonymousLogger(), pool::execute);
        CountDownLatch done = new CountDownLatch(200);
        for (int i = 0; i < 200; i++) {
            pool.execute(() -> {
                wins.addWin(A);
                done.countDown();
            });
        }
        assertTrue(done.await(10, TimeUnit.SECONDS));
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        assertEquals(200, wins.getWins(A));
        wins.save();
        assertEquals(200, new WinsManager(file, Logger.getAnonymousLogger(), Runnable::run).getWins(A));
    }
}
