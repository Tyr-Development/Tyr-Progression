package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.data.*;
import io.github.heatwaveqc.tyr.progression.foundation.AreaPolicy;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The shipping tree must extend, rather than regress, the accepted Classic baseline. */
class UnlimitedMonkRecoveryTest {
    private static final String CAPSTONE="tyr_progression:unlimited/grand_master_of_flowers";
    private static final String MONK="tyr_progression:monk";
    private static final String GRADUATION="tyr_progression:classic/unlimited_unlocked";
    private static JsonObject read(String path) throws Exception {
        return JsonParser.parseString(Files.readString(TestFiles.source(path))).getAsJsonObject();
    }
    @Test void elementalTrialsRequireGraduationAndCanBeEarnedInEitherOrder() throws Exception {
        var raw=read("src/main/resources/data/tyr_progression/tyr_progression/paths/monk.json");
        var path=TestPaths.read(MONK,raw);
        var classic=Track.empty().joinedAtRankOne(0);
        String thunder="tyr_progression:unlimited/thunder_trial",winter="tyr_progression:unlimited/winter_trial";
        for(var order:List.of(List.of(winter,thunder),List.of(thunder,winter))){
            var state=classic.complete(GRADUATION);
            for(String id:order){
                var trial=path.milestones().stream().filter(m->m.id().equals(id)).findFirst().orElseThrow();
                var signal=new Signal("observed_trial",id,Set.of());
                assertEquals(classic,ProgressionMath.collectMilestoneCriteria(path,classic,signal));
                state=ProgressionMath.collectMilestoneCriteria(path,state,signal);
                assertEquals(1,state.criterionCount(ProgressionMath.counterKey(id,0)));
                state=ProgressionMath.completeMilestone(state,trial);
            }
            assertTrue(state.completed(winter)&&state.completed(thunder));
        }
    }
    @Test void dragonVictoryProtectsAgainstFlightImpactsWithoutPurchases() throws Exception {
        var live=read("src/main/resources/data/tyr_progression/tyr_progression/paths/monk.json");
        var reward=live.getAsJsonArray("skills").asList().stream().map(JsonElement::getAsJsonObject)
            .filter(s->s.get("id").getAsString().equals("tyr_progression:classic/dragons_grace")).findFirst().orElseThrow();
        var skill=TestPaths.read(MONK,live).skill(reward.get("id").getAsString());
        assertEquals(List.of(1),skill.autoRanks());
        assertEquals(0,skill.baseCost());
        var gate=reward.getAsJsonObject("eligibility");
        assertEquals("advancement",gate.get("type").getAsString());
        assertEquals("minecraft:end/kill_dragon",gate.get("id").getAsString());
        var impact=skill.effects().stream().filter(f->f.type().equals("damage_multiplier")
            &&f.damageTag().equals("minecraft:fly_into_wall")).findFirst().orElseThrow();
        assertEquals(1.0,impact.amountPerRank());
    }
    @Test void recoveredRuntimeTreeParsesWithoutReplacingClassicOrInventingRanks() throws Exception {
        var live=read("src/main/resources/data/tyr_progression/tyr_progression/paths/monk.json");
        var classic=read("design/tree-drafts/classic-monk-v1/monk.json");
        // #77 adds water clarity to the same free Deep Breath reward, without changing its receipt.
        var expectedBreath=classic.getAsJsonArray("skills").asList().stream().map(JsonElement::getAsJsonObject)
            .filter(s->s.get("id").getAsString().equals("tyr_progression:classic/water_breathing")).findFirst().orElseThrow();
        var breath=live.getAsJsonArray("skills").asList().stream().map(JsonElement::getAsJsonObject)
            .filter(s->s.get("id").equals(expectedBreath.get("id"))).findFirst().orElseThrow();
        expectedBreath.add("description",breath.get("description"));
        var clarity=new JsonObject();
        clarity.addProperty("type","water_vision");
        expectedBreath.getAsJsonArray("effects").add(clarity);
        var donor=read("design/migration-inputs/tmm-874/design/tree-drafts/unlimited-monk-v1/martial-candidate.json");
        // #85 and #169 share one switch between mining bonuses and kick launches.
        String pause="tyr_progression:classic/pause_hand_mining";
        for(var tree:List.of(classic,donor)){
            for(var entry:tree.getAsJsonArray("skills")){
                var skill=entry.getAsJsonObject();
                if(!skill.has("effects"))continue;
                // #110 mirrors the existing Goety discount and Iron spell-power schedules.
                String id=skill.get("id").getAsString();
                if(id.equals("tyr_progression:classic/forceful_palm"))
                    skill.add("activation",JsonParser.parseString("""
                        {"mode":"toggle","default_on":true}
                        """));
                boolean thrift=id.equals("tyr_progression:classic/inner_thrift")||id.equals("tyr_progression:unlimited/perfect_efficiency");
                if(thrift||id.equals("tyr_progression:classic/inner_potency")||id.equals("tyr_progression:unlimited/transcendent_potency")){
                    var effects=skill.getAsJsonArray("effects");
                    var roots=effects.asList().stream().map(JsonElement::getAsJsonObject)
                        .filter(e->e.has("attribute")&&e.get("attribute").getAsString().equals(
                            thrift?"goety:soul_discount":"irons_spellbooks:spell_power")).findFirst().orElseThrow().deepCopy();
                    roots.remove("attribute");
                    roots.remove("operation");
                    roots.addProperty("type",thrift?"magic_cost_discount":"magic_potency");
                    roots.addProperty("target","rootsclassic:terra");
                    effects.add(roots);
                    if(thrift){
                        for(String source:List.of("ars_nouveau:spell","irons_spellbooks:spell","psi:cad_cast","botania:tool","hexcasting:media","mahoutsukai:scroll")){
                            var quote=roots.deepCopy();
                            quote.addProperty("target",source);
                            effects.add(quote);
                        }
                    }else{
                        var psi=effects.asList().stream().map(JsonElement::getAsJsonObject)
                            .filter(e->e.has("attribute")&&"irons_spellbooks:spell_power".equals(e.get("attribute").getAsString()))
                            .findFirst().orElseThrow().deepCopy();
                        psi.addProperty("attribute","psitweaks:spell_damage_factor");
                        effects.add(psi);
                    }
                }
                String staffStat=switch(id.substring(id.lastIndexOf('/')+1)){
                    case "inner_reservoir","boundless_reservoir" -> "charge_capacity";
                    case "inner_wellspring","eternal_wellspring" -> "charge_recovery_rate";
                    case "inner_potency","transcendent_potency" -> "arcane_resonance";
                    default -> "";
                };
                if(!staffStat.isEmpty()){
                    var effect=new JsonObject();
                    effect.addProperty("type","attribute");
                    effect.addProperty("attribute","malum:"+staffStat);
                    effect.addProperty("operation",staffStat.equals("charge_capacity")?"add_multiplied_base":"add_value");
                    effect.addProperty("unarmored",true);
                    if(id.contains("unlimited/"))effect.addProperty("per_rank",staffStat.equals("arcane_resonance")?.05:.025);
                    else effect.add("rank_values",JsonParser.parseString("[0.2,0.4,0.6,0.8,1]"));
                    skill.getAsJsonArray("effects").add(effect);
                    if (tree==classic && !staffStat.equals("arcane_resonance")) {
                        var dragon=effect.deepCopy();
                        if (staffStat.equals("charge_capacity")) {
                            dragon.remove("attribute");
                            dragon.remove("operation");
                            dragon.addProperty("type","magic_resource_capacity");
                            dragon.addProperty("target","dragonsurvival:personal_mana");
                        } else {
                            dragon.addProperty("attribute","dragonsurvival:mana_regeneration");
                            dragon.addProperty("operation","add_multiplied_base");
                        }
                        skill.getAsJsonArray("effects").add(dragon);
                        var botania=effect.deepCopy();
                        botania.remove("attribute");
                        botania.remove("operation");
                        botania.addProperty("type",staffStat.equals("charge_capacity")?"magic_resource_capacity":"magic_resource_recovery");
                        botania.addProperty("target","botania:personal_mana");
                        skill.getAsJsonArray("effects").add(botania);
                    }
                }
                var additions=new com.google.gson.JsonArray();
                for(var element:skill.getAsJsonArray("effects")){
                    var fx=element.getAsJsonObject();
                    if(!fx.has("target"))continue;
                    String target=fx.get("target").getAsString();
                    String type=fx.get("type").getAsString();
                    if(target.equals("mahoutsukai:scroll") || target.equals("rootsclassic:terra") && type.equals("magic_potency")
                            || target.equals("voidscape:spell_tome")){
                        var copy=fx.deepCopy();
                        copy.addProperty("target",type.equals("magic_cast_time_reduction")?"rootsclassic:terra":"thaumaturge:focus");
                        additions.add(copy);
                        if (tree==classic && !type.equals("magic_cast_time_reduction")) {
                            var dragon=copy.deepCopy();
                            if (type.equals("magic_potency")) {
                                dragon.remove("target");
                                dragon.addProperty("type","attribute");
                                dragon.addProperty("attribute","dragonsurvival:dragon_ability_damage");
                                dragon.addProperty("operation","add_value");
                            } else dragon.addProperty("target","dragonsurvival:ability");
                            additions.add(dragon);
                        }
                        if (!type.equals("magic_cooldown_reduction")) {
                            var wand=copy.deepCopy();
                            wand.addProperty("target","forbidden_arcanus:magic_wand");
                            additions.add(wand);
                        }
                        // Personal casting gear uses the same approved curves.
                        var ember=copy.deepCopy();
                        ember.addProperty("target","embers:personal");
                        additions.add(ember);
                        if (type.equals("magic_potency") || type.equals("magic_cast_time_reduction")) {
                            var staff=copy.deepCopy();
                            staff.addProperty("target","malum:staff");
                            additions.add(staff);
                        }
                        if (type.equals("magic_cost_discount")) {
                            for (String source:List.of("pastel:ink","evilcraft:carried_blood","mahoutsukai:staff","primalmagick:wand")) {
                                var tool=copy.deepCopy();
                                tool.addProperty("target",source);
                                additions.add(tool);
                            }
                        }
                        if (tree==classic && !type.equals("magic_cooldown_reduction")) {
                            var chants=type.equals("magic_potency")
                                ? List.of("eidolon_repraised:heal","scriptor:personal_spell")
                                : List.of("eidolon_repraised:chant");
                            for (String name:chants) {
                                var chant=copy.deepCopy();
                                chant.addProperty("target",name);
                                additions.add(chant);
                            }
                        }
                    }
                }
                skill.getAsJsonArray("effects").addAll(additions);
                for(var element:skill.getAsJsonArray("effects")){
                    var fx=element.getAsJsonObject();
                    // #227 widens the earned loot effect only. Training retains its own selectors.
                    if(fx.get("type").getAsString().equals("virtual_looting")){
                        fx.addProperty("target","*");
                        fx.getAsJsonObject("params").addProperty("direct_melee",true);
                        fx.getAsJsonObject("params").addProperty("unarmed_spell",true);
                        skill.addProperty("description",id.endsWith("/reaping_palm")
                            ?"Gain one Looting level per rank on direct fist kills and verified personal spell kills while unarmed. Each creature’s loot table decides which drops benefit."
                            :"Add one Looting level per rank to Reaping Palm, up to Looting X on eligible fist and unarmed personal spell kills.");
                    }
                    if(fx.get("type").getAsString().equals("flying_kick"))
                        fx.getAsJsonObject("params").addProperty("requires_active",pause);
                    if(!Set.of("break_speed","vein_mining","radial_mining").contains(fx.get("type").getAsString()))continue;
                    if(!fx.has("params"))fx.add("params",new JsonObject());
                    fx.getAsJsonObject("params").addProperty("paused_by",pause);
                }
            }
        }
        var projection=live.deepCopy();
        var liveSkills=live.getAsJsonArray("skills");
        var liveMilestones=live.getAsJsonArray("milestones");
        // New rewards can sit beside related skills without displacing the Classic baseline.
        for(String section:List.of("skills","milestones")){
            var entries=new HashMap<String,JsonElement>();
            for(var entry:live.getAsJsonArray(section))
                assertNull(entries.put(entry.getAsJsonObject().get("id").getAsString(),entry));
            for(var entry:classic.getAsJsonArray(section)){
                var expected=entry.getAsJsonObject();
                var actual=entries.get(expected.get("id").getAsString()).getAsJsonObject().deepCopy();
                if(expected.get("id").getAsString().equals("tyr_progression:classic/purification")){
                    var activation=io.github.heatwaveqc.tyr.progression.data.ActivationSpec.read(actual);
                    assertTrue(activation.defaultOn());
                    assertEquals("toggle",activation.mode());
                    assertTrue(actual.get("description").getAsString().contains("Eyes Adjusted"));
                    actual.remove("activation");
                    actual.add("description",expected.get("description"));
                }
                if(section.equals("skills") && expected.get("base_cost").getAsInt()>0){
                    assertTrue(actual.remove("mastery_rank").getAsBoolean());
                    assertEquals(expected.get("max_rank").getAsInt(),actual.remove("auto_achievements").getAsJsonArray().size());
                    assertEquals(0,actual.get("base_cost").getAsInt());
                    actual.add("base_cost",expected.get("base_cost"));
                    if(expected.get("id").getAsString().endsWith("/flying_kick")){
                        var params=actual.getAsJsonArray("effects").get(0).getAsJsonObject().getAsJsonObject("params");
                        assertEquals(0,params.get("base_radius").getAsInt());
                        params.addProperty("base_radius",2);
                        actual.add("description",expected.get("description"));
                    }
                }
                assertEquals(entry,actual);
            }
            for(var entry:donor.getAsJsonArray(section))
                assertTrue(entries.containsKey(entry.getAsJsonObject().get("id").getAsString()));
        }
        projection.add("skills",classic.get("skills"));
        projection.add("milestones",classic.get("milestones"));
        projection.remove("advancement_criterion_grants");
        assertEquals(new com.google.gson.JsonPrimitive(true),projection.remove("profession"));
        for(String key:List.of("training_mxp","unified_mxp_sources")){
            classic.remove(key);
            projection.remove(key);
        }
        for(var lane:projection.getAsJsonArray("challenge_hud")){
            var row=lane.getAsJsonObject();
            if(List.of("journey","magic").contains(row.get("id").getAsString()))
                assertEquals(new com.google.gson.JsonPrimitive(true),row.remove("guided"));
        }
        assertEquals(classic,projection);
        assertEquals(donor.get("advancement_criterion_grants"),live.get("advancement_criterion_grants"));
        var authored=new HashMap<String,JsonObject>();
        for(var e:donor.getAsJsonArray("skills")){
            var s=e.getAsJsonObject();
            authored.put(s.get("id").getAsString(),s);
        }
        var expanded=HarvestGeneration.expand(MONK,live,(i,b)->ClassicMonkCandidateTest.vanillaSurvey());
        var path=PathJson.read(MONK,TestPaths.project(expanded.path()));
        var control=liveSkills.asList().stream().map(JsonElement::getAsJsonObject)
            .filter(s->pause.equals(s.get("id").getAsString())).findFirst().orElseThrow();
        assertEquals(List.of(1),path.skill(pause).autoRanks());
        assertEquals("toggle",ActivationSpec.read(control).mode());
        ChallengeHudSpec.parse(expanded.path(),path);
        ObservedTrialSpec.parse(expanded.path(),path);
        TimedEnrollment.parse(expanded.path());
        // Optional cross-mod deeds must not become required graduation receipts or paid ranks.
        for(String key:List.of("soul_shattering_palm","crystallizing_palm")){
            var id="tyr_progression:classic/"+key;
            var node=liveSkills.asList().stream().map(JsonElement::getAsJsonObject)
                .filter(s->id.equals(s.get("id").getAsString())).findFirst().orElseThrow();
            assertEquals(0,node.get("base_cost").getAsInt());
            assertEquals(1,node.get("max_rank").getAsInt());
            assertEquals(id+"_deed",node.getAsJsonArray("auto_achievements").get(0).getAsString());
            assertFalse(live.get("mastery_completion").toString().contains(id));
            boolean crystal=key.equals("crystallizing_palm");
            assertEquals(crystal,node.has("activation"));
            if(crystal)assertEquals("toggle",node.getAsJsonObject("activation").get("mode").getAsString());
            var effect=node.getAsJsonArray("effects").get(0).getAsJsonObject();
            assertEquals(crystal?"eidolon_soul_harvest":"malum_soul_harvest",effect.get("type").getAsString());
            assertEquals("fist",effect.getAsJsonObject("params").get("attack_mode").getAsString());
            var deed=liveMilestones.asList().stream().map(JsonElement::getAsJsonObject)
                .filter(m->(id+"_deed").equals(m.get("id").getAsString())).findFirst().orElseThrow();
            assertEquals(0,deed.get("xp").getAsInt());
            assertEquals(0,deed.get("points").getAsInt());
            if(!crystal){
                var expected=new java.util.HashSet<String>();
                for(String item:io.github.heatwaveqc.tyr.progression.foundation.SoulHarvestPolicy.SPIRITS){
                    var signal=io.github.heatwaveqc.tyr.progression.foundation.SoulHarvestPolicy.combatSignal(item);
                    if(!signal.isEmpty())expected.add(signal);
                }
                assertEquals(8,expected.size());
                for(var entry:deed.getAsJsonArray("criteria")){
                    var c=entry.getAsJsonObject();
                    assertEquals("external",c.get("event").getAsString());
                    assertTrue(expected.remove(c.get("target").getAsString()));
                    assertEquals(5,c.get("count").getAsInt());
                }
                assertTrue(expected.isEmpty());
                continue;
            }
            assertEquals(1,deed.getAsJsonArray("criteria").size());
            var criterion=deed.getAsJsonArray("criteria").get(0).getAsJsonObject();
            assertEquals("external",criterion.get("event").getAsString());
            assertEquals("tyr_progression:eidolon_crystal_five",
                criterion.get("target").getAsString());
            assertEquals(1,criterion.get("count").getAsInt());
        }
        assertEquals(4,RankPurchaseSpec.grants(live).size());
        int purchased=0;
        var choices=new HashMap<String,Integer>();
        for(var e:liveSkills){
            var s=e.getAsJsonObject();
            String id=s.get("id").getAsString();
            assertNotNull(path.skill(id));
            PresentationSpec.parse(s);
            if(s.get("phase").getAsString().equals("unlimited")){
                var mechanical=s.deepCopy();
                if(id.equals(CAPSTONE)){
                    assertEquals("capstone",PresentationSpec.parse(s).role());
                    mechanical.remove("presentation_role");
                }
                var expected=authored.get(id);
                if(id.endsWith("/perfect_metabolism")){
                    assertTrue(mechanical.get("description").getAsString().contains("Works with a bound Elixir"));
                    mechanical.add("description",expected.get("description"));
                }
                if(id.endsWith("/heavenly_kick"))mechanical.add("description",expected.get("description"));
                if(id.equals("tyr_progression:unlimited/resonant_palm")||id.equals("tyr_progression:unlimited/shattering_palm")){
                    // #103 changes the crouch controls and text. #124 and #128 allow consecutive areas and veins.
                    expected=expected.deepCopy();
                    expected.remove("description");
                    mechanical.remove("description");
                    var params=expected.getAsJsonArray("effects").get(0).getAsJsonObject().getAsJsonObject("params");
                    params.addProperty("sneak_only",false);
                    params.addProperty("requires_not_sneaking",true);
                    params.addProperty("cooldown_ticks",0);
                    if(id.endsWith("/resonant_palm"))params.addProperty("diagonals",true);
                    else {
                        params.remove("hardness_multiplier");
                        params.addProperty("limit_hardness",false);
                    }
                }
                if(id.equals("tyr_progression:unlimited/perfect_efficiency")||id.equals("tyr_progression:unlimited/transcendent_potency")){
                    expected=expected.deepCopy();
                    expected.remove("description");
                    mechanical.remove("description");
                }
                if(id.equals("tyr_progression:unlimited/gathering_aura")){
                    // #104 replaces linear attraction with increasing direct pickup radii.
                    expected=expected.deepCopy();
                    expected.remove("description");
                    mechanical.remove("description");
                    var original=expected.getAsJsonArray("effects").get(0).getAsJsonObject();
                    original.remove("per_rank");
                    original.getAsJsonObject("params").addProperty("direct_pickup",true);
                    mechanical.getAsJsonArray("effects").get(0).getAsJsonObject().remove("rank_values");
                    var aura=path.skill(id).effects().get(0);
                    double previous=0;
                    for(int rank=1;rank<=10;rank++){
                        var magnet=AreaPolicy.Magnet.decode(aura.atRank(rank));
                        assertTrue(magnet.directPickup()&&magnet.radius(rank)>previous);
                        previous=magnet.radius(rank);
                        if(rank==1)assertEquals(5,previous);
                    }
                    assertEquals(15,previous);
                }
                assertEquals(expected,mechanical,"Do not silently change donor balance or gates");
                if(s.get("base_cost").getAsInt()>0){
                    assertTrue(s.getAsJsonArray("requires_milestones").asList().stream()
                        .anyMatch(m->m.getAsString().equals(GRADUATION)));
                    assertEquals(s.get("max_rank").getAsInt(),RankPurchaseSpec.gates(s,s.get("max_rank").getAsInt()).size());
                }
            }
            if(s.get("base_cost").getAsInt()==0)continue;
            assertEquals(1,s.get("base_cost").getAsInt());
            assertEquals(0,s.get("step_cost").getAsInt());
            int ranks=s.get("max_rank").getAsInt();
            if(s.has("choice_group"))choices.merge(s.get("choice_group").getAsString(),ranks,Math::max);
            else purchased+=ranks;
        }
        assertEquals(1,choices.size());
        assertEquals(1001,125+purchased+choices.values().stream().mapToInt(Integer::intValue).sum());
    }
    /** Source-level reachability, conditional on earned Classic mastery, free deeds and
     * genuine native tier combat criteria. This is not a runtime advancement test. */
    @Test void allElementalChoicesReachEveryRealmAndCapstoneWithoutCircularGates() throws Exception {
        var live=read("src/main/resources/data/tyr_progression/tyr_progression/paths/monk.json");
        var skills=live.getAsJsonArray("skills").asList().stream().map(JsonElement::getAsJsonObject).toList();
        var choices=skills.stream().filter(s->s.has("choice_group")).toList();
        assertEquals(3,choices.size());
        var grants=RankPurchaseSpec.grants(live);
        var tiers=List.of("frontier","ascent","summit","pinnacle");
        var expected=List.of(396,623,831,1000);
        for(var choice:choices){
            var ranks=new HashMap<String,Integer>();
            int invested=0;
            for(var s:skills){
                if(s.get("phase").getAsString().equals("classic")||s.get("base_cost").getAsInt()==0){
                    int max=s.get("max_rank").getAsInt();
                    ranks.put(s.get("id").getAsString(),max);
                    if(s.has("mastery_rank") && s.get("mastery_rank").getAsBoolean())invested+=max;
                }
            }
            assertEquals(125,invested);
            var unlocked=new HashSet<String>();
            String selected=choice.get("id").getAsString();
            for(int i=0;i<tiers.size();i++){
                String tier="apotheosis:progression/"+tiers.get(i);
                var grant=grants.stream().filter(g->g.advancement().equals(tier)).findFirst().orElseThrow();
                assertTrue(satisfied(grant.when().getAsJsonObject(),ranks,unlocked,invested,false),
                    "Mastery alternative must be reachable before unlocking "+tier);
                unlocked.add(tier); // assumes the separate native combat requirements are met
                invested=buyReachable(skills,ranks,unlocked,invested,selected,false);
                assertEquals(expected.get(i).intValue(),invested,tier+" / "+selected);
                assertEquals(0,ranks.getOrDefault(CAPSTONE,0).intValue());
            }
            assertEquals(1001,buyReachable(skills,ranks,unlocked,invested,selected,true));
            assertEquals(1,ranks.get(CAPSTONE).intValue());
            for(var other:choices){
                String id=other.get("id").getAsString();
                assertEquals(id.equals(selected)?10:0,ranks.getOrDefault(id,0).intValue());
            }
        }
    }

    private static int buyReachable(List<JsonObject> skills,Map<String,Integer> ranks,
            Set<String> unlocked,int invested,String selected,boolean boss){
        boolean changed;
        do {
            changed=false;
            for(var s:skills){
                String id=s.get("id").getAsString();
                int rank=ranks.getOrDefault(id,0);
                if(!s.get("phase").getAsString().equals("unlimited")||s.get("base_cost").getAsInt()==0
                        ||rank>=s.get("max_rank").getAsInt()||(s.has("choice_group")&&!id.equals(selected)))continue;
                if(s.has("requires_skills")&&s.getAsJsonArray("requires_skills").asList().stream()
                        .anyMatch(x->ranks.getOrDefault(x.getAsString(),0)==0))continue;
                if(s.has("requires_milestones"))assertTrue(s.getAsJsonArray("requires_milestones").asList()
                        .stream().allMatch(x->x.getAsString().equals(GRADUATION)));
                if(invested<s.getAsJsonArray("rank_invested_requirements").get(rank).getAsInt())continue;
                if(!satisfied(s.getAsJsonArray("rank_purchase_when").get(rank).getAsJsonObject()
                        .getAsJsonObject("when"),ranks,unlocked,invested,boss))continue;
                ranks.put(id,rank+1);
                invested++;
                changed=true;
            }
        }while(changed);
        return invested;
    }

    private static boolean satisfied(JsonObject c,Map<String,Integer> ranks,Set<String> unlocked,
            int invested,boolean boss){
        return switch(c.get("type").getAsString()){
            case "and" -> c.getAsJsonArray("conditions").asList().stream().allMatch(
                    x->satisfied(x.getAsJsonObject(),ranks,unlocked,invested,boss));
            case "milestone" -> {
                assertEquals(MONK,c.get("path").getAsString());
                assertEquals(GRADUATION,c.get("id").getAsString());
                yield true;
            }
            case "advancement" -> unlocked.contains(c.get("id").getAsString());
            case "invested_ranks" -> {
                assertEquals(MONK,c.get("path").getAsString());
                yield invested>=c.get("minimum").getAsInt();
            }
            case "skill_rank" -> {
                assertEquals(MONK,c.get("path").getAsString());
                yield ranks.getOrDefault(c.get("id").getAsString(),0)>=c.get("minimum").getAsInt();
            }
            case "reward_receipt" -> {
                assertEquals("tyr_progression:mxp",c.get("system").getAsString());
                assertEquals("tyr_progression:boss",c.get("source").getAsString());
                assertEquals("boss:draconicevolution:draconic_guardian",c.get("completion").getAsString());
                yield boss;
            }
            default -> throw new AssertionError("Unmodeled purchase gate: "+c);
        };
    }

}
