package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActivePlayersTest {

    @Test
    void secondsAreReadWithDotOrComma() {
        assertEquals(42, ActivePlayers.seconds("42"));
        assertEquals(42.5, ActivePlayers.seconds(" 42.5 "));
        assertEquals(42.5, ActivePlayers.seconds("42,5"));
        assertEquals(0, ActivePlayers.seconds("0"));
    }

    @Test
    void anythingButANumberIsUnreadable() {
        assertTrue(Double.isNaN(ActivePlayers.seconds("")));
        assertTrue(Double.isNaN(ActivePlayers.seconds(null)));
        assertTrue(Double.isNaN(ActivePlayers.seconds("(AFK)")));
        assertTrue(Double.isNaN(ActivePlayers.seconds("%shafkdetect_inactif_secondes%")));
        assertTrue(Double.isNaN(ActivePlayers.seconds("-5")));
        assertTrue(Double.isNaN(ActivePlayers.seconds("NaN")));
        assertTrue(Double.isNaN(ActivePlayers.seconds("Infinity")));
    }

    @Test
    void aPlayerIsIdleOnlyAboveTheThreshold() {
        assertFalse(ActivePlayers.isIdle(0, 300));
        assertFalse(ActivePlayers.isIdle(299, 300));
        assertFalse(ActivePlayers.isIdle(300, 300));
        assertTrue(ActivePlayers.isIdle(301, 300));
    }
}
