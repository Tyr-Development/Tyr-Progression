package io.github.heatwaveqc.tyr.progression;

import com.google.gson.*;
import io.github.heatwaveqc.tyr.progression.core.ExchangeCosts;
import java.math.BigInteger;
import io.github.heatwaveqc.tyr.progression.core.MiningPredictionRules;
import io.github.heatwaveqc.tyr.progression.core.MiningPredictionRules.Rule;
import io.github.heatwaveqc.tyr.progression.data.Cultivation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MartialItemTest {
    @TempDir Path directory;
    private JsonObject graph(boolean present) throws Exception {
        var tree=JsonParser.parseString(Files.readString(TestFiles.source(
            "src/main/resources/data/tyr_progression/tyr_progression/paths/monk.json"))).getAsJsonObject();
        var modules=new JsonArray();
        List.of("realms","practice","foundations").forEach(modules::add);
        Cultivation.assemble(tree,modules,directory,id->switch(id){
            case "apotheosis" -> "8.9.0";
            case "curios" -> "9";
            case "aura" -> present?"0.2.1+1.21.1":null;
            case "projecte" -> present?"1.1.0":null;
            default -> null;
        });
        return tree;
    }
    @Test void onePurchasedSlotPerFamilyAndExactWalletDebit(){
        var paid=Set.of("zero_ring","soul_stone");
        assertTrue(ExchangeCosts.prepaid("arcana_ring","ring",paid::contains));
        assertTrue(ExchangeCosts.prepaid("body_stone","necklace",paid::contains));
        assertFalse(ExchangeCosts.prepaid("life_stone","ring",paid::contains));
        assertFalse(ExchangeCosts.prepaid("void_ring","ring",paid::contains));
        assertFalse(ExchangeCosts.prepaid("zero_ring","ring",paid::contains));
        var single=BigInteger.valueOf(64);
        var doubleCost=BigInteger.valueOf(128);
        assertEquals(single,ExchangeCosts.remaining(single,true,false,true));
        assertEquals(BigInteger.ZERO,ExchangeCosts.remaining(single,true,false,false));
        assertEquals(single,ExchangeCosts.remaining(doubleCost,false,true,true));
        assertEquals(BigInteger.ZERO,ExchangeCosts.remaining(doubleCost,true,true,true));
        assertEquals(doubleCost,ExchangeCosts.remaining(doubleCost,false,false,true));
        var large=BigInteger.ONE.shiftLeft(100);
        assertEquals(large.subtract(single),ExchangeCosts.remaining(large,false,true,true));
    }
    @Test void projectOnlyNativeGiftBudgets(){
        var selector="#minecraft:mineable/pickaxe";
        String pick="aura:angelsteel_pickaxe_12",star="projecte:rm_morning_star";
        var rules=List.of(new Rule("gift_speed",selector,pick,11*23+11,true,true),
                new Rule("gift_speed",selector,star,4,true,true));
        assertEquals(rules,MiningPredictionRules.decode(MiningPredictionRules.encode(rules)));
        assertThrows(IllegalArgumentException.class,()->new Rule("gift_speed",selector,pick,12*23+11,true,true));
        assertThrows(IllegalArgumentException.class,()->new Rule("gift_speed",selector,star,5,true,true));
        assertThrows(IllegalArgumentException.class,()->new Rule("gift_speed",selector,star,2,false,true));
        assertThrows(IllegalArgumentException.class,()->new Rule("gift_speed",selector,"minecraft:stick",1,true,true));
    }
    @Test void directReceiptsCannotSelfFundGrandMaster() throws Exception {
        String root="tyr_progression:unlimited/";
        var tree=graph(true);
        var groups=tree.getAsJsonArray("discipline_mastery");
        assertEquals(1,groups.size());
        assertEquals(3,groups.get(0).getAsJsonArray().size());
        assertFalse(groups.toString().contains("exchange_"));
        var expected=Map.of("dm_sword",13,"rm_sword",17,"rm_katar",24,"rm_morning_star",21);
        var found=new HashMap<String,Integer>();
        for(var row:tree.getAsJsonArray("skills")){
            var skill=row.getAsJsonObject();
            String id=skill.get("id").getAsString();
            if(!id.startsWith(root+"exchange_"))continue;
            String kind=id.substring((root+"exchange_").length());
            var gating=skill.getAsJsonObject("eligibility").getAsJsonArray("conditions");
            assertEquals(root+"grand_master_of_flowers",gating.get(0).getAsJsonObject().get("id").getAsString());
            assertEquals("projecte:philosophers_stone",gating.get(1).getAsJsonObject().get("id").getAsString());
            if(expected.containsKey(kind))for(var raw:skill.getAsJsonArray("effects")){
                var fx=raw.getAsJsonObject();
                if(!fx.get("type").getAsString().equals("attribute"))continue;
                assertTrue(fx.getAsJsonObject("params").get("foundation").getAsBoolean());
                found.put(kind,8+fx.get("per_rank").getAsInt());
            }
        }
        assertEquals(expected,found);
        int rings=0,payments=0;
        for(var m:tree.getAsJsonArray("milestones")){
            var milestone=m.getAsJsonObject();
            if(!milestone.get("id").getAsString().startsWith(root+"exchange_"))continue;
            payments++;
            assertTrue(milestone.getAsJsonArray("after").contains(new JsonPrimitive(root+"grand_master_of_flowers")));
            if(milestone.toString().contains("sacrifice_purchased_slot")&&milestone.toString().contains("arcana_ring"))rings++;
        }
        assertTrue(payments>=19);
        assertEquals(1,rings);
        var absent=graph(false).getAsJsonArray("skills").toString();
        assertFalse(absent.contains(root+"exchange_"));
        assertFalse(absent.contains(root+"angelsteel_"));
    }
}
