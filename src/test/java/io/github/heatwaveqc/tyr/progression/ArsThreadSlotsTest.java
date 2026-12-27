package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.data.ArsThreadSlots;
import io.github.heatwaveqc.tyr.progression.data.Cultivation;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ArsThreadSlotsTest {
    @TempDir Path directory;
    private static final String MONK="tyr_progression:monk", ROOT="tyr_progression:unlimited/ars_";

    @Test void aPartialSuitDoesNotGrantSlotsAndCannotSwitchSuits() {
        var start=Track.empty().joinedAtRankOne(0).complete(ROOT+"arcanist_1");
        assertEquals(0,ArsThreadSlots.capacity(start));
        assertFalse(ArsThreadSlots.canOffer(MONK,ROOT+"sorcerer",start));
        assertTrue(ArsThreadSlots.canOffer(MONK,ROOT+"arcanist",start));
        assertFalse(ArsThreadSlots.canOffer(MONK,ROOT+"blaze",start));
        var four=start.withSkill(ROOT+"arcanist",1,0);
        assertEquals(4,ArsThreadSlots.capacity(four));
        assertEquals(4,ArsThreadSlots.capacity(four.withSkill(ROOT+"battlemage",1,0)));
        assertEquals(0,ArsThreadSlots.tier(four,5));
        assertFalse(ArsThreadSlots.canOffer(MONK,ROOT+"end",four));
        var second=four.withSkill(ROOT+"blaze",4,0);
        assertFalse(ArsThreadSlots.canOffer(MONK,ROOT+"blaze",second));
        assertTrue(ArsThreadSlots.canOffer(MONK,ROOT+"end",second));
        var twelve=second.withSkill(ROOT+"slots",8,0).withSkill(ROOT+"end",2,0);
        assertEquals(12,ArsThreadSlots.capacity(twelve));
        assertEquals(3,ArsThreadSlots.tier(twelve,2));
        assertEquals(2,ArsThreadSlots.tier(twelve,3));
        assertEquals(1,ArsThreadSlots.tier(twelve,12));
        assertEquals(0,ArsThreadSlots.tier(twelve,13));
        assertEquals(0,ArsThreadSlots.find(n -> "used","off",12));
        assertEquals(2,ArsThreadSlots.find(n -> n==1?"used":"off","off",12));
    }

    @Test void everyTierUsesActualPedestalInputsAndPaysOnlyAfterTheLastStep() throws Exception {
        var raw=JsonParser.parseString(Files.readString(TestFiles.processed(
            "data/tyr_progression/tyr_progression/paths/monk.json"))).getAsJsonObject();
        var modules=JsonParser.parseString("[\"realms\",\"practice\",\"ars\"]").getAsJsonArray();
        Cultivation.assemble(raw,modules,directory,UnlimitedCultivationTest::installed);
        var tree=TestPaths.read(MONK,raw);
        var costs=new java.util.HashMap<String,io.github.heatwaveqc.tyr.progression.model.Definition.Milestone>();
        tree.milestones().forEach(m->costs.put(m.id(),m));
        var end=raw.getAsJsonArray("skills").asList().stream().map(e->e.getAsJsonObject())
            .filter(s->s.get("id").getAsString().equals(ROOT+"end")).findFirst().orElseThrow();
        assertEquals(12,tree.skill(ROOT+"blaze").maxRank());
        assertEquals(12,tree.skill(ROOT+"end").maxRank());
        for(int rank=1;rank<=12;rank++){
            var rods=costs.get(ROOT+"blaze_"+rank).criteria().getFirst();
            assertEquals("#c:rods/blaze",rods.selector());
            assertEquals(2,rods.count());
            String id=ROOT+"end_"+rank;
            assertEquals(id,end.getAsJsonArray("auto_achievements").get(rank-1).getAsString());
            var finalStep=costs.get(id);
            assertEquals("minecraft:chorus_fruit", finalStep.criteria().getFirst().selector());
            assertEquals(1,finalStep.criteria().getFirst().count());
            var prior=costs.get(finalStep.after().iterator().next());
            assertEquals("#c:ender_pearls",prior.criteria().getFirst().selector());
            assertEquals(2,prior.criteria().getFirst().count());
            if(rank>1)assertTrue(prior.after().contains(ROOT+"end_"+(rank-1)));
        }
    }

    @Test void threadIsLearnedExactlyOnceWithAnActualItemAndTheCorrectProvider() throws Exception {
        for(String version : new String[]{"5.13.5","5.14.0"}){
            var input=TestFiles.processed("data/tyr_progression/tyr_progression/paths/monk.json");
            var raw=JsonParser.parseString(Files.readString(input)).getAsJsonObject();
            var modules=JsonParser.parseString("[\"realms\",\"practice\",\"ars\"]").getAsJsonArray();
            Cultivation.assemble(raw,modules,directory,mod -> mod.equals("ars_nouveau")?version:"8.9.0");
            var tree=TestPaths.read(MONK,raw);
            var threads=tree.skills().stream().filter(s -> ArsThreadSlots.thread(MONK,s.id())).toList();
            assertEquals(version.equals("5.14.0")?12:0,threads.size());
            for(var skill:threads) {
                assertEquals(1,skill.maxRank());
                assertEquals(3,skill.requiresAnySkills().size());
                var deed=tree.milestones().stream().filter(m->m.id().equals(skill.id()+"_1")).findFirst().orElseThrow();
                assertEquals("offer_item",deed.criteria().getFirst().event());
                assertEquals("ars_nouveau:"+skill.id().substring(ROOT.length()),deed.criteria().getFirst().selector());
            }
        }
    }
}
