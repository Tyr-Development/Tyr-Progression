package io.github.heatwaveqc.tyr.progression.runtime.paths.domestic;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

/** Approved household transfer example, rank endpoints, and discovery boundaries. */
class DomesticRulesTest {
    @Test void aMapLeadIsNotAVisitAndOnlyTheFirstVisitCanPay(){
        var first=new net.minecraft.nbt.CompoundTag();
        var second=new net.minecraft.nbt.CompoundTag();
        String type="minecraft:overworld/minecraft:village_plains";
        String key=DomesticRules.instanceKey(type,42),legacy=DomesticRules.siteKey(type,100);
        assertFalse(DomesticRules.known(first,key,legacy));
        assertTrue(DomesticRules.mark(first,key,legacy,false));
        assertFalse(DomesticRules.visited(first).contains(key));
        var restored=first.copy();
        assertTrue(DomesticRules.known(restored,key,legacy));
        assertFalse(DomesticRules.mark(restored,key,legacy,false));
        assertFalse(DomesticRules.known(restored,DomesticRules.instanceKey(type,43),legacy));
        assertFalse(DomesticRules.known(second,key,legacy));
        assertTrue(DomesticRules.mark(restored,key,legacy,true));
        assertFalse(DomesticRules.mark(restored.copy(),key,legacy,true));
        assertFalse(DomesticRules.mark(restored,key,legacy,false));
        DomesticRules.visited(second).putBoolean(legacy,true);
        assertFalse(DomesticRules.mark(second,key,legacy,false));
        assertFalse(DomesticRules.mark(second,key,legacy,true));
        assertTrue(DomesticRules.visited(second).contains(key));
    }

    @Test void fieldNotesHaveBoundedRankScalingAndReadableFallbackNames(){
        assertEquals(512,DomesticRules.range(512,128,0));
        assertEquals(1152,DomesticRules.range(512,128,5));
        assertEquals(512,DomesticRules.range(256,64,4));
        assertEquals(2048,DomesticRules.range(Integer.MAX_VALUE,Integer.MAX_VALUE,5));
        assertEquals("Ancient City",DomesticRules.readable("ancient_city"));
        assertEquals("Deep Ocean Monument",DomesticRules.readable("deep/ocean-monument"));
    }

    @Test void onlyTheAuthorsOriginalThesisAndALocalBellQualify() {
        assertTrue(DomesticRules.thesis("Thesis","A","A",0));
        assertFalse(DomesticRules.thesis("Thesis","B","A",0));
        assertFalse(DomesticRules.thesis("Thesis","A","A",1));
        assertFalse(DomesticRules.thesis("Thesis ","A","A",0));
        assertTrue(DomesticRules.nearbyBell(64));
        assertFalse(DomesticRules.nearbyBell(65));
    }

    @Test void comparisonsNeedMarginaliaThreeAndANewProviderWithoutArchaeology() {
        String prefix="tyr_progression:scholar/";
        var student=io.github.heatwaveqc.tyr.progression.state.Track.empty().joinedAtRankOne(0);
        var notes=student.withSkill(prefix+"marginalia",3,0);
        var scholar=notes.withSkill(prefix+"expanded_catalogue",1,0);
        var deeds=java.util.List.of("one","two","three","four","five");
        assertEquals(0,DomesticRules.comparison(student,false,deeds));
        assertEquals(0,DomesticRules.comparison(student.withSkill(prefix+"marginalia",2,0),false,deeds));
        assertEquals(1,DomesticRules.comparison(notes,false,deeds));
        assertEquals(0,DomesticRules.comparison(scholar,false,java.util.List.of()));
        var track=notes;
        for (int i=0;i<5;i++) {
            assertEquals(0,DomesticRules.comparison(track,true,deeds));
            assertEquals(i+1,DomesticRules.comparison(track,false,deeds));
            track=track.complete(deeds.get(i));
        }
        assertEquals(0,DomesticRules.comparison(track,false,deeds));
        var refunded=scholar.complete("three");
        assertEquals(1,DomesticRules.comparison(refunded,false,deeds));
        assertEquals(4,DomesticRules.comparison(refunded.complete("one").complete("two"),false,deeds));
    }

    @Test void visitedSitesOutlivePinsAndNeverExcludeAnotherVillageOrPlayer() {
        var state=new net.minecraft.nbt.CompoundTag();
        var pins=new net.minecraft.nbt.ListTag();
        var village=new net.minecraft.nbt.CompoundTag();
        String type="minecraft:overworld/minecraft:village_plains";
        village.putString("key",type);
        village.putLong("pos",19);
        pins.add(village);
        state.put("sites",pins);
        assertTrue(DomesticRules.visited(state).contains(DomesticRules.siteKey(type,19)));
        state.remove("sites");
        var reloaded=DomesticRules.visited(state.copy());
        assertTrue(reloaded.contains(DomesticRules.siteKey(type,19)));
        assertFalse(reloaded.contains(DomesticRules.siteKey(type,20)));
        assertFalse(reloaded.contains(DomesticRules.siteKey("mod:other/minecraft:village_plains",19)));
        assertFalse(DomesticRules.visited(new net.minecraft.nbt.CompoundTag()).contains(DomesticRules.siteKey(type,19)));
    }

    @Test void offlineDinersSettleOncePerDishAndDayAcrossReload() {
        var owner=java.util.UUID.randomUUID();
        var ledger=new Household(new net.minecraft.nbt.CompoundTag());
        ledger.remember(owner,"guest/soup/1");
        ledger.remember(owner,"guest/soup/1");
        ledger.remember(owner,"guest/soup/2");
        var loaded=new Household(ledger.save(new net.minecraft.nbt.CompoundTag(),null));
        assertTrue(loaded.take(java.util.UUID.randomUUID()).isEmpty());
        assertEquals(java.util.Set.of("guest/soup/1","guest/soup/2"),loaded.take(owner));
        assertTrue(loaded.take(owner).isEmpty());
    }

    @Test void rankThreeMealPreservesFractionAcrossFiveServings() {
        int carry=0,total=0;
        for (int i=0;i<5;i++) {
            long fifths=DomesticRules.nutritionFifths(8,3,carry);
            total+=(int)(fifths/5);
            carry=(int)(fifths%5);
        }
        assertEquals(64,total);
        assertEquals(0,carry);
        assertEquals(560,DomesticRules.duration(400,2));
        assertEquals(800,DomesticRules.duration(400,Math.max(5,3)));
        assertEquals(5,DomesticRules.saturation(2,5),1e-8);
        assertEquals(2,DomesticRules.saturation(2,0),1e-8);
    }

    @Test void bonusProgressStaysOnTheBlockUntilAWholeStroke() {
        int strokes=0,carry=0;
        for (int i=0;i<10;i++) {
            int next=DomesticRules.brushTenths(carry,3);
            strokes+=1+next/10;
            carry=next%10;
        }
        assertEquals(19,strokes);
        assertEquals(0,carry);
        assertEquals(15,DomesticRules.brushTenths(0,5));
        assertEquals(0,DomesticRules.brushTenths(0,0));
    }

    @Test void chanceAndWeightDoNotShareTheSameFormula() {
        assertEquals(.2,DomesticRules.treasureChance(.1,5),1e-8);
        assertEquals(1,DomesticRules.treasureChance(.8,5),1e-8);
        assertEquals(.125,DomesticRules.sherdChance(0),1e-8);
        assertEquals(.3,DomesticRules.sherdChance(5),1e-8);
    }

    @Test void nativeKnowledgeRequiresReviewedProvidersAndActualBookGates() {
        assertTrue(DomesticRules.supportedResearch("thaumaturge","1.1.1"));
        assertTrue(DomesticRules.supportedResearch("primalmagick","6.0.7"));
        assertFalse(DomesticRules.supportedResearch("thaumaturge","1.1.0"));
        assertFalse(DomesticRules.supportedResearch("unrelated","6.0.7"));
        assertFalse(DomesticRules.advancementTags("botania:main/gaia_guardian_kill").isEmpty());
        assertFalse(DomesticRules.advancementTags("witchery:werewolf_altar").isEmpty());
        assertTrue(DomesticRules.advancementTags("botania:challenge/gaia_guardian_hardmode").isEmpty());
        assertTrue(DomesticRules.advancementTags("enchanted:recipes/brewing").isEmpty());
    }

    @Test void onlyPositiveCompletedNativeKnowledgeCounts() {
        assertNull(DomesticRules.knowledge("OBSERVATION",0));
        assertNull(DomesticRules.knowledge("THEORY",-1));
        assertNull(DomesticRules.knowledge("UNRECOGNIZED",1));
        assertEquals("observation",DomesticRules.knowledge("OBSERVATION",2));
        assertEquals("theory",DomesticRules.knowledge("THEORY",1));
    }

    @Test void anUnrelatedDarknessTimerDoesNotProveSurvival() {
        assertFalse(DomesticRules.naturalExpiry(0,0));
        assertFalse(DomesticRules.naturalExpiry(560,661));
        assertTrue(DomesticRules.naturalExpiry(560,559));
        assertTrue(DomesticRules.naturalExpiry(560,560));
    }
}
