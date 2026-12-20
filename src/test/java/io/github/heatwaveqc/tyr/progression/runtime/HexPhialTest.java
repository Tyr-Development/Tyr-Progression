package io.github.heatwaveqc.tyr.progression.runtime;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The phial's own capacity and remaining charge qualify a transfer, with no artificial ceiling. */
class HexPhialTest {
    @Test void replacementMustBeStrictlyLargerEvenWhenEmptyOrPartiallyCharged() {
        assertTrue(HexPhial.accepts(0, 50_000, 0));
        assertTrue(HexPhial.accepts(50_000, 100_000, 5_001));
        assertFalse(HexPhial.accepts(100_000, 50_000, 50_000));
        assertFalse(HexPhial.accepts(100_000, 100_000, 100_000));
        assertTrue(HexPhial.accepts(Long.MAX_VALUE - 1, Long.MAX_VALUE, 0));
    }

    @Test void rejectUninitializedAndInvalidMedia() {
        assertFalse(HexPhial.accepts(0, 0, 0));
        assertFalse(HexPhial.accepts(0, 5_000, -1));
        assertFalse(HexPhial.accepts(0, 5_000, 5_001));
    }
}
