package io.github.heatwaveqc.tyr.progression;

import io.github.heatwaveqc.tyr.progression.foundation.RootsResourceMath;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RootsResourceMathTest {
    @Test void discountKeepsNativeEfficiencyAndFractionalTerra(){
        assertEquals(7f,RootsResourceMath.quote(20,.30)/2);
        assertEquals(.5f,RootsResourceMath.quote(20,.90)/4);
        assertEquals(.25f,RootsResourceMath.quote(20,1.20)/4);
        assertEquals(0f,RootsResourceMath.quote(0,.95));
        assertEquals(10f,RootsResourceMath.quote(10,0));
    }
    @Test void staffPotencyAddsToZeroAndPreservesPowderAndArmor(){
        assertEquals(.2,RootsResourceMath.potency(0,.2,false));
        assertEquals(9,RootsResourceMath.potency(5,4,false));
        assertEquals(4,RootsResourceMath.potency(5,0,true));
        assertEquals(4,RootsResourceMath.potency(3,2,true));
    }
    @Test void nativePulseAndRankFiveDoNotMintOnPurchase(){
        assertEquals(new RootsResourceMath.Plan(40,21,false),RootsResourceMath.regen(40,20,21,0,0,0));
        assertEquals(new RootsResourceMath.Plan(80,22,true),RootsResourceMath.regen(40,20,21,0,1,1));
        assertEquals(new RootsResourceMath.Plan(80,24,true),RootsResourceMath.regen(80,22,23,80,1,1));
        assertEquals(new RootsResourceMath.Plan(48,21.2f,true),RootsResourceMath.regen(40,20,21,0,.2,.2));
    }
    @Test void stackedRanksClampAndRespecRestoresNative(){
        assertEquals(new RootsResourceMath.Plan(120,120,true),RootsResourceMath.regen(120,119,120,120,2,2));
        assertEquals(new RootsResourceMath.Plan(40,40,false),RootsResourceMath.regen(80,70,71,80,0,0));
        assertEquals(new RootsResourceMath.Plan(40,40,false),RootsResourceMath.regen(40,40,41,0,0,0));
    }
    @Test void largeCapacityEveryRankStackedAndRemoved(){
        for(int rank=0;rank<=10;rank++){
            float max=40*(1+rank);
            assertEquals(new RootsResourceMath.Plan(max,21,rank>0),
                RootsResourceMath.regen(40,20,21,0,rank,0));
            assertEquals(new RootsResourceMath.Plan(max,21,rank>0),
                RootsResourceMath.regen(max,20,21,max,rank,0));
            assertTrue(RootsResourceMath.validSnapshot(21,max));
        }
        assertEquals(new RootsResourceMath.Plan(480,21,true),RootsResourceMath.regen(40,20,21,0,11,0));
        assertEquals(new RootsResourceMath.Plan(520,30,true),RootsResourceMath.regen(40,20,21,0,100,100));
        assertEquals(new RootsResourceMath.Plan(40,40,false),RootsResourceMath.regen(440,420,421,440,0,0));
        assertEquals(new RootsResourceMath.Plan(440,440,true),RootsResourceMath.regen(440,439,440,440,10,2));
        assertFalse(RootsResourceMath.validSnapshot(21,521));
        assertFalse(RootsResourceMath.validSnapshot(441,440));
        assertFalse(RootsResourceMath.validSnapshot(Float.NaN,440));
        assertFalse(RootsResourceMath.validSnapshot(1,Float.POSITIVE_INFINITY));
        assertNull(RootsResourceMath.regen(440,20,21,0,10,0));
    }
    @Test void lichRecoveryStacksWithExistingRanksWithoutIncreasingPulseFrequency(){
        for(int rank=0;rank<=5;rank++){
            var plan=RootsResourceMath.regen(40,20,21,0,1+rank*.4,1+rank*.4);
            assertEquals(40*(2+rank*.4),plan.maximum(),1e-5);
            assertEquals(22+rank*.4,plan.current(),1e-5);
        }
        assertEquals(new RootsResourceMath.Plan(200,25,true),RootsResourceMath.regen(40,20,21,0,4,4));
    }
    @Test void archlichRecoverySupportsEveryRankAndExistingNativePulse(){
        for(int rank=0;rank<=10;rank++){
            var plan=RootsResourceMath.regen(40,20,21,0,8,3+rank*.5);
            assertEquals(360,plan.maximum(),1e-5);
            assertEquals(24+rank*.5,plan.current(),1e-5);
        }
        assertEquals(30f,RootsResourceMath.regen(40,20,21,0,8,99).current());
        assertEquals(359f,RootsResourceMath.regen(360,359,359,360,8,9).current());
        assertEquals(360f,RootsResourceMath.regen(360,359,360,360,8,9).current());
        assertEquals(1000d,io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath.increase(
            100,9,io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath.LARGE_PERSONAL_RECOVERY_LIMIT));
    }
    @Test void foreignCapAndNegativeOrInvalidInputsFailClosed(){
        assertNull(RootsResourceMath.regen(60,20,21,0,1,1));
        assertNull(RootsResourceMath.regen(80,20,19,80,1,1));
        assertNull(RootsResourceMath.regen(40,Float.NaN,21,0,1,1));
    }
}
