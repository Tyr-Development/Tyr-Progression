package io.github.heatwaveqc.tyr.progression.runtime.paths.forge;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ForgeRulesTest {
    @Test void previewOrFailedTransferIsNotAReforge() {
        assertFalse(ForgeRules.settled(false,3,3,42,42));
        assertFalse(ForgeRules.settled(true,3,3,42,43));
        assertFalse(ForgeRules.settled(true,3,1,42,42));
        assertFalse(ForgeRules.settled(false,3,1,42,43));
        assertTrue(ForgeRules.settled(true,3,1,42,43));
    }
    @Test void onlyGroundedBottomBedrockProtects() {
        assertTrue(ForgeRules.bottom(-64,-64,true,true));
        assertTrue(ForgeRules.bottom(-60,-64,true,true));
        assertFalse(ForgeRules.bottom(-59,-64,true,true));
        assertFalse(ForgeRules.bottom(-65,-64,true,true));
        assertFalse(ForgeRules.bottom(-64,-64,false,true));
        assertFalse(ForgeRules.bottom(-64,-64,true,false));
        assertFalse(ForgeRules.bottom(127,0,true,true));
    }

    @Test void depthScalesAcrossDimensionsAndCapsBelowBedrock() {
        assertEquals(0f,ForgeRules.resistance(90,64,-64,10));
        assertEquals(0f,ForgeRules.resistance(64,64,-64,10));
        assertEquals(.125f,ForgeRules.resistance(32,64,-64,10));
        assertEquals(.25f,ForgeRules.resistance(0,64,-64,10));
        assertEquals(.5f,ForgeRules.resistance(-32,64,-64,10));
        assertEquals(.5f,ForgeRules.resistance(-64,64,-64,11));
        assertEquals(.25f,ForgeRules.resistance(8,32,0,5));
        assertEquals(0f,ForgeRules.resistance(-1,0,0,10));
        assertEquals(1200,ForgeRules.beardCooldown(1));
        assertEquals(300,ForgeRules.beardCooldown(10));
    }

    @Test void mendingConsumesOnlyEnoughOfTheRemainingAward() {
        assertEquals(200,ForgeRules.FIT_TICKS);
        assertEquals(0,ForgeRules.spareXp(0,20,10));
        assertEquals(0,ForgeRules.spareXp(-7,5,10));
        assertEquals(0,ForgeRules.spareXp(8,0,10));
        assertEquals(5,ForgeRules.spareXp(8,5,0));
        assertEquals(3,ForgeRules.spareXp(8,7,10));
        assertEquals(2,ForgeRules.spareXp(2,7,10));
        assertEquals(1,ForgeRules.spareXp(8,.5f,10));
        assertEquals(1f,ForgeRules.hpPerXp(0));
        assertEquals(3f,ForgeRules.hpPerXp(10));
    }

    @Test void smithNeverRaisesTheNativeCostOrOverlevelsAResult() {
        for (int rank=0;rank<=10;rank++) {
            for (int levels:new int[]{0,1,5,39,40,Integer.MAX_VALUE}) {
                int result=ForgeRules.anvilCost(levels,rank);
                assertTrue(result<=levels && (levels==0 || result>0));
            }
        }
        assertEquals(6,ForgeRules.anvilCost(10,10));
        assertEquals(10,ForgeRules.anvilCost(10,0));
        assertEquals(1,ForgeRules.enchantmentLevel(1,0,3));
        assertEquals(2,ForgeRules.enchantmentLevel(4,0,3));
        assertEquals(3,ForgeRules.enchantmentLevel(7,0,3));
        assertEquals(3,ForgeRules.enchantmentLevel(10,2,3));
        assertEquals(5,ForgeRules.enchantmentLevel(10,2,5));
        assertEquals(1,ForgeRules.enchantmentLevel(10,2,1));
    }
}
