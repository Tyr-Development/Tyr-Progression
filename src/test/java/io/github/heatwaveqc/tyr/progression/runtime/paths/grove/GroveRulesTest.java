package io.github.heatwaveqc.tyr.progression.runtime.paths.grove;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** Conservation and order-sensitive balance checks for environmental and paid gifts. */
class GroveRulesTest {
    @Test void applyBroadLeavesAfterCombiningSources() {
        assertEquals(0,Dryad.points(false,false,false,false,5));
        assertEquals(1,Dryad.points(false,true,false,false,0));
        assertEquals(7,Dryad.points(true,false,true,true,0));
        assertEquals(4,Dryad.points(true,true,false,false,0));
        assertEquals(8,Dryad.points(true,true,true,true,0));
        assertEquals(16,Dryad.points(true,true,true,true,5));
        assertEquals(10,Dryad.points(true,true,true,false,5));
    }

    @Test void creditOnlyTheObservedRepairAndStopAtTheDurabilityThreshold() {
        assertEquals(0,Absorption.credit(0,0,0,100));
        assertEquals(2,Absorption.credit(0,2,0,100));
        assertEquals(8,Absorption.credit(2,20,14,100));
        assertEquals(8,Absorption.credit(8,14,15,100));
        assertEquals(100,Absorption.credit(99,20,14,100));
    }

    @Test void sageDurationSlowsTheNativeTimerWithoutCreatingFuel() {
        for (int rank=0;rank<=5;rank++) {
            int nativeTicks=0, remainder=0;
            for (int tick=0;tick<100+40*rank;tick++) {
                remainder+=5;
                if (remainder>=GroveSage.denominator(rank)) {
                    nativeTicks++;
                    remainder-=GroveSage.denominator(rank);
                }
            }
            assertEquals(100,nativeTicks);
            assertEquals(0,remainder);
        }
    }

    @Test void paidFuelIsIndependentOfPassiveBurn() {
        assertEquals(3600,Hearth.maxFuel(0));
        assertEquals(7200,Hearth.maxFuel(5));
        assertEquals(599,Hearth.burn(600,0));
        assertEquals(600-1.0/3,Hearth.burn(600,5),1e-10);
        assertEquals(0,Hearth.burn(.1,5));
        assertEquals(30,Hearth.cost(0));
        assertEquals(15,Hearth.cost(5));
    }

    @Test void replacingOneSaplingReplacesItsOwnerAndOnlyOneGrowthCanClaimIt() {
        var sites = new GroveRecords(new CompoundTag());
        var site = new BlockPos(7,63,35);
        var second = UUID.randomUUID();
        sites.plant(site,UUID.randomUUID(),"minecraft:oak_sapling",false);
        sites.plant(site,second,"minecraft:birch_sapling",true);
        var record = sites.remove(site);
        assertEquals(second,record.getUUID("owner"));
        assertEquals("minecraft:birch_sapling",record.getString("plant"));
        assertTrue(record.getBoolean("enrolled"));
        assertTrue(sites.remove(site).isEmpty());
        sites.build(site);
        assertTrue(sites.built(site));
        sites.remove(site);
        assertFalse(sites.built(site));
    }

    @Test void anUnloadedFireRemembersExactlyOneVerifiedOwnerAndExtinguishingRevokesIt() {
        var sites = new GroveRecords(new CompoundTag());
        var site = new BlockPos(-50,21,9);
        var owner = UUID.randomUUID();
        sites.storeFire(site,owner);
        var saved = sites.save(new CompoundTag(),null);
        var restored = new GroveRecords(saved.getCompound("sites"));
        assertTrue(restored.owned(site,owner));
        assertFalse(restored.owned(site,UUID.randomUUID()));
        assertFalse(restored.owned(site.above(),owner));
        restored.storeFire(site,null);
        assertFalse(restored.owned(site,owner));
        assertTrue(sites.owned(site,owner));
    }
}
