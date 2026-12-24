package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Un bloc posé pendant le tournoi ne rapporte rien, même tombé plus bas. */
class PlacedBlocksTest {

    private static final UUID MONDE = UUID.randomUUID();
    private static final UUID SABLE = UUID.randomUUID();

    private static PlacedBlocks.Key bloc(int y) {
        return new PlacedBlocks.Key(MONDE, 0, y, 0);
    }

    @Test
    void aPlacedBlockIsForgottenOnceBroken() {
        PlacedBlocks poses = new PlacedBlocks();
        poses.add(bloc(64));
        assertTrue(poses.remove(bloc(64)));
        assertFalse(poses.remove(bloc(64)));
    }

    @Test
    void placedSandIsFollowedWhereItLands() {
        PlacedBlocks poses = new PlacedBlocks();
        poses.add(bloc(70));
        poses.falls(bloc(70), SABLE);
        assertFalse(poses.remove(bloc(70)));
        poses.lands(bloc(64), SABLE);
        assertTrue(poses.remove(bloc(64)));
    }

    @Test
    void naturalSandThatFallsStillCounts() {
        PlacedBlocks poses = new PlacedBlocks();
        poses.falls(bloc(70), SABLE);
        poses.lands(bloc(64), SABLE);
        assertFalse(poses.remove(bloc(64)));
    }
}
