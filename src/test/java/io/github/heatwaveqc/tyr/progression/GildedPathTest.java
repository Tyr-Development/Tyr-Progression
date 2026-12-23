package io.github.heatwaveqc.tyr.progression;

import com.google.gson.*;
import io.github.heatwaveqc.tyr.progression.data.*;
import io.github.heatwaveqc.tyr.progression.model.XpChannel;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativeCompatibilityDeclarations;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.Form;
import io.github.heatwaveqc.tyr.progression.core.MiningPredictionRules;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GildedPathTest {
    private static JsonObject load(String name)throws Exception{
        try(var stream=GildedPathTest.class.getResourceAsStream("/data/tyr_progression/"+name)){
            assertNotNull(stream,name);
            return JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    @Test void mainHandPreviewUsesOnlyTheConfiguredFlatWeaponBonuses()throws Exception{
        var raw=load("tyr_progression/paths/gilded.json");
        var path=PathJson.read("tyr_progression:gilded",ChannelConfig.treeInput(raw,Map.of(XpChannel.MXP,XpChannel.mxp(1.02))));
        var bonuses=new HashMap<String,Double>();
        for(var entry:raw.getAsJsonArray("skills")){
            var skill=entry.getAsJsonObject();
            if(!skill.has("effects"))continue;
            var definition=path.skill(skill.get("id").getAsString());
            int index=0;
            for(var fx:skill.getAsJsonArray("effects")){
                var preview=PathJson.attackPreview(definition,index++,fx.getAsJsonObject().get("when"));
                if(preview!=null)bonuses.merge(preview.id(),preview.effect().amountPerRank(),Double::sum);
            }
        }
        assertEquals(Map.of("minecraft:golden_sword",3.0,"minecraft:golden_pickaxe",3.0,
            "minecraft:golden_shovel",3.0,"minecraft:golden_axe",2.0),bonuses);
    }
    @Test void bundledPathAndEconomyBindAllOrdinaryRanksAndFreeLichChallenge()throws Exception{
        String id="tyr_progression:gilded";
        var raw=load("tyr_progression/paths/gilded.json");
        var systems=Map.of(XpChannel.MXP,XpChannel.mxp(1.02));
        var path=PathJson.read(id,ChannelConfig.treeInput(raw,systems));
        var cfg=ChannelConfig.bind(systems,Map.of(id,path),Map.of(id,raw));
        var economy=ExperienceEconomyConfig.read(load("tyr_progression/economy.json"));
        ExperienceEconomyConfig.validateReferences(economy,Map.of(id,path),Set.of());
        assertEquals(101,path.skills().stream().filter(x->x.baseCost()>0).mapToInt(x->x.maxRank()).sum());
        var cap=path.skill("tyr_progression:gilded_gilded_sovereign");
        assertEquals(1,cap.maxRank());
        var ordinaryIds=path.skills().stream().filter(x->x.baseCost()>0&&!x.id().equals(cap.id())).map(x->x.id()).collect(java.util.stream.Collectors.toSet());
        assertEquals(ordinaryIds,new HashSet<>(cap.requiresSkills()));
        assertEquals(ordinaryIds.size(),cap.requiresSkills().size());
        assertEquals(List.of(100),cap.investedRankRequirements());
        assertNull(path.skill("tyr_progression:gilded_last_gilt"));
        var lasting=path.skill("tyr_progression:gilded_lasting_gilt");
        assertEquals(5,lasting.maxRank());
        assertEquals(1,path.skills().stream().filter(x->x.effects().stream().anyMatch(f->f.type().equals("virtual_unbreaking"))).count());
        var glitters=path.skill("tyr_progression:gilded_all_that_glitters");
        assertEquals(3,glitters.maxRank());assertEquals(1,glitters.baseCost());assertTrue(glitters.autoRanks().isEmpty());
        var fortune=glitters.effects().getFirst();
        assertEquals("virtual_fortune",fortune.type());
        assertEquals("#tyr_progression:gilded_precious_fortune_blocks",fortune.selector());
        assertEquals("#tyr_progression:gilded_fortune_tools",fortune.weapon());
        assertEquals(1,fortune.amountPerRank());
        assertEquals("13",fortune.params().get("max_total"));
        assertEquals("true",fortune.params().get("held_mining"));
        var precious=load("tags/block/gilded_precious_fortune_blocks.json").getAsJsonArray("values");
        var blocks=new HashSet<String>();precious.forEach(e->blocks.add(e.getAsString()));
        assertEquals(Set.of("minecraft:gold_ore","minecraft:deepslate_gold_ore","minecraft:nether_gold_ore","minecraft:diamond_ore","minecraft:deepslate_diamond_ore","minecraft:gilded_blackstone"),blocks);
        assertTrue(path.skills().stream().allMatch(x->x.autoRanks().stream().allMatch(n->n==1)));
        var penetration=path.skill("tyr_progression:gilded_golden_penetration");
        assertEquals(3,penetration.maxRank());assertEquals(.1,penetration.effects().getFirst().amountPerRank());
        assertTrue(cap.requiresSkills().contains(glitters.id()));
        assertFalse(raw.has("mastery_stages"));
        var ember=path.skill("tyr_progression:gilded_undying_ember");
        assertEquals(0,ember.baseCost());assertTrue(ember.autoRanks().isEmpty());
        assertEquals(List.of("tyr_progression:gilded_lich_challenge"),cfg.achievements().get(new ChannelConfig.SkillKey(id,ember.id())));
        assertEquals("minecraft:lava",ember.effects().getFirst().damageTag());
        assertTrue(NativeCompatibilityDeclarations.read(raw).containsAll(Set.of(Form.GOETY_LICH,Form.FORBIDDEN_MAGIC_LICH)));
        assertEquals(1,ChallengeHudSpec.parse(raw,path).size());
        assertEquals(2,cfg.unifiedSources().get(id).size());
        assertTrue(economy.modifiers().stream().anyMatch(x->x.skill().equals("tyr_progression:gilded_prospectors_practice")&&x.source().equals("tyr_progression:gilded_gold_ore")));
        for(var e:raw.getAsJsonArray("skills")){
            var skill=e.getAsJsonObject();
            for(var gate:RankPurchaseSpec.gates(skill,skill.get("max_rank").getAsInt()))Eligibility.parse(gate.when());
            for(var fx:skill.getAsJsonArray("effects"))Eligibility.parse(fx.getAsJsonObject().get("when"));
        }
        for(var m:raw.getAsJsonArray("milestones"))Eligibility.parse(m.getAsJsonObject().get("eligibility"));
        for(String tag:List.of("block/gilded_fortune_blocks","item/gilded_alcohol","item/gilded_gold_weapons","item/gilded_rite_foods"))assertFalse(load("tags/"+tag+".json").getAsJsonArray("values").isEmpty());
    }
    @Test void allOneHundredOrdinaryPurchasesUnlockCapstoneAndRespecKeepsChallenge()throws Exception{
        String id="tyr_progression:gilded";
        String cap="tyr_progression:gilded_gilded_sovereign";
        String last="tyr_progression:gilded_all_that_glitters";
        String ember="tyr_progression:gilded_undying_ember";
        String challenge="tyr_progression:gilded_lich_challenge";
        var raw=load("tyr_progression/paths/gilded.json");
        var mxp=XpChannel.mxp(1.02);
        var systems=Map.of(XpChannel.MXP,mxp);
        var path=PathJson.read(id,ChannelConfig.treeInput(raw,systems));
        var cfg=ChannelConfig.bind(systems,Map.of(id,path),Map.of(id,raw));
        var economy=ExperienceEconomyConfig.read(load("tyr_progression/economy.json"));
        var ledger=io.github.heatwaveqc.tyr.progression.core.ChannelEngine.join(
            io.github.heatwaveqc.tyr.progression.state.Ledger.empty(),path,mxp,economy);
        var joined=io.github.heatwaveqc.tyr.progression.core.ChannelEngine.view(ledger,path,cfg,economy);
        var favor=path.skill("tyr_progression:gilded_fortunes_favor");
        var bonus=favor.effects().stream().filter(f->f.type().equals("virtual_fortune")).findFirst().orElseThrow();
        assertEquals(3,joined.skillRank(favor.id())*bonus.amountPerRank());
        assertEquals("true",bonus.params().get("held_mining"));
        ledger=io.github.heatwaveqc.tyr.progression.core.ChannelEngine.magic(ledger,mxp,
            "test:gilded","test:fund",null,101000,101000,true,true,economy);
        assertSame(ledger,io.github.heatwaveqc.tyr.progression.core.ChannelEngine.buy(ledger,path,cfg,ember,economy));
        ledger=ledger.with(id,ledger.get(id).complete(challenge));
        assertEquals(1,io.github.heatwaveqc.tyr.progression.core.ChannelEngine.view(ledger,path,cfg,economy).skillRank(ember));
        var ordinary=path.skills().stream().filter(x->x.baseCost()==1&&!x.id().equals(cap)).toList();
        for(int i=0;i<99;i++){
            var view=io.github.heatwaveqc.tyr.progression.core.ChannelEngine.view(ledger,path,cfg,economy);
            var next=ledger;
            for(var skill:ordinary){
                int ceiling=skill.maxRank()-(skill.id().equals(last)?1:0);
                if(view.skillRank(skill.id())>=ceiling)continue;
                next=io.github.heatwaveqc.tyr.progression.core.ChannelEngine.buy(ledger,path,cfg,skill.id(),economy);
                if(next!=ledger)break;
            }
            assertNotSame(ledger,next,"blocked ordinary purchase "+i);
            ledger=next;
        }
        assertEquals(99,ledger.economy().paidRanks().size());
        assertSame(ledger,io.github.heatwaveqc.tyr.progression.core.ChannelEngine.buy(ledger,path,cfg,cap,economy));
        ledger=io.github.heatwaveqc.tyr.progression.core.ChannelEngine.buy(ledger,path,cfg,last,economy);
        assertEquals(100,ledger.economy().paidRanks().size());
        for(var skill:ordinary)assertEquals(skill.maxRank(),io.github.heatwaveqc.tyr.progression.core.ChannelEngine.view(ledger,path,cfg,economy).skillRank(skill.id()),skill.id());
        ledger=io.github.heatwaveqc.tyr.progression.core.ChannelEngine.buy(ledger,path,cfg,cap,economy);
        assertEquals(101,ledger.economy().paidRanks().size());
        assertEquals(1,io.github.heatwaveqc.tyr.progression.core.ChannelEngine.view(ledger,path,cfg,economy).skillRank(cap));
        var refunded=io.github.heatwaveqc.tyr.progression.core.ChannelEngine.refund(ledger,path,economy);
        var view=io.github.heatwaveqc.tyr.progression.core.ChannelEngine.view(refunded,path,cfg,economy);
        assertEquals(0,view.skillRank(cap));assertEquals(0,view.skillRank(last));
        assertEquals(1,view.skillRank(ember));assertTrue(view.completed(challenge));
        assertTrue(refunded.economy().paidRanks().isEmpty());
    }
    @Test void heldMiningProjectionRoundTrip(){
        var r=new MiningPredictionRules.Rule("held_speed","#minecraft:mineable/pickaxe","minecraft:golden_pickaxe,minecraft:diamond_pickaxe",1,false,false);
        assertEquals(List.of(r),MiningPredictionRules.decode(MiningPredictionRules.encode(List.of(r))));
        assertThrows(IllegalArgumentException.class,()->new MiningPredictionRules.Rule("held_tier","#minecraft:mineable/pickaxe","minecraft:golden_pickaxe",3,false,false));
    }
}
