package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.core.ChannelEngine;
import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.data.*;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.model.XpChannel;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Exercise the bundled training rows against the actual Monk tree and economy. */
class ClassicTrainingTest {
    private static final String MONK="tyr_progression:monk", CLASSIC="tyr_progression:classic/";
    private static final Path RESOURCES=TestFiles.processed(".");
    private static JsonObject read(Path file) throws Exception {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    // Expand the candidate's native tags assuming the optional mod ids are installed.
    private static Set<String> members(String name) throws Exception {
        var ids=new HashSet<String>();
        for(var entry:read(RESOURCES.resolve("data/tyr_progression/tags/entity_type/classic/"+name+".json")).getAsJsonArray("values")){
            String id=entry.isJsonObject()?entry.getAsJsonObject().get("id").getAsString():entry.getAsString();
            if(id.startsWith("#"+CLASSIC))ids.addAll(members(id.substring(CLASSIC.length()+1)));
            else ids.add(id);
        }
        return ids;
    }

    private static Track signal(Definition.Path path,Track state,Signal signal){
        state=ProgressionMath.collectMilestoneCriteria(path,state,signal);
        next: for(var deed:path.milestones()){
            if(state.completed(deed.id())||!state.milestones().containsAll(deed.after()))continue;
            for(int i=0;i<deed.criteria().size();i++)
                if(state.criterionCount(ProgressionMath.counterKey(deed.id(),i))<deed.criteria().get(i).count())continue next;
            state=ProgressionMath.completeMilestone(state,deed);
        }
        return state;
    }

    private static int earned(int total,int... thresholds){
        return (int)Arrays.stream(thresholds).filter(t->total>=t).count();
    }

    @Test void combatAdvancesTogetherWithoutPurchases() throws Exception {

        var raw=read(TestFiles.processed("data/tyr_progression/tyr_progression/paths/monk.json"));
        var skills=new HashSet<String>();
        for(var row:raw.getAsJsonArray("skills")){
            var skill=row.getAsJsonObject();
            if(skill.has("mastery_rank"))skills.add(skill.get("id").getAsString());
        }
        assertEquals(28,skills.size());
        var systems=ChannelConfig.definitions(Map.of(),1.02);
        var training=TrainingXpSpec.parse(raw,systems);
        assertEquals(0,training.kill(20,false).signum());
        assertEquals(0,training.kill(20,true).signum());
        var expanded=HarvestGeneration.expand(MONK,raw,(i,b)->ClassicMonkCandidateTest.vanillaSurvey()).path();
        var path=PathJson.read(MONK,ChannelConfig.treeInput(expanded,systems));
        var config=ChannelConfig.bind(systems,Map.of(MONK,path),Map.of(MONK,expanded));
        var economy=ExperienceEconomyConfig.read(read(TestFiles.processed("data/tyr_progression/tyr_progression/economy.json")));
        var mxp=systems.get(XpChannel.MXP);
        var start=ChannelEngine.join(Ledger.empty(),path,mxp,economy);
        var funded=ChannelEngine.magic(start,mxp,"test:training","test:fund",null,101000,101000,true,true,economy);
        assertTrue(funded.wallet(XpChannel.MXP,economy).points()>0);
        for(String id:skills){
            assertEquals(0,path.skill(id).price(path.skill(id).maxRank()-1));
            assertEquals(0,ChannelEngine.view(funded,path,config,economy).skillRank(id));
            assertSame(funded,ChannelEngine.buy(funded,path,config,id,economy));
            assertSame(funded,ChannelEngine.buy(funded,path,config,id,XpChannel.MXP,economy));
        }

        var hostiles=new HashSet<String>();
        for(String school:List.of("force","precision","chaos"))
            for(String id:members(school))assertTrue(hostiles.add(id),id);
        assertEquals(hostiles,members("hostiles"));
        var tags=new HashMap<String,Set<String>>();
        for(String name:List.of("force","precision","chaos","force_precision","force_chaos","precision_chaos","hostiles"))
            for(String id:members(name))tags.computeIfAbsent(id,k->new HashSet<>()).add(CLASSIC+name);
        var state=start.get(MONK);
        for(String id:List.of("minecraft:cow","minecraft:skeleton_horse"))
            assertEquals(state,signal(path,state,new Signal("unarmed_kill",id,tags.getOrDefault(id,Set.of()))));

        // Danger Sense asks for defeats regardless of weapon. These cannot grant fist ranks.
        var ranged=start.get(MONK);
        for(int n=0;n<5;n++)ranged=signal(path,ranged,new Signal("kill","minecraft:creeper",tags.get("minecraft:creeper")));
        var rangedView=ChannelEngine.view(start.with(MONK,ranged),path,config,economy);
        for(String id:skills)assertEquals(id.equals(CLASSIC+"danger_sense")?1:0,rangedView.skillRank(id));

        // The same five kills from empty-hand magic count as ordinary but never strict victories.
        var caster=start.get(MONK);
        var spell=new Signal("kill","minecraft:creeper",tags.get("minecraft:creeper")).asUnarmedCast();
        for(int n=0;n<5;n++)caster=signal(path,caster,spell);
        var castView=ChannelEngine.view(start.with(MONK,caster),path,config,economy);
        assertEquals(1,castView.skillRank(CLASSIC+"danger_sense"));
        assertEquals(1,castView.skillRank(CLASSIC+"iron_palm"));
        assertEquals(0,castView.skillRank(CLASSIC+"fist_tempo"));

        // A second player alternates two schools from the start. Totals are the limiting factor.
        var mixed=start.get(MONK);
        for(int n=1;n<=120;n++){
            String id=n%2==0?"minecraft:skeleton":"eidolon_repraised:zombie_brute";
            mixed=signal(path,mixed,new Signal("unarmed_kill",id,tags.get(id)));
            mixed=signal(path,mixed,new Signal("strict_fist_victory",id,tags.get(id)));
            var view=ChannelEngine.view(start.with(MONK,mixed),path,config,economy);
            assertEquals(earned(n,1,3,6,10,15,22,32,45,65,90),view.skillRank(CLASSIC+"natural_armor"));
            assertEquals(earned(n,1,3,6,10,15,22),view.skillRank(CLASSIC+"natural_toughness"));
            assertEquals(earned(n,3,10,25,60,120),view.skillRank(CLASSIC+"iron_palm"));
        }

        // Train one school well past the total. Introduce two others only after the wall.
        for(int n=1;n<=155;n++){
            String id=n<=120?"minecraft:zombie":n<=150?"goety:hostile_skeleton_pillager":"goety:bone_spider";
            var ordinary=new Signal("unarmed_kill",id,tags.get(id));
            if(n==1)assertEquals(Track.empty(),signal(path,Track.empty(),ordinary));
            state=signal(path,state,new Signal("kill",id,tags.get(id)));
            state=signal(path,state,ordinary);
            if(n<=24||n>120)state=signal(path,state,new Signal("strict_fist_victory",id,tags.get(id)));
            int diverse=Math.max(0,n-120),strict=Math.min(n,24)+diverse;
            var view=ChannelEngine.view(start.with(MONK,state),path,config,economy);
            assertEquals(n<3?1:earned(diverse,0,0,1,2,4,6,10,15,22,30),
                    view.skillRank(CLASSIC+"natural_armor"));
            assertEquals(earned(diverse,0,1,2,3,5,8),
                    view.skillRank(CLASSIC+"natural_toughness"));
            assertEquals(earned(n,3,10,25,60)+(n>=120&&strict>=25?1:0),view.skillRank(CLASSIC+"iron_palm"));
            assertEquals(earned(strict,5,20),view.skillRank(CLASSIC+"fist_tempo"));
            assertEquals(earned(n,5,125,155),view.skillRank(CLASSIC+"danger_sense"));
            assertEquals(earned(diverse,10),view.skillRank(CLASSIC+"dodge"));
        }

        // Project existing Journey receipts in reverse order, independent of how the trials are earned.
        int rank=0;
        for(String trial:List.of("wither_trial","blind_trial","bedrock_trial","height_trial",
                "creeper_trial","fire_trial","arrow_trial","deep_breath")){
            assertTrue(path.milestones().stream().anyMatch(m->m.id().equals(CLASSIC+trial)));
            state=state.complete(CLASSIC+trial);
            rank++;
            assertEquals(rank,ChannelEngine.view(start.with(MONK,state),path,config,economy).skillRank(CLASSIC+"protection"));
        }
        var view=ChannelEngine.view(start.with(MONK,state),path,config,economy);
        var saved=ChannelEngine.ownership(start,path,view,config);
        for(String id:skills){
            if(Set.of("iron_palm","fist_tempo","natural_armor","natural_toughness","danger_sense","dodge","protection").contains(id.substring(CLASSIC.length())))
                assertEquals(path.skill(id).maxRank(),view.skillRank(id),id);
            assertEquals(0,saved.get(MONK).skillRank(id));
        }
        // Shared Journey deeds also confer Rooted Body, Regeneration, Depth Strider and Hide in Shadows.
        assertEquals(44L,ChannelEngine.investedRanks(saved,MONK,config));
        assertEquals(view,ChannelEngine.view(saved,path,config,economy));
    }

    @Test void bundledClassicEarnsAllRanksAndCarriesLegacyPaymentsOnce() throws Exception {
        var raw=read(TestFiles.processed("data/tyr_progression/tyr_progression/paths/monk.json"));
        var expanded=HarvestGeneration.expand(MONK,raw,(i,b)->ClassicMonkCandidateTest.vanillaSurvey()).path();
        var systems=ChannelConfig.definitions(Map.of(),1.02);
        var path=PathJson.read(MONK,ChannelConfig.treeInput(expanded,systems));
        var config=ChannelConfig.bind(systems,Map.of(MONK,path),Map.of(MONK,expanded));
        var mxp=systems.get(XpChannel.MXP);
        var economy=ExperienceEconomyConfig.read(read(TestFiles.processed("data/tyr_progression/tyr_progression/economy.json")));
        var start=ChannelEngine.join(Ledger.empty(),path,mxp,economy);
        // A saved Lunar Meditation receipt is sufficient, even with no purchases.
        var earned=start.with(MONK,start.get(MONK).complete(CLASSIC+"lunar_trial"));
        var walking=path.skill(CLASSIC+"water_walking");
        var effect=walking.effects().getFirst();
        assertEquals("water_walk",effect.type());
        assertEquals(0,ProgressionMath.effectRank(path,ChannelEngine.view(start,path,config,economy),walking,effect));
        assertEquals(1,ProgressionMath.effectRank(path,ChannelEngine.view(earned,path,config,economy),walking,effect));

        // Existing saves retain the same First Light gate, receipt and partial counter.
        String trial=CLASSIC+"shears_trial", shears=CLASSIC+"shears";
        var web=new Signal("barehand_block_break","minecraft:cobweb",Set.of());
        String counter=ProgressionMath.counterKey(trial,0);
        assertEquals(0,signal(path,start.get(MONK),web).criterionCount(counter));
        var four=start.get(MONK).complete("tyr_progression:first_sunset").withCounter(counter,4);
        assertEquals(0,ChannelEngine.view(start.with(MONK,four),path,config,economy).skillRank(shears));
        var five=signal(path,four,web);
        assertTrue(five.completed(trial));
        assertEquals(1,ChannelEngine.view(start.with(MONK,five),path,config,economy).skillRank(shears));
        var legacy=four.withCounter(counter,20).complete(trial);
        assertEquals(1,ChannelEngine.view(start.with(MONK,legacy),path,config,economy).skillRank(shears));

        String kick=CLASSIC+"flying_kick";
        var state=start.get(MONK);
        var funded=ChannelEngine.magic(start,mxp,"test:training","test:fund",null,101000,101000,true,true,economy);
        var paid=funded.withEconomy(io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy.buy(
            funded.economy(),economy.systems().get(XpChannel.MXP),MONK,kick,1,3,3),economy);
        assertEquals(1,ChannelEngine.view(paid,path,config,economy).skillRank(kick));
        assertEquals(0,ChannelEngine.view(start,path,config,economy).skillRank(kick));
        state=signal(path,state,Signal.training("aerial_hit",1));
        assertEquals(1,ChannelEngine.view(start.with(MONK,state),path,config,economy).skillRank(kick));
        assertEquals(1,ChannelEngine.investedRanks(paid.with(MONK,state),MONK,config));
        state=signal(path,state,Signal.training("aerial_kill",6));
        state=signal(path,state,Signal.training("kick_kill",15));
        assertEquals(2,ChannelEngine.view(start.with(MONK,state),path,config,economy).skillRank(kick));
        var objective=ChallengeMenuProjection.practice(path,state,config.achievements().get(new ChannelConfig.SkillKey(MONK,kick)));
        assertEquals(List.of("Defeat 16 foes with Flying Kick (15/16)"),objective);
        state=signal(path,state,Signal.training("kick_kill",1));
        assertEquals(3,ChannelEngine.view(paid.with(MONK,state),path,config,economy).skillRank(kick));
        assertEquals(3,ChannelEngine.investedRanks(paid.with(MONK,state),MONK,config));
        // Topological traversal catches cycles, missing receipts and gates dependent on a purchase.
        var known=new HashSet<String>();
        for(int i=0;i<path.milestones().size();i++){
            int before=known.size();
            for(var m:path.milestones())if(known.containsAll(m.after()))known.add(m.id());
            if(known.size()==before)break;
        }
        assertEquals(path.milestones().size(),known.size());
        int positions=0;
        for(var skill:path.skills()){
            var key=new ChannelConfig.SkillKey(MONK,skill.id());
            if(!config.skills().get(key).masteryRank())continue;
            int rank=0;
            for(String id:config.achievements().get(key)){
                assertTrue(known.contains(id),id);
                state=state.complete(id);
                rank++;
                positions++;
            }
            assertEquals(skill.maxRank(),rank);
        }
        var completed=start.with(MONK,state);
        assertEquals(125,positions);
        for(var entry:config.skills().entrySet())if(entry.getValue().masteryRank()){
            String id=entry.getKey().skill();
            assertEquals(path.skill(id).maxRank(),ChannelEngine.view(completed,path,config,economy).skillRank(id),id);
        }
        assertEquals(0,ChannelEngine.investedRanks(start,MONK,config));
        assertEquals(125,ChannelEngine.investedRanks(completed,MONK,config));
        assertTrue(completed.economy().paidRanks().isEmpty());
        assertFalse(state.completed(CLASSIC+"unlimited_unlocked"));
    }
}
