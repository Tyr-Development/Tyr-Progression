package io.github.heatwaveqc.tyr.progression;

import com.google.gson.*;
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
    @Test void directReceiptsCannotSelfFundGrandMaster() throws Exception {
        String root="tyr_progression:unlimited/";
        var tree=graph(true);
        var groups=tree.getAsJsonArray("discipline_mastery");
        assertEquals(1,groups.size());
        assertEquals(3,groups.get(0).getAsJsonArray().size());
        assertFalse(groups.toString().contains("exchange_"));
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
