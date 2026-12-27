package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.data.PathJson;
import io.github.heatwaveqc.tyr.progression.runtime.LootBonusMath;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DragonLootCapabilityTest {
    private static void parse(String fx){
        PathJson.read("test:loot",JsonParser.parseString("{\"schema\":1,\"rank_xp\":[0],\"skills\":[{\"id\":\"test:ability\",\"effects\":["+fx+"]}]}").getAsJsonObject());
    }
    @Test void nativeClawFortuneIsScopedAndDoesNotRequireAnEmptyHeldStack(){
        String fx="""
            {"type":"virtual_fortune","target":"#c:ores","per_rank":1,
             "params":{"native_mining":"dragon_claw","max_total":10}}
            """;
        assertDoesNotThrow(()->parse(fx));
        assertThrows(IllegalArgumentException.class,()->parse(fx.replace("#c:ores","*")));
        assertThrows(IllegalArgumentException.class,()->parse(fx.replace("dragon_claw","unknown")));
        assertThrows(IllegalArgumentException.class,()->parse(fx.replace("\"per_rank\":1","\"per_rank\":1,\"empty_hand\":true")));
        assertThrows(IllegalArgumentException.class,()->parse(fx.replace("\"per_rank\":1","\"per_rank\":1,\"weapon\":\"minecraft:iron_pickaxe\"")));
    }
    @Test void universalLootingMustBeExplicit(){
        String fx="""
            {"type":"virtual_looting","target":"*","weapon":"*","per_rank":1,
             "params":{"all_living":true,"max_total":10}}
            """;
        assertDoesNotThrow(()->parse(fx));
        assertThrows(IllegalArgumentException.class,()->parse(fx.replace("true","false")));
        assertThrows(IllegalArgumentException.class,()->parse(fx.replace("\"weapon\":\"*\"","\"weapon\":\"minecraft:iron_sword\"")));
        assertThrows(IllegalArgumentException.class,()->parse(fx.replace("virtual_looting","virtual_fortune")));
        assertThrows(IllegalArgumentException.class,()->parse(fx.replace("\"target\":\"*\"","\"target\":\"minecraft:cow\"")));
    }
    @Test void heldMiningFortuneAndDirectMeleeLootingRequireScopedWeapons(){
        String fortune="""
            {"type":"virtual_fortune","target":"#c:ores","weapon":"#test:gold_tools","per_rank":3,
             "params":{"held_mining":true,"max_total":10}}
            """;
        String looting="""
            {"type":"virtual_looting","target":"#test:prey","weapon":"#test:gold_weapons","per_rank":3,
             "params":{"direct_melee":true,"max_total":10}}
            """;
        assertDoesNotThrow(()->parse(fortune));
        assertDoesNotThrow(()->parse(looting));
        assertThrows(IllegalArgumentException.class,()->parse(fortune.replace("virtual_fortune","virtual_looting")));
        assertThrows(IllegalArgumentException.class,()->parse(looting.replace("virtual_looting","virtual_fortune")));
        assertThrows(IllegalArgumentException.class,()->parse(fortune.replace("#test:gold_tools","*")));
        assertThrows(IllegalArgumentException.class,()->parse(looting.replace("#test:gold_weapons","*")));
        assertThrows(IllegalArgumentException.class,()->parse(fortune.replace("\"held_mining\":true","\"held_mining\":true,\"native_mining\":\"dragon_claw\"")));
        assertThrows(IllegalArgumentException.class,()->parse(looting.replace("\"per_rank\":3","\"per_rank\":3,\"empty_hand\":true")));
    }
    @Test void wildcardMeleeCanSelectAFistButCannotMixItWithAWeapon(){
        String fist="""
            {"type":"virtual_looting","target":"*","empty_hand":true,"per_rank":1,
             "params":{"direct_melee":true,"max_total":10}}
            """;
        assertDoesNotThrow(()->parse(fist));
        assertThrows(IllegalArgumentException.class,()->parse(fist.replace("\"direct_melee\":true","\"direct_melee\":false")));
        assertThrows(IllegalArgumentException.class,()->parse(fist.replace("\"empty_hand\":true","\"empty_hand\":false")));
        assertThrows(IllegalArgumentException.class,()->parse(fist.replace("\"per_rank\":1","\"per_rank\":1,\"weapon\":\"#test:gold_weapons\"")));
    }
    @Test void harvestYieldHasExplicitCropAndProduceAndBounds(){
        String fx="""
            {"type":"harvest_yield","target":"minecraft:wheat","per_rank":0.5,
             "params":{"produce":"minecraft:wheat","max_bonus":5}}
            """;
        assertDoesNotThrow(()->parse(fx));
        assertThrows(IllegalArgumentException.class,()->parse(fx.replace("\"target\":\"minecraft:wheat\"","\"target\":\"*\"")));
        assertThrows(IllegalArgumentException.class,()->parse(fx.replace("\"produce\":\"minecraft:wheat\"","\"produce\":\"*\"")));
        assertThrows(IllegalArgumentException.class,()->parse(fx.replace("\"max_bonus\":5","\"max_bonus\":11")));
    }
    @Test void harvestExtraPreservesOriginalAndReachesSixfold(){
        assertEquals(0,LootBonusMath.harvestExtra(4,0,.1));
        assertEquals(0,LootBonusMath.harvestExtra(0,5,.1));
        assertEquals(0,LootBonusMath.harvestExtra(1,.5,.5));
        assertEquals(1,LootBonusMath.harvestExtra(1,.5,.499));
        assertEquals(2,LootBonusMath.harvestExtra(3,.5,.1));
        assertEquals(1,LootBonusMath.harvestExtra(3,.5,.9));
        assertEquals(20,LootBonusMath.harvestExtra(4,5,.99));
        assertEquals(320,LootBonusMath.harvestExtra(64,5,.99));
        assertEquals(640,LootBonusMath.harvestExtra(64,100,.1));
        assertEquals(0,LootBonusMath.harvestExtra(4,Double.NaN,.1));
        assertEquals(0,LootBonusMath.harvestExtra(4,5,1));
    }
}
