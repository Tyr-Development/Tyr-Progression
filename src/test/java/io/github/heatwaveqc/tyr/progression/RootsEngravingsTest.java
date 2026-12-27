package io.github.heatwaveqc.tyr.progression;

import io.github.heatwaveqc.tyr.progression.foundation.RootsEngravings;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RootsEngravingsTest {
    @Test void sacrificesLearnPeaksAndAllowAnyFourPaidLevels() {
        var first=RootsEngravings.read("2200");
        var second=RootsEngravings.read("0031");
        var known=first.learn(second);
        assertEquals("2231",known.encode());
        assertEquals(known,known.learn(second));
        assertTrue(known.permits(RootsEngravings.read("1111")));
        assertFalse(known.permits(RootsEngravings.read("1121")));
        assertFalse(known.permits(RootsEngravings.read("0002")));
        assertFalse(first.fits(1)); // Forceful consumes a physical bark slot, but has no native action.
        assertEquals(known,known.learn(RootsEngravings.read("4444")));
        assertEquals(RootsEngravings.NONE,RootsEngravings.read("5000"));
        assertEquals(RootsEngravings.NONE,RootsEngravings.read("00//"));
    }
    @Test void benchmarkTracksTheFourNativeActionsSeparately() {
        var active=RootsEngravings.read("1111");
        assertEquals(.8,active.attack(false),1e-6);
        assertEquals(2,active.attack(true),1e-6);
        assertEquals(.4,active.drown(),1e-6);
        assertEquals(.1,active.dodge(),1e-6);
    }
}
