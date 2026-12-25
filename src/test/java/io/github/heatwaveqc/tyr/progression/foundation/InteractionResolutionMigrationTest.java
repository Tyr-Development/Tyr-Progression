package io.github.heatwaveqc.tyr.progression.foundation;

import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.data.PathJson;
import io.github.heatwaveqc.tyr.progression.data.ActivationSpec;
import io.github.heatwaveqc.tyr.progression.data.PermanentBuffSpec;
import io.github.heatwaveqc.tyr.progression.data.HunterMutationPolicy;
import io.github.heatwaveqc.tyr.progression.state.MutationLedger;
import io.github.heatwaveqc.tyr.progression.state.HunterMutationState;
import io.github.heatwaveqc.tyr.progression.TestFiles;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Track;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class InteractionResolutionMigrationTest {
    private static Definition.Path path(String effects){
        return PathJson.read("fixture:path",JsonParser.parseString("{\"schema\":1,\"rank_xp\":[0,10],\"skills\":[{\"id\":\"fixture:skill\",\"max_rank\":2,\"effects\":["+effects+"]}]}").getAsJsonObject());
    }
    private static Definition.Effect parse(String fx){return path(fx).skills().getFirst().effects().getFirst();}
    @Test void fastHandsPreservesFractionalCadenceAndCap(){
        var c=InteractionPolicy.FastHands.decode(parse("{\"type\":\"fast_hands\",\"weapon\":\"minecraft:bow\",\"per_rank\":0.2}"));
        var s=new InteractionPolicy.BowSettlement();s.contribute(c.contribution(2));
        assertEquals(8,java.util.stream.IntStream.range(0,20).map(s::extraTicks).sum());
        assertEquals(1,s.duration(0,1));assertEquals(9,s.duration(0,10));assertEquals(10,s.duration(8,10));
        s.contribute(10);assertEquals(40,java.util.stream.IntStream.range(0,20).map(s::extraTicks).sum());
        assertThrows(IllegalArgumentException.class,()->parse("{\"type\":\"fast_hands\",\"per_rank\":0.2}"));
        assertThrows(IllegalArgumentException.class,()->parse("{\"type\":\"fast_hands\",\"weapon\":\"minecraft:bow\",\"per_rank\":2.01}"));
        assertThrows(IllegalArgumentException.class,()->parse("{\"type\":\"fast_hands\",\"weapon\":\"minecraft:bow\",\"rank_values\":[0.2,0.4]}"));
    }
    @Test void animalCalmAndBreedAreIndependentAndFirstMatchIsNotFirstConfigured(){
        assertFalse(new InteractionPolicy.AnimalAction(false,false).eligible());
        assertTrue(new InteractionPolicy.AnimalAction(true,false).eligible());
        assertTrue(new InteractionPolicy.AnimalAction(false,true).eligible());
        assertTrue(new InteractionPolicy.AnimalAction(true,true).eligible());
        var p=path("{\"type\":\"animal_friendship\",\"target\":\"minecraft:cow\"},{\"type\":\"animal_friendship\",\"target\":\"minecraft:sheep\"}");
        var reg=new CapabilityRegistry<String>(id->false,e->{});
        reg.registerBuiltin("animal_friendship",new CapabilityRegistry.Capability<String,String>(){
            public String decode(Definition.Effect e){return InteractionPolicy.Friendship.decode(e).selector();}
            public String bind(String c){return c;}
        },"animal",CapabilityRegistry.Multiplicity.EACH);
        var compile=reg.beginCompilation();
        p.skills().getFirst().effects().forEach(compile::validate);
        var compiled=compile.finish();
        var live=new Live();
        var resolved=EffectResolution.resolve(EffectIndex.buildMulti(Map.of(p.id(),p),compiled::routesOfType).route("animal"),live,Active::new);
        var checked=new ArrayList<String>();boolean[] matched={false};
        compiled.dispatchLocated("animal",resolved,(selector,a)->{if(!matched[0]){checked.add(selector);matched[0]=selector.equals("minecraft:sheep");}});
        assertTrue(matched[0]);assertEquals(List.of("minecraft:cow","minecraft:sheep"),checked);
    }
    private record Active(String id,Definition.Effect effect,int rank) implements CapabilityRegistry.RankedEffect{}
    private static final class Live implements EffectResolution.Live{
        Track track=Track.empty().joinedAtRankOne(0).withSkill("fixture:skill",2,0);
        boolean path=true,activation=false,active=false,gate=true,sprint=true,sneak=false,empty=true,unarmored=true;
        int reads;
        boolean paused,suspended;
        public boolean powersSuspended(String id){return suspended;}
        public Track track(String id){reads++;return track;}
        public boolean pathEligible(String id){return path;}
        public boolean hasActivation(String p,String s){return activation;}
        public boolean activationActive(String p,String s){return s.equals("fixture:pause")?paused:active;}
        public boolean effectEligible(String p,String s,int i){return gate;}
        public boolean sprinting(){return sprint;}
        public boolean sneaking(){return sneak;}
        public boolean emptyHand(){return empty;}
        public boolean unarmored(){return unarmored;}
    }
    @Test void permanentQueriesSelectOnlyRequestedEffectBeforeAnyTrackReads(){
        var tree=path("""
            {"type":"permanent_buff","params":{"effect":"minecraft:speed","amplifier":4}},
            {"type":"permanent_buff","per_rank":1,"params":{"effect":"example:ward"}},
            {"type":"permanent_buff","params":{"effect":"example:ward","amplifier":2}}
            """);
        var index=EffectIndex.build(Map.of(tree.id(),tree),type->"route");
        var live=new Live();
        for(int i=0;i<10000;i++){
            var groups=index.permanentBuff(i%2==0?"pastel:calming":"minecraft:haste");
            assertTrue(EffectResolution.resolve(groups,live,Active::new).isEmpty());
        }
        assertEquals(0,live.reads);
        var grants=index.permanentBuff("example:ward");
        var active=EffectResolution.resolve(grants,live,Active::new);
        assertEquals(List.of(1,2),grants.getFirst().effects().stream().map(EffectIndex.Candidate::index).toList());
        assertEquals(2,active.stream().mapToInt(a->PermanentBuffSpec.amplifier(a.effect(),a.rank())).max().orElseThrow());
        assertEquals(1,live.reads);
        live.activation=true;
        assertTrue(EffectResolution.resolve(grants,live,Active::new).isEmpty());
        live.active=true;
        assertEquals(active,EffectResolution.resolve(grants,live,Active::new));
    }
    @Test void onlyEarnedWhitelistedMutationOwnersReachLiveChecks(){
        String id="example:ward";
        var policy=new HunterMutationPolicy(100,0,2,Set.of(),Set.of(id));
        var partial=HunterMutationState.empty().credit(id,4,99,100);
        var before=MutationLedger.empty().with("first",partial);
        assertFalse(before.hasUnlocked(id));
        var after=before.with("first",partial.credit(id,4,1,100))
            .with("second",HunterMutationState.empty().adminRank(id,2,2,100));
        var policies=Map.of("first",policy,"second",policy);
        assertFalse(after.hasUnlocked("pastel:calming"));
        assertEquals(-1,after.amplifier("pastel:calming",policies,path->fail("unrelated Path read")));
        assertEquals(-1,after.amplifier(id,Map.of(),path->fail("removed policy")));
        assertTrue(after.hasUnlocked(id));
        assertEquals(2,after.amplifier(id,policies,path->true));
        assertEquals(1,after.amplifier(id,policies,"second"::equals));
        assertEquals(-1,after.amplifier(id,policies,path->false));
    }
    @Test void temporarySuspensionKeepsEquipmentRulesAndRestoresPowers(){
        var tree=path("""
            {"type":"armor_lock"},{"type":"reserved_fist"},{"type":"water_vision"}
            """);
        var effects=EffectIndex.build(Map.of(tree.id(),tree),type->null).all();
        var live=new Live();
        var before=EffectResolution.resolve(effects,live,Active::new);
        assertEquals(3,before.size());
        live.suspended=true;
        var during=EffectResolution.resolve(effects,live,Active::new);
        assertEquals(Set.of("armor_lock","reserved_fist"),during.stream()
            .map(a->a.effect().type()).collect(java.util.stream.Collectors.toSet()));
        live.suspended=false;
        assertEquals(before,EffectResolution.resolve(effects,live,Active::new));
    }
    @Test void forcefulPalmKeepsItsBonusUntilDisabledAndRestoresOnlyWhileEligible() throws Exception {
        var file=TestFiles.processed("data/tyr_progression/tyr_progression/paths/monk.json");
        var tree=JsonParser.parseString(java.nio.file.Files.readString(file)).getAsJsonObject();
        String id="tyr_progression:classic/forceful_palm";
        var node=tree.getAsJsonArray("skills").asList().stream().map(e->e.getAsJsonObject())
                .filter(s->id.equals(s.get("id").getAsString())).findFirst().orElseThrow();
        var spec=ActivationSpec.read(node);
        var skill=path(node.getAsJsonArray("effects").get(0).toString());
        var effects=EffectIndex.build(Map.of(skill.id(),skill),type->"attr").route("attr");
        var live=new Live();
        live.activation=true;
        var state=spec.selection(null);
        for(int rank=1;rank<=2;rank++){
            live.track=live.track.withSkill("fixture:skill",rank,0);
            long now=rank*10L;
            live.active=state.active(now);
            var bonus=EffectResolution.resolve(effects,live,Active::new).getFirst();
            var contribution=AttributeProjectionPolicy.Config.decode(bonus.effect()).contribution(bonus.id(),bonus.rank());
            assertEquals("minecraft:generic.attack_knockback",contribution.attribute());
            assertEquals((double)rank,contribution.amount());
            state=spec.selection(state.request(spec,now).encode());
            live.active=state.active(now+1);
            assertTrue(EffectResolution.resolve(effects,live,Active::new).isEmpty());
            state=spec.selection(state.request(spec,now+1).encode());
            live.active=state.active(now+2);
            live.empty=false;
            assertTrue(EffectResolution.resolve(effects,live,Active::new).isEmpty());
            live.empty=true;live.unarmored=false;
            assertTrue(EffectResolution.resolve(effects,live,Active::new).isEmpty());
            live.unarmored=true;
            assertEquals(List.of(bonus),EffectResolution.resolve(effects,live,Active::new));
        }
    }
    @Test void liveConditionsAndRankChangesAreNeverCached(){
        var p=path("{\"type\":\"attribute\",\"attribute\":\"minecraft:generic.attack_damage\",\"rank_values\":[2,6],\"empty_hand\":true,\"unarmored\":true,\"params\":{\"requires_sprinting\":true,\"requires_not_sneaking\":true,\"requires_milestone\":\"fixture:ready\"}}");
        var index=EffectIndex.build(Map.of(p.id(),p),type->"attr");
        var l=new Live();
        // Missing milestone denies the effect without changing the index.
        assertTrue(EffectResolution.resolve(index.route("attr"),l,Active::new).isEmpty());
        l.track=l.track.complete("fixture:ready");
        assertEquals(6,EffectResolution.resolve(index.route("attr"),l,Active::new).getFirst().effect().amountPerRank()*2);
        l.empty=false;assertTrue(EffectResolution.resolve(index.route("attr"),l,Active::new).isEmpty());l.empty=true;
        l.unarmored=false;assertTrue(EffectResolution.resolve(index.route("attr"),l,Active::new).isEmpty());l.unarmored=true;
        l.sprint=false;assertTrue(EffectResolution.resolve(index.route("attr"),l,Active::new).isEmpty());l.sprint=true;
        l.sneak=true;assertTrue(EffectResolution.resolve(index.route("attr"),l,Active::new).isEmpty());l.sneak=false;
        l.gate=false;assertTrue(EffectResolution.resolve(index.route("attr"),l,Active::new).isEmpty());l.gate=true;
        l.track=l.track.withSkill("fixture:skill",1,0);
        var one=EffectResolution.resolve(index.route("attr"),l,Active::new).getFirst();
        assertEquals(1,one.rank());assertEquals(2,one.effect().amountPerRank());
        l.path=false;assertTrue(EffectResolution.resolve(index.route("attr"),l,Active::new).isEmpty());
        l.path=true;l.track=Track.empty();assertTrue(EffectResolution.resolve(index.route("attr"),l,Active::new).isEmpty());
    }
    @Test void pauseSwitchTradesMiningSpeedForKicksWithoutLosingHarvestTier(){
        var p=path("""
            {"type":"break_speed","target":"#minecraft:mineable/pickaxe","empty_hand":true,
             "per_rank":1,"params":{"paused_by":"fixture:pause"}},
            {"type":"harvest_tier","target":"#minecraft:mineable/pickaxe","tier":2},
            {"type":"flying_kick","target":"#fixture:hostiles","empty_hand":true,"per_rank":1,
             "params":{"requires_active":"fixture:pause"}}
            """);
        var index=EffectIndex.build(Map.of(p.id(),p),type->"actions");
        var live=new Live();
        var before=EffectResolution.resolve(index.all(),live,Active::new);
        assertEquals(List.of("break_speed","harvest_tier"),before.stream().map(a->a.effect().type()).toList());
        live.paused=true;
        var combat=EffectResolution.resolve(index.route("actions"),live,Active::new);
        assertEquals(List.of("harvest_tier","flying_kick"),combat.stream().map(a->a.effect().type()).toList());
        live.paused=false;
        assertEquals(before,EffectResolution.resolve(index.all(),live,Active::new));
    }
    @Test void activationAndPassiveEffectsRetainOriginalOrder(){
        var p=path("{\"type\":\"animal_friendship\"},{\"type\":\"animal_friendship\",\"params\":{\"passive\":true}}");
        var i=EffectIndex.build(Map.of(p.id(),p),type->"animal");var l=new Live();l.activation=true;
        var passive=EffectResolution.resolve(i.route("animal"),l,Active::new);
        assertEquals(1,passive.size());assertTrue(passive.getFirst().id().endsWith("/1"));
        l.active=true;
        assertEquals(List.of("fixture/path/fixture/skill/0","fixture/path/fixture/skill/1"),
            EffectResolution.resolve(i.route("animal"),l,Active::new).stream().map(Active::id).toList());
        l.track=l.track.withSkill("fixture:skill",0,0);
        assertTrue(EffectResolution.resolve(i.route("animal"),l,Active::new).isEmpty());
    }
    @Test void indexRouteDoesNotReadUnrelatedPlayerTracks(){
        var a=path("{\"type\":\"animal_friendship\"}");
        var b=new Definition.Path("fixture:other",a.exclusiveGroup(),a.rankXp(),a.pointsPerRank(),a.activities(),a.milestones(),
            path("{\"type\":\"fast_hands\",\"weapon\":\"minecraft:bow\"}").skills());
        var i=EffectIndex.build(Map.of(a.id(),a,b.id(),b),type->type.equals("animal_friendship")?"animal":"bow");
        var l=new Live();
        assertEquals(1,EffectResolution.resolve(i.route("animal"),l,Active::new).size());
        assertEquals(1,l.reads);
        assertTrue(EffectResolution.resolve(i.route("missing"),l,Active::new).isEmpty());
        assertEquals(1,l.reads);
    }
}
