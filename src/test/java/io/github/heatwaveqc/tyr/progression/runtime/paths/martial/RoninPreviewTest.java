package io.github.heatwaveqc.tyr.progression.runtime.paths.martial;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RoninPreviewTest {
    @Test void onlyAnActiveAttemptSuggestsTheNextDrink() {
        assertTrue(Ronin.trialStatus(false, false, 8, true).startsWith("0/10"));
        assertTrue(Ronin.trialStatus(false, true, 0, false).contains("first bounty"));
        assertTrue(Ronin.trialStatus(false, true, 4, false).startsWith("4/10. Drink before"));
        assertTrue(Ronin.trialStatus(false, true, 4, true).contains("Drink recorded"));
        assertTrue(Ronin.trialStatus(true, false, 10, false).contains("revisit"));
    }
}
