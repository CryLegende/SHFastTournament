package org.Cry_Legende.sHFastTournament;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Écrit un fichier de données par un fichier temporaire puis un remplacement : un arrêt en cours d'écriture ne laisse jamais un fichier coupé. */
final class EcritureAtomique {

    private EcritureAtomique() {
    }

    static void ecrire(File file, String content) throws IOException {
        File parent = file.getAbsoluteFile().getParentFile();
        parent.mkdirs();
        Path temp = new File(parent, file.getName() + ".tmp").toPath();
        try {
            Files.writeString(temp, content, StandardCharsets.UTF_8);
            try {
                Files.move(temp, file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
