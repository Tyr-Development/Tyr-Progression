package io.github.heatwaveqc.tyr.progression;
import io.github.heatwaveqc.tyr.progression.foundation.NativeTimingMath;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class NativeTimingMathTest {
    @Test void ironPinsAndRootsFirstLegalRelease(){
        assertTrue(NativeTimingMath.supportedIron("1.21.1-3.16.3"));
        assertTrue(NativeTimingMath.supportedIron("1.21.1-3.16.4"));
        assertFalse(NativeTimingMath.supportedIron("1.21.1-3.16.5"));
        assertEquals(13,1+NativeTimingMath.strictThreshold(12,0));
        assertEquals(7,1+NativeTimingMath.strictThreshold(12,.5));
        assertEquals(1,1+NativeTimingMath.strictThreshold(12,.95));
    }
    @Test void strictTomeThresholdUsesFirstLegalTick(){
        assertEquals(15,NativeTimingMath.strictThreshold(15,0));
        assertEquals(7,NativeTimingMath.strictThreshold(15,.5));
        assertEquals(0,NativeTimingMath.strictThreshold(15,1));
        assertEquals(-1,NativeTimingMath.strictThreshold(-1,.5));
        assertEquals(0,NativeTimingMath.strictThreshold(0,.5));
    }
    @Test void ironWindupAndCooldownPreserveInstantAndChannelSemantics(){
        for(int rank=0;rank<=5;rank++){
            double rate=(15*rank)/100.0;
            assertEquals(100-15*rank,NativeTimingMath.ironWindup(100,"LONG",rate));
            assertEquals(100-15*rank,NativeTimingMath.cooldown(100,rate));
            assertEquals(100,NativeTimingMath.ironWindup(100,"CONTINUOUS",rate));
            assertEquals(100,NativeTimingMath.ironWindup(100,"INSTANT",rate));
            assertEquals(100,NativeTimingMath.ironWindup(100,null,rate));
        }
        assertEquals(1,NativeTimingMath.ironWindup(1,"LONG",.75));
        assertEquals(0,NativeTimingMath.ironWindup(0,"LONG",.75));
        assertEquals(1,NativeTimingMath.cooldown(1,.75));
        assertEquals(0,NativeTimingMath.cooldown(0,.75));
        assertEquals(13,NativeTimingMath.ironWindup(50,"LONG",.75));
    }
    @Test void finalNativeTimingPreservesNativeFloors(){
        assertEquals(10,NativeTimingMath.cooldown(40,.75));
        assertEquals(1,NativeTimingMath.cooldown(1,.75));
        assertEquals(0,NativeTimingMath.cooldown(0,.75));
        assertEquals(40,NativeTimingMath.cooldown(40,0));
        assertEquals(2,NativeTimingMath.cooldown(40,1));
    }
    @Test void scriptorPreservesOneActualTickEvenWithNativeSilverTongue(){
        assertEquals(50,NativeTimingMath.scriptorCost(100,1,.5));
        assertEquals(10,NativeTimingMath.scriptorCost(10,2,.5));
        assertEquals(15,NativeTimingMath.scriptorCost(21,3,.5));
        assertEquals(4,NativeTimingMath.scriptorCost(4,1,.5));
        assertEquals(0,NativeTimingMath.scriptorCost(0,1,.5));
        assertEquals(-10,NativeTimingMath.scriptorCost(-10,1,.5));
        assertEquals(100,NativeTimingMath.scriptorCost(100,2,0));
        assertEquals(100,NativeTimingMath.scriptorCost(100,0,.5));
    }
    @Test void goetyReleaseDiscountRunsAfterNativePartialCooldown(){
        assertEquals(8,NativeTimingMath.cooldown(30,.75));
        assertEquals(1,NativeTimingMath.cooldown(1,.75));
        assertEquals(0,NativeTimingMath.cooldown(0,.75));
    }
    @Test void goetyQuotePreservesPositivePostArmorDebitAndNativeFree(){
        assertEquals(40,io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath.goetySettlementQuote(100,.60,.5f));
        assertEquals(2,io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath.goetySettlementQuote(2,.60,.5f));
        assertEquals(4,io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath.goetySettlementQuote(5,.60,.25f));
        assertEquals(1,io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath.goetySettlementQuote(1,.60,.5f));
        assertEquals(0,io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath.goetySettlementQuote(0,.60,.5f));
        assertEquals(100,io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath.goetySettlementQuote(100,.60,Float.NaN));
        assertEquals(100,io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath.goetySettlementQuote(100,0,.5f));
    }
    @Test void confluxPersistentCooldownKeepsLongPrecisionAndNativeFloors(){
        assertEquals(25L,NativeTimingMath.cooldown(100L,.75));
        assertEquals(1L,NativeTimingMath.cooldown(1L,.75));
        assertEquals(0L,NativeTimingMath.cooldown(0L,.75));
        assertEquals(Long.MAX_VALUE,NativeTimingMath.cooldown(Long.MAX_VALUE,0));
        assertEquals(2305843009213693952L,NativeTimingMath.cooldown(Long.MAX_VALUE,.75));
    }
    @Test void goetyChargingPreparationIsExactAndNeverScalesChannelLifetime(){
        String leech="com.Polarice3.Goety.common.magic.spells.necromancy.LeechingSpell";
        assertTrue(NativeTimingMath.goetyChargeSupported(leech));
        for(int rank=0;rank<=5;rank++)
            assertEquals(NativeTimingMath.cooldown(100,rank*.15),NativeTimingMath.goetyChargePreparation(100,leech,rank*.15));
        assertEquals(25,NativeTimingMath.goetyChargePreparation(100,leech,.75));
        assertEquals(1,NativeTimingMath.goetyChargePreparation(1,leech,.75));
        assertEquals(0,NativeTimingMath.goetyChargePreparation(0,leech,.75));
        assertEquals(72000,NativeTimingMath.goetyChargePreparation(72000,"unknown.Channel",.75));
        assertEquals(100,NativeTimingMath.goetyChargePreparation(100,leech+"Extension",.75));
        assertEquals(100,NativeTimingMath.goetyChargePreparation(100,null,.75));
    }
}
