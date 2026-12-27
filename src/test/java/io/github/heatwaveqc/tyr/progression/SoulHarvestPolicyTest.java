package io.github.heatwaveqc.tyr.progression;
import io.github.heatwaveqc.tyr.progression.foundation.SoulHarvestPolicy;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SoulHarvestPolicyTest {
    @Test void onlyTheAuditedArthanaCanSupplyDustOnAToggledFistKill(){
        assertTrue(SoulHarvestPolicy.arthanaSupported("0.5.42"));
        assertTrue(SoulHarvestPolicy.arthanaSupported("0.5.42+mc1.21.1"));
        assertFalse(SoulHarvestPolicy.arthanaSupported("0.5.39"));
        assertFalse(SoulHarvestPolicy.arthanaSupported(null));
        String base="""
            {"schema":1,"rank_xp":[0,10],"skills":[{"id":"test:arthana","activation":{"mode":"toggle"},
            "effects":[{"type":"arthana_soul_harvest","per_rank":1,"params":{"attack_mode":"fist"}}]}]}
            """;
        java.util.function.Consumer<String> parse=raw->TestPaths.read("test:harvest",
            com.google.gson.JsonParser.parseString(raw).getAsJsonObject());
        assertDoesNotThrow(()->parse.accept(base));
        assertThrows(IllegalArgumentException.class,()->parse.accept(base.replace("\"activation\":{\"mode\":\"toggle\"},","")));
        assertThrows(IllegalArgumentException.class,()->parse.accept(base.replace("\"fist\"","\"spell\",\"spells\":\"goety:killing_focus\"")));
    }
    @Test void combatDeliveryCountsOnlyOutstandingUnits(){
        assertEquals("",SoulHarvestPolicy.combatSignal("malum:umbral_spirit"));
        assertEquals("",SoulHarvestPolicy.combatSignal("other:aerial_spirit"));
        assertEquals("tyr_progression:combat_spirit/aerial",SoulHarvestPolicy.combatSignal("malum:aerial_spirit"));
        assertEquals(0,SoulHarvestPolicy.transferred(0,5,0));
        assertEquals(0,SoulHarvestPolicy.transferred(5,5,5));
        int partial=SoulHarvestPolicy.transferred(5,5,3);
        assertEquals(2,partial);
        assertEquals(0,SoulHarvestPolicy.transferred(5-partial,5,3));
        assertEquals(3,SoulHarvestPolicy.transferred(5-partial,3,0));
        assertEquals(2,SoulHarvestPolicy.transferred(2,16,0));
        for(int total=1;total<=64;total++)for(int marked=0;marked<=total;marked++)
            for(int left=0;left<=total;left++){
                int moved=SoulHarvestPolicy.transferred(marked,total,left);
                assertTrue(moved>=0&&moved<=total-left);
                assertEquals(marked,moved+SoulHarvestPolicy.transferred(marked-moved,left,0));
            }
    }
    @Test void lichInventoryProofStillRequiresAllNineAtFiveEach(){
        var counts=new HashMap<String,Integer>();
        assertEquals(9,SoulHarvestPolicy.SPIRITS.size());
        SoulHarvestPolicy.SPIRITS.forEach(id->counts.put(id,5));
        assertTrue(SoulHarvestPolicy.collection(counts));
        counts.put("malum:umbral_spirit",4);assertFalse(SoulHarvestPolicy.collection(counts));
        counts.remove("malum:umbral_spirit");assertFalse(SoulHarvestPolicy.collection(counts));
    }
    @Test void exactFistAndSpellModesNeverBorrowEachOther(){
        var fist=Map.of("attack_mode","fist");
        var spells=Map.of("attack_mode","spell","spells","goety:killing_focus,goety:leeching_focus");
        assertTrue(SoulHarvestPolicy.matches(fist,true,null));
        assertFalse(SoulHarvestPolicy.matches(fist,false,"goety:killing_focus"));
        assertTrue(SoulHarvestPolicy.matches(spells,false,"goety:leeching_focus"));
        assertFalse(SoulHarvestPolicy.matches(spells,true,null));
        assertFalse(SoulHarvestPolicy.matches(spells,false,"goety:zombie_focus"));
        assertNull(SoulHarvestPolicy.nativeSpell("unknown.Spell"));
        assertEquals("goety:killing_focus",SoulHarvestPolicy.nativeSpell("com.Polarice3.Goety.common.magic.spells.necromancy.KillingSpell"));
        assertNull(SoulHarvestPolicy.nativeSpell("com.Polarice3.Goety.common.magic.spells.necromancy.KillingSpellExtension"));
    }
    @Test void rankedServantRollsAreIndependentAndBounded(){
        for(int rank=1;rank<=5;rank++){
            double chance=rank*.1;
            assertTrue(SoulHarvestPolicy.servantRoll(chance,Math.nextDown(chance)));
            assertFalse(SoulHarvestPolicy.servantRoll(chance,chance));
        }
        // One provider succeeding cannot decide the other provider's independent draw.
        assertTrue(SoulHarvestPolicy.servantRoll(.5,.2));
        assertFalse(SoulHarvestPolicy.servantRoll(.5,.8));
        assertTrue(SoulHarvestPolicy.servantRoll(.5,.3));
        assertFalse(SoulHarvestPolicy.servantRoll(0,0));
        assertFalse(SoulHarvestPolicy.servantRoll(99,.5));
        assertFalse(SoulHarvestPolicy.servantRoll(Double.NaN,0));
        assertFalse(SoulHarvestPolicy.servantRoll(.5,-.01));
    }
    @Test void servantSchemaIsRankedAutomaticAndRejectsPlayerAttackFilters(){
        String base="""
            {"schema":1,"rank_xp":[0,10],"skills":[{"id":"test:harvest","base_cost":1,"max_rank":5,
              "effects":[{"type":"lich_servant_soul_harvest","per_rank":0.1,"target":"*"}]}]}
            """;
        java.util.function.Consumer<String> parse=raw->TestPaths.read("test:harvest",
            com.google.gson.JsonParser.parseString(raw).getAsJsonObject());
        assertDoesNotThrow(()->parse.accept(base));
        assertThrows(IllegalArgumentException.class,()->parse.accept(base.replace("0.1","0.6")));
        assertThrows(IllegalArgumentException.class,()->parse.accept(base.replace("0.1","0")));
        assertThrows(IllegalArgumentException.class,()->parse.accept(base.replace("\"effects\":[","\"activation\":{\"mode\":\"toggle\"},\"effects\":[")));
        assertThrows(IllegalArgumentException.class,()->parse.accept(base.replace("\"target\":\"*\"","\"params\":{\"attack_mode\":\"fist\"}")));
    }
    @Test void schemaRequiresExplicitAttackAndOwnedToggle(){
        String base="""
            {"schema":1,"rank_xp":[0,10],"milestones":[{"id":"test:deed","criteria":[{"event":"external","target":"test:done","count":1}]}],
             "skills":[{"id":"test:harvest","base_cost":0,"max_rank":1,"auto_achievements":["test:deed"],
               "effects":[{"type":"malum_soul_harvest","per_rank":1,"params":{"attack_mode":"fist"}}]}]}
            """;
        java.util.function.Consumer<String> parse=raw->TestPaths.read("test:harvest",
            com.google.gson.JsonParser.parseString(raw).getAsJsonObject());
        assertDoesNotThrow(()->parse.accept(base));
        assertThrows(IllegalArgumentException.class,()->parse.accept(base.replace("malum_soul_harvest","eidolon_soul_harvest")));
        String toggle=base.replace("malum_soul_harvest","eidolon_soul_harvest").replace("\"effects\":[","\"activation\":{\"mode\":\"toggle\"},\"effects\":[");
        assertDoesNotThrow(()->parse.accept(toggle));
        assertThrows(IllegalArgumentException.class,()->parse.accept(base.replace("\"fist\"","\"spell\"")));
        assertThrows(IllegalArgumentException.class,()->parse.accept(base.replace("\"fist\"","\"spell\",\"spells\":\"goety:zombie_focus\"")));
    }
}
