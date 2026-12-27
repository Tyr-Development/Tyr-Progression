package io.github.heatwaveqc.tyr.progression.foundation;

import static io.github.heatwaveqc.tyr.progression.foundation.WitcheryGear.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class WitcheryGearTest {
    @Test void eachCauldronInfusionPaysOnlyItsOwnPrice() {
        for (var entry:RINGS.entrySet()) {
            assertTrue(accepts(entry.getKey(),RING,entry.getValue()));
            assertFalse(accepts(entry.getKey(),BARK,entry.getValue()));
            assertFalse(accepts(entry.getKey(),RING,""));
            for (String other:RINGS.values()) if (!other.equals(entry.getValue()))
                assertFalse(accepts(entry.getKey(),RING,other));
        }
    }

    @Test void nativeBarkRetainsItsOwnChargeAndCounterBetweenTransitions() {
        assertEquals(Bark.EQUIP,transition(true,false,false,0));
        assertEquals(Bark.NONE,transition(true,true,false,10));
        assertEquals(Bark.EQUIP,transition(true,true,false,0));
        assertEquals(Bark.REMOVE,transition(false,true,false,10));
        assertEquals(Bark.YIELD,transition(false,true,true,10));
        assertEquals(Bark.NONE,transition(false,false,true,10));
    }

    @Test void vetoedAndCanceledClaimsNeverFallBackToDirectRemovalOrDrops() {
        int[] emitted={0},removed={0},requested={0};
        drops(true,()->emitted[0]++);
        assertFalse(remove(true,()->false,()->++requested[0]>0,()->++removed[0]>0));
        assertEquals(0,requested[0]);
        assertFalse(remove(true,()->true,()->++requested[0]<0,()->++removed[0]>0));
        assertEquals(1,requested[0]);
        assertEquals(0,emitted[0]);
        assertEquals(0,removed[0]);
    }

    @Test void onlyTheChosenBreakPipelineMayEmitLoot() {
        for (boolean intrinsic:new boolean[]{true,false}) {
            int[] emits={0},vanilla={0},direct={0};
            drops(intrinsic,()->emits[0]++);
            assertTrue(remove(intrinsic,()->true,()->{vanilla[0]++;emits[0]++;return true;},()->++direct[0]>0));
            assertEquals(1,emits[0]);
            assertEquals(intrinsic?1:0,vanilla[0]);
            assertEquals(intrinsic?0:1,direct[0]);
        }
    }
}
