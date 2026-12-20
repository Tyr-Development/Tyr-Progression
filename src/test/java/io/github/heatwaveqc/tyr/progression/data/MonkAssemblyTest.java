package io.github.heatwaveqc.tyr.progression.data;

import com.google.gson.*;
import io.github.heatwaveqc.tyr.progression.TestFiles;
import io.github.heatwaveqc.tyr.progression.core.*;
import io.github.heatwaveqc.tyr.progression.model.*;
import io.github.heatwaveqc.tyr.progression.state.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MonkAssemblyTest {
    private static final String MONK="tyr_progression:monk", C="tyr_progression:classic/";
    @TempDir Path directory;

    private static JsonObject json(Path file) throws Exception {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }
    private static Track signal(Definition.Path tree, Track initial, Signal event) {
        Track state=ProgressionMath.collectMilestoneCriteria(tree,initial,event);
        next: for(var deed:tree.milestones()) {
            if(state.completed(deed.id())||!state.milestones().containsAll(deed.after()))continue;
            for(int i=0;i<deed.criteria().size();i++)
                if(state.criterionCount(ProgressionMath.counterKey(deed.id(),i))<deed.criteria().get(i).count())continue next;
            state=ProgressionMath.completeMilestone(state,deed);
        }
        return state;
    }

    @Test void candidateUsesSharedReceiptsStrictGatesAndGeneratedTools() throws Exception {
        var raw=json(TestFiles.processed("data/tyr_progression/tyr_progression/paths/monk.json"));
        var draft=json(TestFiles.source("design/tree-drafts/classic-training/combat.json"));
        var catalog=new JsonObject();
        var abilities=new JsonObject();
        var challenges=new JsonObject();
        var harvest=new JsonObject();
        harvest.add("test:pick",raw.getAsJsonArray("harvest_generation").get(0));
        catalog.add("abilities",abilities);
        catalog.add("challenges",challenges);
        catalog.add("harvest_families",harvest);
        for(var source:List.of(raw,draft))for(var el:source.getAsJsonArray("milestones"))
            challenges.add(el.getAsJsonObject().get("id").getAsString(),el);
        StringBuilder toml=new StringBuilder("""
            id = "tyr_progression:monk"
            title = "Monk"
            description = "Classic combat"
            xp_channel = "tyr_progression:mxp"
            harvest_families = ["test:pick"]
            """);
        for(var el:draft.getAsJsonArray("skills")){
            var edit=el.getAsJsonObject();
            String id=edit.get("id").getAsString();
            var base=raw.getAsJsonArray("skills").asList().stream().map(JsonElement::getAsJsonObject)
                .filter(skill->skill.get("id").equals(edit.get("id"))).findFirst().orElseThrow();
            var ability=new JsonObject();
            for(String k:List.of("title","description","effects"))ability.add(k,base.get(k));
            abilities.add(id,ability);
            toml.append("""
                [[skills]]
                id = "%s"
                skill_id = "%s"
                ability = "%s"
                lane = "Combat"
                levels = %d
                challenges = %s
                """.formatted(id.substring(C.length()),id,id,base.get("max_rank").getAsInt(),edit.get("auto_achievements")));
        }
        toml.append("""
            [[skills]]
            id = "aqua_control"
            ability = "tyr_progression:classic/iron_palm"
            lane = "Controls"
            levels = 1
            challenge = "tyr_progression:classic/aqua_trial"
            """);
        Files.writeString(directory.resolve("monk.toml"),toml);
        var original=catalog.deepCopy();
        var assembled=PathAssembly.load(directory,catalog).get(MONK);
        assertEquals(original,catalog);
        var survey=Map.of("minecraft:wooden_pickaxe",Set.of("minecraft:stone"),
            "minecraft:stone_pickaxe",Set.of("minecraft:stone","minecraft:iron_ore"),
            "minecraft:iron_pickaxe",Set.of("minecraft:stone","minecraft:iron_ore","minecraft:diamond_ore"),
            "minecraft:diamond_pickaxe",Set.of("minecraft:stone","minecraft:iron_ore","minecraft:diamond_ore","minecraft:obsidian"));
        var expanded=HarvestGeneration.expand(MONK,assembled,(i,b)->survey);
        assertEquals(survey.keySet(),expanded.trials().keySet());
        var systems=ChannelConfig.definitions(Map.of(),1.02);
        var tree=PathJson.read(MONK,ChannelConfig.treeInput(expanded.path(),systems));
        var config=ChannelConfig.bind(systems,Map.of(MONK,tree),Map.of(MONK,expanded.path()));
        var mxp=systems.get(XpChannel.MXP);
        var start=ChannelEngine.join(Ledger.empty(),tree,mxp);
        var funded=ChannelEngine.magic(start,mxp,"test:fund","test:tx",null,101000,101000,true,true);
        var state=start.get(MONK);
        var early=new Signal("observed_trial",C+"deep_breath",Set.of());
        assertEquals(state,signal(tree,state,early));
        var first=signal(tree,state,Signal.external("tyr_progression:monk_first_sunset"));
        assertTrue(signal(tree,first,early).completed(C+"deep_breath"));
        assertEquals(1,tree.milestones().stream().filter(m->m.id().equals(C+"three_fist_finishes")).count());
        for(int n=1;n<=120;n++){
            state=signal(tree,state,new Signal("unarmed_kill","minecraft:zombie",Set.of(C+"hostiles")));
            var view=ChannelEngine.view(start.with(MONK,state),tree,config);
            assertEquals(n<3?0:n<10?1:n<25?2:n<60?3:4,view.skillRank(C+"iron_palm"));
            if(n==3)assertEquals(2,view.skillRank(C+"natural_armor"));
        }
        for(int n=1;n<=25;n++){
            state=signal(tree,state,new Signal("strict_fist_victory","minecraft:zombie",Set.of(C+"hostiles")));
            assertEquals(n==25?5:4,ChannelEngine.view(start.with(MONK,state),tree,config).skillRank(C+"iron_palm"));
        }
        int total=0;
        for(var el:draft.getAsJsonArray("skills")){
            var edit=el.getAsJsonObject();
            String id=edit.get("id").getAsString();
            assertSame(funded,ChannelEngine.buy(funded,tree,config,id));
            Track feats=start.get(MONK);
            var keys=new ArrayList<>(edit.getAsJsonArray("auto_achievements").asList());
            Collections.reverse(keys);
            int rank=0;
            for(var marker:keys){
                feats=feats.complete(marker.getAsString());
                var view=ChannelEngine.view(start.with(MONK,feats),tree,config);
                assertEquals(++rank,view.skillRank(id));
                var saved=ChannelEngine.ownership(start,tree,view,config);
                assertEquals(view,ChannelEngine.view(saved,tree,config));
                assertEquals(0,ChannelEngine.investedRanks(saved,MONK,config));
            }
            total+=rank;
        }
        assertEquals(37,total);
    }

    @Test void rejectAmbiguousRanksAndInvalidPrerequisiteGraphs() throws Exception {
        var file=directory.resolve("training.toml");
        String base=PathAssemblyTest.template().replace("levels = 1","levels = 2")
            .replace("challenge = \"tyr_progression:outlast_darkness\"","challenges = [\"test:first\", \"test:second\"]");
        var catalog=PathAssemblyTest.catalog();
        var deeds=catalog.getAsJsonObject("challenges");
        var first=new JsonObject();
        first.add("criteria",deeds.get("tyr_progression:outlast_darkness"));
        var second=first.deepCopy();
        second.addProperty("strict_order",true);
        second.add("after",JsonParser.parseString("[\"test:first\"]"));
        deeds.add("test:first",first);
        deeds.add("test:second",second);
        for(String malformed:List.of(base.replace("test:second","test:first"),base.replace("levels = 2","levels = 3"),
            base+"\nchallenge = \"test:first\"")){
            Files.writeString(file,malformed);
            assertThrows(IllegalArgumentException.class,()->PathAssembly.load(directory,catalog));
        }
        Files.writeString(file,base);
        var systems=ChannelConfig.definitions(Map.of(),1.02);
        java.util.function.Supplier<Definition.Path> read=()->PathJson.read(PathAssemblyTest.ID,
            ChannelConfig.treeInput(PathAssembly.load(directory,catalog).get(PathAssemblyTest.ID),systems));
        assertTrue(read.get().milestones().get(1).strictOrder());
        first.add("after",JsonParser.parseString("[\"test:missing\"]"));
        assertTrue(assertThrows(IllegalArgumentException.class,read::get).getMessage().contains("test:missing"));
        first.add("after",JsonParser.parseString("[\"test:second\"]"));
        assertTrue(assertThrows(IllegalArgumentException.class,read::get).getMessage().contains("Cyclic"));
    }
}
