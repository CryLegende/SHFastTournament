package org.Cry_Legende.sHFastTournament;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinimumGateTest {

    @Test
    void enoughPlayersNeverCancel() {
        MinimumGate gate = new MinimumGate();
        assertFalse(gate.mustCancel(true, 0, 30_000));
        assertFalse(gate.mustCancel(true, 100_000, 30_000));
    }

    @Test
    void aShortDipIsTolerated() {
        MinimumGate gate = new MinimumGate();
        assertFalse(gate.mustCancel(false, 1_000, 30_000));
        assertFalse(gate.mustCancel(false, 20_000, 30_000));
        // revenu à temps : la tolérance repart de zéro
        assertFalse(gate.mustCancel(true, 25_000, 30_000));
        assertFalse(gate.mustCancel(false, 26_000, 30_000));
        assertFalse(gate.mustCancel(false, 55_000, 30_000));
    }

    @Test
    void aLongDipCancels() {
        MinimumGate gate = new MinimumGate();
        assertFalse(gate.mustCancel(false, 1_000, 30_000));
        assertTrue(gate.mustCancel(false, 31_000, 30_000));
    }

    @Test
    void noGraceCancelsAtOnce() {
        MinimumGate gate = new MinimumGate();
        assertTrue(gate.mustCancel(false, 1_000, 0));
    }

    @Test
    void resetForgetsTheDip() {
        MinimumGate gate = new MinimumGate();
        gate.mustCancel(false, 1_000, 30_000);
        gate.reset();
        assertFalse(gate.mustCancel(false, 40_000, 30_000));
    }
}
