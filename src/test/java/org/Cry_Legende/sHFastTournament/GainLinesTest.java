package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GainLinesTest {
    @Test
    void uneLigneParGainEtMilliersSepares() {
        assertEquals("- 10 000 SHCoins\n- 2 Clés\n- 1 250 000 SHCoins",
            GainLines.of("10000 SHCoins, 2 Clés , 1250000 SHCoins", "- %gain%"));
        assertEquals("", GainLines.of("  ", "- %gain%"));
    }
}
