package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.heatwaveqc.tyr.progression.data.Cultivation;
import io.github.heatwaveqc.tyr.progression.data.DisciplinePages;
import io.github.heatwaveqc.tyr.progression.data.PresentationSpec;
import io.github.heatwaveqc.tyr.progression.foundation.SkillPages;
import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.heatwaveqc.tyr.progression.foundation.SkillPresentation.*;
import static org.junit.jupiter.api.Assertions.*;

class SkillPagesTest {
    private static JsonObject node(DisciplinePages pages,String page,String lane,int group,int rank,boolean started) {
        var node=new JsonObject();
        node.addProperty("phase","unlimited");
        node.addProperty("owned",rank);
        node.addProperty("maximum",2);
        node.addProperty("started",started);
        pages.include(new PresentationSpec("","",lane,"unlimited","",List.of(),page,group),node);
        return node;
    }
    private static JsonObject menu(JsonArray links,boolean unlocked) {
        var json=new JsonObject();
        json.add("disciplines",links);
        json.addProperty("phase_unlocked",unlocked);
        return json;
    }

    @Test void pagesFollowServerAccessAndIdentityAcrossReloads() {
        var summary=new DisciplinePages();
        var nodes=new LinkedHashMap<String,JsonObject>();
        var base=node(summary,"ars","Sorcery",-1,0,false);
        var extra=node(summary,"ars","Source Charms",-1,0,false);
        var hub=node(summary,"","Movement",-1,0,false);
        var rewards=new JsonArray();rewards.add("shared");
        base.add("auto_achievements",rewards);hub.add("auto_achievements",rewards);
        nodes.put("spell",base);nodes.put("addon",extra);nodes.put("movement",hub);
        var locked=summary.project(null,Set.of(),false);
        assertEquals(1,locked.size());
        var novice=new SkillPages(menu(locked,false),nodes);
        assertEquals(CLASSIC,novice.restore("ars"));
        assertFalse(nodes.containsKey("@ars"));
        var graduate=new SkillPages(menu(locked,true),nodes);
        assertEquals(HUB,graduate.restore("ars"));
        assertFalse(graduate.crossPage(HUB,extra));
        assertFalse(nodes.get("@ars").get("eligible").getAsBoolean());
        assertEquals(List.of(HUB),graduate.options());
        var index=new SkillPages(menu(summary.project(null,Set.of(),true),true),nodes);
        assertEquals(List.of(HUB,"ars"),index.options());
        assertEquals("ars",index.restore("ars"));
        assertEquals(CLASSIC,index.restore(CLASSIC));
        assertEquals(HUB,index.restore(HUB));
        assertEquals("ars",SkillPages.of(extra));
        assertEquals(HUB,SkillPages.of(hub));
        assertTrue(index.crossPage("ars",hub));
        assertTrue(index.crossPage(HUB,extra));
        assertFalse(index.crossPage("ars",base));
        assertEquals(HUB,SkillPages.of(nodes.get("@ars")));
        assertFalse(nodes.get("@ars").has("offer"));
        assertTrue(index.shows("ars","shared"));
        assertTrue(index.shows(HUB,"shared"));
        assertFalse(index.shows(CLASSIC,"shared"));
        var removed=new SkillPages(menu(new JsonArray(),true),new HashMap<>());
        assertEquals(HUB,removed.restore("ars"));
        assertEquals(List.of(HUB),removed.options());
    }

    @Test void hubUsesTerminalReceiptsEvenWithUnfinishedOptionalSkills() {
        var pages=new DisciplinePages();
        node(pages,"mod","Primary",0,0,true);
        node(pages,"mod","Optional",-1,0,false);
        var mastery=new Cultivation.Mastery(List.of(List.of("a","b")));
        var partial=pages.project(mastery,Set.of(),true).get(0).getAsJsonObject();
        assertTrue(partial.get("started").getAsBoolean());
        assertEquals(0,partial.get("owned").getAsInt());
        assertEquals(1,pages.project(mastery,Set.of("a"),true).get(0).getAsJsonObject().get("owned").getAsInt());
        var full=pages.project(mastery,Set.of("a","b"),true).get(0).getAsJsonObject();
        assertEquals(full.get("maximum"),full.get("owned"));
        assertTrue(mastery.meets(List.of("a","b"),true));
        assertFalse(mastery.meets(List.of("a","b"),false));
    }

    @Test void progressDoesNotConflateAvailabilitySuspensionAndMastery() {
        assertEquals(State.UNTOUCHED,challenge(false,false));
        assertEquals(State.IN_PROGRESS,challenge(true,false));
        assertEquals(State.MASTERED,challenge(true,true));
        assertEquals(State.MASTERED,challenge(false,true));
        assertEquals(State.AVAILABLE,state(0,2,true));
        assertEquals(State.OWNED_BLOCKED,state(1,2,false));
        assertEquals(State.DORMANT,state(2,2,false,true));
        var pages=new DisciplinePages();
        node(pages,"mod","Lane",-1,1,false);
        var link=pages.project(null,Set.of(),false).get(0).getAsJsonObject();
        assertTrue(link.get("started").getAsBoolean());
        assertFalse(link.get("eligible").getAsBoolean());
    }
}
