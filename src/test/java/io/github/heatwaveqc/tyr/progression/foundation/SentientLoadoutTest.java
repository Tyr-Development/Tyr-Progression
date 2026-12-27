package io.github.heatwaveqc.tyr.progression.foundation;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SentientLoadoutTest {
    @Test void activeLevelsPayActualCapacityAndRejectMalformedCosts() {
        assertTrue(SentientLoadout.fits(700,List.of(200,175,125,200)));
        assertFalse(SentientLoadout.fits(699,List.of(200,175,125,200)));
        assertFalse(SentientLoadout.fits(700,List.of(-1,200)));
        assertFalse(SentientLoadout.fits(Integer.MAX_VALUE,List.of(Integer.MAX_VALUE,1)));
        assertFalse(SentientLoadout.TOMES.contains("curios_socket"));
        assertFalse(SentientLoadout.TOMES.contains("unbounded_flight"));
    }

    @Test void aspectDeltasExcludeSwordStatsAndScaleOnlyTheAdditionalEffect() {
        assertEquals(0.0,SentientLoadout.damage(5,1));
        assertEquals(0.0,SentientLoadout.attackSpeed(-2.4));
        assertTrue(SentientLoadout.attackSpeed(-3)<0);
        assertTrue(Math.abs(4.8-SentientLoadout.damage(11,1))<1e-6);
        assertEquals(36f,SentientLoadout.scaled(100,20));
        assertEquals(220f,SentientLoadout.scaled(100,250));
        assertEquals(100f,SentientLoadout.scaled(100,Float.NaN));
    }
}
