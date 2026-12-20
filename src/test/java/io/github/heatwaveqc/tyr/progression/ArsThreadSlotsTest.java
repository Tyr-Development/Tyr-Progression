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
