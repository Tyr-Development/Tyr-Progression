package io.github.heatwaveqc.tyr.progression.runtime;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CarriedMagicTest {
    @Test void continuousCostsKeepTheirNativeUnits(){
        assertEquals(.25,CarriedMagic.price(.25,0));
        assertEquals(.235,CarriedMagic.price(.25,.06),1e-10);
        assertEquals(.175,CarriedMagic.price(.25,.30),1e-10);
        assertEquals(5,CarriedMagic.price(100,1.1),1e-10);
        assertEquals(100,CarriedMagic.price(100,Double.NaN));
        assertEquals(0,CarriedMagic.price(0,.3));
    }
    @Test void positiveWindupNeverBecomesInstantOrSlowsDown(){
        assertEquals(1,CarriedMagic.duration(1,0));
        assertEquals(.5,CarriedMagic.duration(1,.5));
        assertEquals(.05,CarriedMagic.duration(.25,.95),1e-10);
        assertEquals(.01,CarriedMagic.duration(.01,.95),1e-10);
        assertEquals(0,CarriedMagic.duration(0,.95));
    }
}
