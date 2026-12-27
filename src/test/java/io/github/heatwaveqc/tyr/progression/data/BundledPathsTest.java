package io.github.heatwaveqc.tyr.progression.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.TestFiles;
import io.github.heatwaveqc.tyr.progression.core.IdentityRules;
import io.github.heatwaveqc.tyr.progression.core.ChannelEngine;
import io.github.heatwaveqc.tyr.progression.core.ExperienceEconomy;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Track;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.model.XpChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Validate shipped configs together, including shared definitions and legal build budgets. */
class BundledPathsTest {
    static final String NS="tyr_progression:";
    static final Path DATA=TestFiles.processed("data/tyr_progression/tyr_progression");
    @TempDir Path directory;

    static JsonObject resource(Path file) throws Exception {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }
    static JsonObject catalog() throws Exception {
        var catalog=resource(DATA.resolve("skill_catalog.json"));
        try(var files=Files.list(DATA.resolve("skill_catalog"))){
            for(var file:files.toList())PathAssembly.include(catalog,resource(file));
        }
        return catalog;
    }
    @Test void priorScholarPaymentsCoverOnlyTheirOwnSteps() throws Exception {
        String path=NS+"scholar",skill=path+"/comparative_magic";
        var source=PathAssembly.configured(directory,catalog()).get(path);
        var systems=ChannelConfig.definitions(Map.of(),1.02);
        var tree=PathJson.read(path,ChannelConfig.treeInput(source,systems));
        var config=ChannelConfig.bind(systems,Map.of(path,tree),Map.of(path,source));
        var deeds=config.achievements().get(new ChannelConfig.SkillKey(path,skill));
        var payment=new ExperienceEconomy.PaidRank(path,skill,NS+"mxp",1);
        var economy=new ExperienceEconomy.Ledger(Map.of(),List.of(payment,payment),Set.of(),Set.of(),Set.of());
        var track=Track.empty().joinedAtRankOne(0).complete(deeds.get(2));
        var ledger=new Ledger(Map.of(path,track),Map.of(),Map.of(),economy);
        assertEquals(3,ChannelEngine.investedRanks(ledger,path,config));
        assertEquals(3,ChannelEngine.investedRanks(ledger.with(path,track.complete(deeds.getFirst())),path,config));
        assertEquals(1,ChannelEngine.investedRanks(new Ledger(ledger.paths()),path,config));
    }

    @Test void shippedTreesAndAlternativesBalance() throws Exception {
        var raw=PathAssembly.configured(directory,catalog());
        assertEquals(24,raw.size());
        var systems=ChannelConfig.definitions(Map.of(),1.02);
        var trees=new HashMap<String,Definition.Path>();
        for(var entry:raw.entrySet()){
            var source=entry.getValue();
            if(!source.has("skills"))continue;
            String id=entry.getKey();
            var tree=PathJson.read(id,ChannelConfig.treeInput(source,systems));
            trees.put(id,tree);
            var lanes=new HashMap<String,Integer>();
            for(var el:source.getAsJsonArray("skills")){
                var skill=el.getAsJsonObject();
                int cost=skill.get("base_cost").getAsInt()*skill.get("max_rank").getAsInt();
                lanes.merge(skill.get("lane").getAsString(),cost,Integer::sum);
            }
            if(id.equals(NS+"sapient_slime")){
                assertEquals(Map.of("Body",35,"Colony",35,"Green",30,"Magma",30,"Blood",30),lanes);
                for(String color:List.of("Green","Magma","Blood"))
                    assertEquals(100,lanes.get("Body")+lanes.get("Colony")+lanes.get(color));
            }else if(id.equals(NS+"spawn")){
                assertEquals(Map.of("Shared trunk",50,"Major organs",80,"Minor organs",80),lanes);
                var major=tree.skills().subList(10,18);
                var minor=tree.skills().subList(18,26);
                int sets=0;
                for(int i=0;i<8;i++)for(int j=i+1;j<8;j++)
                    for(int a=0;a<8;a++)for(int b=a+1;b<8;b++)for(int c=b+1;c<8;c++){
                        int cost=lanes.get("Shared trunk");
                        for(var organ:List.of(major.get(i),major.get(j),minor.get(a),minor.get(b),minor.get(c)))
                            cost+=organ.maxRank()*organ.baseCost();
                        assertEquals(100,cost);
                        sets++;
                    }
                assertEquals(1568,sets);
            }else if(id.equals(NS+"scholar")){
                assertEquals(95,lanes.values().stream().mapToInt(Integer::intValue).sum());
                var study=source.getAsJsonArray("skills").asList().stream().map(JsonElement::getAsJsonObject)
                    .filter(s->s.get("id").getAsString().equals(id+"/comparative_magic")).findFirst().orElseThrow();
                assertEquals(0,study.get("base_cost").getAsInt());
                assertTrue(study.get("mastery_rank").getAsBoolean());
                assertEquals(study.get("id"),study.get("legacy_paid_skill"));
                assertEquals(5,study.getAsJsonArray("auto_achievements").size());
                var potency=resource(DATA.resolve("paths/core.json")).getAsJsonArray("skills").asList().stream()
                    .map(JsonElement::getAsJsonObject).filter(s->s.get("id").getAsString().equals(NS+"tmm_magic_potency_1"))
                    .findFirst().orElseThrow();
                assertEquals(potency.get("effects"),study.get("effects"));
            }else assertEquals(100,lanes.values().stream().mapToInt(i->i).sum(),id);
        }
        assertEquals(16,trees.size());
        var config=ChannelConfig.bind(systems,trees,raw);
        String event=NS+"grove_hand_harvest";
        var dryad=config.subscribed(event,(NS+"dryad")::equals);
        var fae=config.subscribed(event,(NS+"hearth_fae")::equals);
        assertNotNull(dryad);
        assertEquals(dryad,fae);
        assertNull(config.subscribed(event,id->false));
        assertEquals(dryad,config.subscribed(event,id->true));
        var sources=List.of(dryad,fae).stream().map(e->new XpSourceRouting.Candidate(
            e.systemId(),event,e.receipt("farm"),e.nominal(),false)).toList();
        assertEquals(1,XpSourceRouting.empty().normalize(sources).size());
        assertTrue(UnifiedMxpSource.parse(resource(DATA.resolve("paths/monk.json")),systems).isEmpty());
        var legacy=new UnifiedMxpSource(NS+"mxp",NS+"monk_advancement","advancement","*",java.math.BigDecimal.valueOf(100),true);
        assertEquals(legacy.firstCompletionKey(NS+"monk","test:a"),legacy.receipt("test:a"));
        assertNotEquals(legacy.receipt("test:a"),legacy.receipt("test:b"));
        var chapter=config.unifiedSources().get(NS+"scholar").stream()
            .filter(a->a.event().equals("advancement")).findFirst().orElseThrow();
        assertTrue(legacy.sameReward(chapter));
        assertFalse(legacy.sameReward(new UnifiedMxpSource(chapter.systemId(),chapter.category(),chapter.event(),
            chapter.selector(),java.math.BigDecimal.ONE,true)));
        for (String id : List.of("witchery:cauldron", "botania:main/elf_lexicon_pickup", "botania:challenge/thor_ring")) {
            var signal=new io.github.heatwaveqc.tyr.progression.core.Signal("advancement",id,
                io.github.heatwaveqc.tyr.progression.runtime.paths.domestic.DomesticRules.advancementTags(id));
            assertEquals(!id.contains("challenge"),signal.matches(chapter.event(),chapter.selector()));
            assertEquals(legacy.receipt(id),chapter.receipt(id));
        }
    }
    @Test void serverOverrideReplacesOnlyTheNamedTreeAndRejectsBadReferences() throws Exception {
        var catalog=catalog();
        var override=directory.resolve("override.toml");
        Files.writeString(override,PathAssemblyTest.template());
        var paths=PathAssembly.configured(directory,catalog);
        assertEquals(24,paths.size());
        assertEquals(4,paths.get(NS+"scholar").getAsJsonArray("skills").size());
        Files.writeString(override,PathAssemblyTest.template().replace("sneak_speed","bad_key"));
        assertThrows(IllegalArgumentException.class,()->PathAssembly.configured(directory,catalog));
        assertThrows(IllegalArgumentException.class,()->PathAssembly.include(catalog,resource(DATA.resolve("skill_catalog/dryad.json"))));
    }
    @Test void forgeTreesBindTheirRitesAndRequireExplicitWholeSets() throws Exception {
        var raw=PathAssembly.configured(directory,catalog());
        var policy=IdentityRules.read(resource(DATA.resolve("combinations.json")));
        var forge=Set.of("dwarf","golem","smith");

        for (String name:forge) {
            String id=NS+name;
            var source=raw.get(id);
            assertEquals(name.equals("smith"),source.has("profession") && source.get("profession").getAsBoolean());
            assertEquals("manual",source.get("enrollment").getAsString());
            var entry=source.getAsJsonObject("entry_when").getAsJsonArray("conditions");
            assertEquals(1,entry.size());
            assertEquals(id+"_rite",entry.get(0).getAsJsonObject().get("id").getAsString());
            var skills=source.getAsJsonArray("skills");
            assertEquals(11,skills.size());
            for (int i=0;i<skills.size();i++) {
                var row=skills.get(i).getAsJsonObject();
                assertEquals(i==0 ? 0 : 1,row.get("base_cost").getAsInt());
                assertEquals(i==0 ? 1 : 10,row.get("max_rank").getAsInt());
                assertFalse(row.getAsJsonArray("effects").isEmpty());
                assertEquals(i==0,row.has("auto_achievements"));
            }
            assertTrue(policy.identities().contains(name));
            assertTrue(policy.permits(Set.of(),name,""));
            var others=new HashSet<>(forge);
            others.remove(name);
            assertTrue(policy.permits(others,name,""));
        }
        for (var id:Set.of("golem","monk","hunter")) {
            var held=new HashSet<>(Set.of("golem","monk","hunter"));
            held.remove(id);
            assertFalse(policy.permits(held,id,""));
        }
        assertFalse(policy.permits(Set.of("dwarf"),"werewolf",""));
        assertFalse(policy.permits(Set.of("smith"),"bare_zerker",""));
        assertFalse(policy.permits(Set.of("smith","golem","dwarf"),"gilded",""));
    }

    @Test void everyApprovedGroupHasALegalRouteAndExceptionsAreDirectional() throws Exception {
        var policy=IdentityRules.read(resource(DATA.resolve("combinations.json")));
        var reached=new HashSet<Set<String>>();
        reached.add(Set.of());
        for(int n=1;n<=4;n++)for(var held:List.copyOf(reached)){
            if(held.size()!=n-1)continue;
            for(String id:policy.identities())if(policy.permits(held,id,"")){
                var plus=new HashSet<>(held);plus.add(id);reached.add(plus);
            }
        }
        for(var group:policy.combinations())assertTrue(reached.contains(group),group.toString());
        assertFalse(policy.permits(Set.of("spawn"),"sea_dragon",""));
        assertTrue(policy.permits(Set.of("sea_dragon"),"spawn",""));
        assertFalse(policy.permits(Set.of("goety_lich"),"hunter",""));
        assertTrue(policy.permits(Set.of("hunter"),"goety_lich",""));
        assertFalse(policy.permits(Set.of("gilded"),"scholar",""));
        assertTrue(policy.permits(Set.of("goety_lich","forbidden_magic_lich","gilded"),"scholar",""));
        assertFalse(policy.permits(Set.of("gilded","bare_zerker"),"pixie",""));
        assertTrue(policy.permits(Set.of("gilded","pixie"),"bare_zerker",""));
        assertFalse(policy.permits(Set.of("sapient_slime"),"dryad","magma"));
        assertFalse(policy.permits(Set.of("monk"),"ronin",""));
        assertFalse(policy.permits(Set.of("hunter","scholar"),"werewolf",""));
        assertTrue(policy.permits(Set.of("hunter","monk"),"scholar",""));
    }
}
