package io.github.heatwaveqc.tyr.progression.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Protect the five magic fundamentals and Expanded Library without changing either contract. */
class CoreMagicPilotTest {
    @Test void sourceBackedCoreFundamentalsArePlayableAndCostOnePerRank() throws Exception {
        String path = "/data/tyr_progression/tyr_progression/paths/core.json";
        try (var raw = CoreMagicPilotTest.class.getResourceAsStream(path)) {
            assertNotNull(raw, "Core datapack must be bundled with the Progression jar");
            var parsed = JsonParser.parseReader(
                    new InputStreamReader(raw, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("automatic", parsed.get("enrollment").getAsString());
            assertEquals("tyr_progression:mxp", parsed.get("xp_channel").getAsString());
            var allSkills = parsed.getAsJsonArray("skills");
            var skills = new com.google.gson.JsonArray();
            for (var entry : allSkills) {
                var id = entry.getAsJsonObject().get("id").getAsString();
                if (id.startsWith("tyr_progression:tmm_magic_") || id.equals("tyr_progression:expanded_library"))
                    skills.add(entry);
            }
            assertEquals(6, skills.size(), "Five existing magic fundamentals plus Expanded Library");
            var ids = new HashSet<String>();
            for (var el : skills) {
                JsonObject skill = el.getAsJsonObject();
                String id = skill.get("id").getAsString();
                assertTrue(id.startsWith("tyr_progression:"), id);
                assertTrue(ids.add(id), "Duplicate Core skill: " + id);
                if (id.equals("tyr_progression:expanded_library")) {
                    assertEquals(2, skill.get("max_rank").getAsInt());
                    assertEquals(1, skill.get("required_rank").getAsInt());
                    assertEquals("tyr_progression:mxp", skill.get("xp_channel").getAsString());
                    assertEquals(2, skill.getAsJsonArray("rank_costs").size());
                    for (var cost : skill.getAsJsonArray("rank_costs")) assertEquals(1, cost.getAsInt());
                    assertEquals("tyr_progression:first_spellbook", skill.getAsJsonArray("requires_milestones").get(0).getAsString());
                    var effect = skill.getAsJsonArray("effects").get(0).getAsJsonObject();
                    assertEquals("curio_slot_capacity", effect.get("type").getAsString());
                    assertEquals(1, effect.get("per_rank").getAsInt());
                    assertEquals("spellbook", effect.getAsJsonObject("params").get("slot").getAsString());
                    continue;
                }
                int ranks=id.equals("tyr_progression:tmm_magic_quickening")?10:5;
                assertEquals(ranks, skill.get("max_rank").getAsInt());
                assertEquals(1, skill.get("required_rank").getAsInt());
                assertEquals("tyr_progression:mxp", skill.get("xp_channel").getAsString());
                var costs = skill.getAsJsonArray("rank_costs");
                assertEquals(ranks, costs.size());
                for (var cost : costs) assertEquals(1, cost.getAsInt());
                assertFalse(skill.getAsJsonArray("effects").isEmpty());
                for (var fxEl : skill.getAsJsonArray("effects")) {
                    var fx = fxEl.getAsJsonObject();
                    assertTrue(java.util.Set.of("attribute","magic_cost_discount","magic_potency","magic_resource_capacity","magic_resource_recovery","magic_cast_time_reduction","magic_cooldown_reduction").contains(fx.get("type").getAsString()));
                    assertEquals(ranks, fx.getAsJsonArray("rank_values").size());
                }
            }
            assertTrue(ids.contains("tyr_progression:tmm_magic_reservoir_1"));
            assertTrue(ids.contains("tyr_progression:tmm_magic_wellspring_1"));
            assertTrue(ids.contains("tyr_progression:tmm_magic_thrift_1"));
            assertTrue(ids.contains("tyr_progression:tmm_magic_potency_1"));
            assertTrue(ids.contains("tyr_progression:expanded_library"));
            var expected=java.util.Map.ofEntries(
                java.util.Map.entry("ars_nouveau:ars_nouveau.perk.max_mana",100d),
                java.util.Map.entry("irons_spellbooks:max_mana",100d),
                java.util.Map.entry("psi:total_psi",5000d),
                java.util.Map.entry("ars_nouveau:ars_nouveau.perk.mana_regen",2.5d),
                java.util.Map.entry("irons_spellbooks:mana_regen",1d),
                java.util.Map.entry("psi:regen",25d),
                java.util.Map.entry("forbidden_arcanus:generic.aureal_regeneration",2.5d),
                java.util.Map.entry("goety:soul_discount",.3d),
                java.util.Map.entry("neovitae:sigil_cost_reduction",30d),
                java.util.Map.entry("ars_nouveau:ars_nouveau.perk.spell_damage",5d),
                java.util.Map.entry("irons_spellbooks:spell_power",1d),
                java.util.Map.entry("goety:spell_potency",100d),
                java.util.Map.entry("magic_potency/eidolon_repraised:frost",1d),
                java.util.Map.entry("magic_potency/eidolon_repraised:heal",1d),
                java.util.Map.entry("magic_potency/scriptor:personal_spell",1d),
                java.util.Map.entry("magic_cost_discount/eidolon_repraised:chant",.3d),
                java.util.Map.entry("magic_cast_time_reduction/eidolon_repraised:chant",.5d),
                java.util.Map.entry("magic_potency/rootsclassic:terra",1d),
                java.util.Map.entry("magic_cost_discount/rootsclassic:terra",.3d),
                java.util.Map.entry("magic_cost_discount/ars_nouveau:spell",.3d),
                java.util.Map.entry("magic_cost_discount/irons_spellbooks:spell",.3d),
                java.util.Map.entry("magic_cost_discount/psi:cad_cast",.3d),
                java.util.Map.entry("magic_cost_discount/botania:tool",.3d),
                java.util.Map.entry("psitweaks:spell_damage_factor",1d),
                java.util.Map.entry("magic_cost_discount/hexcasting:media",.3d),
                java.util.Map.entry("magic_cost_discount/embers:personal",.3d),
                java.util.Map.entry("magic_cost_discount/pastel:ink",.3d),
                java.util.Map.entry("magic_cost_discount/evilcraft:carried_blood",.3d),
                java.util.Map.entry("magic_cast_time_reduction/embers:personal",.5d),
                java.util.Map.entry("magic_cooldown_reduction/embers:personal",.5d),
                java.util.Map.entry("magic_potency/embers:personal",1d),
                java.util.Map.entry("magic_potency/malum:staff",1d),
                java.util.Map.entry("magic_cast_time_reduction/malum:staff",.5d),
                java.util.Map.entry("magic_cost_discount/mahoutsukai:staff",.3d),
                java.util.Map.entry("magic_cost_discount/primalmagick:wand",.3d),
                java.util.Map.entry("magic_cost_discount/mahoutsukai:scroll",.3d),
                java.util.Map.entry("magic_cost_discount/thaumaturge:focus",.3d),
                java.util.Map.entry("magic_potency/thaumaturge:focus",1d),
                java.util.Map.entry("magic_cooldown_reduction/thaumaturge:focus",.5d),
                java.util.Map.entry("magic_cast_time_reduction/rootsclassic:terra",.5d),
                java.util.Map.entry("magic_resource_capacity/dragonsurvival:personal_mana",1d),
                java.util.Map.entry("dragonsurvival:mana_regeneration",1d),
                java.util.Map.entry("dragonsurvival:dragon_ability_damage",1d),
                java.util.Map.entry("magic_cost_discount/dragonsurvival:ability",.3d),
                java.util.Map.entry("magic_cooldown_reduction/dragonsurvival:ability",.5d),
                java.util.Map.entry("magic_cost_discount/forbidden_arcanus:magic_wand",.3d),
                java.util.Map.entry("magic_potency/forbidden_arcanus:magic_wand",1d),
                java.util.Map.entry("magic_cast_time_reduction/forbidden_arcanus:magic_wand",.5d),
                java.util.Map.entry("malum:charge_capacity",1d),
                java.util.Map.entry("malum:charge_recovery_rate",1d),
                java.util.Map.entry("malum:arcane_resonance",1d),
                java.util.Map.entry("magic_resource_capacity/mahoutsukai:personal_mana",1d),
                java.util.Map.entry("magic_resource_recovery/mahoutsukai:personal_mana",1d),
                java.util.Map.entry("magic_resource_capacity/rootsclassic:terra",1d),
                java.util.Map.entry("magic_resource_recovery/rootsclassic:terra",1d),
                java.util.Map.entry("magic_resource_capacity/witchery:player_blood",1d),
                java.util.Map.entry("magic_resource_recovery/witchery:player_blood",1d),
                java.util.Map.entry("irons_spellbooks:cast_time_reduction",.5d),
                java.util.Map.entry("irons_spellbooks:cooldown_reduction",.5d),
                java.util.Map.entry("goety:casting_speed",.5d),
                java.util.Map.entry("goety:cooldown_discount",.5d),
                java.util.Map.entry("ars_conflux:cast_time_reduction",.5d),
                java.util.Map.entry("ars_conflux:cooldown_reduction",.5d),
                java.util.Map.entry("magic_cooldown_reduction/primalmagick:spell",.5d),
                java.util.Map.entry("magic_cooldown_reduction/scriptor:personal_spell",.5d),
                java.util.Map.entry("magic_cooldown_reduction/scriptor:artifact_spell",.5d),
                java.util.Map.entry("magic_cast_time_reduction/voidscape:spell_tome",.5d),
                java.util.Map.entry("magic_cooldown_reduction/voidscape:spell_tome",.5d),
                java.util.Map.entry("magic_cooldown_reduction/hexcasting:packaged_hex",.5d));
            var seen=new HashSet<String>();
            for(var el:skills)for(var fxEl:el.getAsJsonObject().getAsJsonArray("effects")){
                if(el.getAsJsonObject().get("id").getAsString().equals("tyr_progression:expanded_library"))continue;
                var fx=fxEl.getAsJsonObject();
                String binding=fx.has("attribute")?fx.get("attribute").getAsString():fx.get("type").getAsString()+"/"+fx.get("target").getAsString();
                assertTrue(seen.add(binding),binding);
                assertNotNull(expected.get(binding),binding);
                int ranks=el.getAsJsonObject().get("max_rank").getAsInt();
                for(int n=1;n<=ranks;n++)
                    assertEquals(expected.get(binding)*n/ranks,fx.getAsJsonArray("rank_values").get(n-1).getAsDouble(),1e-9,binding);
            }
            assertEquals(expected.keySet(),seen);
            assertTrue(ids.contains("tyr_progression:tmm_magic_quickening"));
        }
    }

    @Test void completeCoreCandidateMatchesApprovedBindingsAndBudget() throws Exception {
        try (var raw = CoreMagicPilotTest.class.getResourceAsStream("/data/tyr_progression/tyr_progression/paths/core.json")) {
            assertNotNull(raw);
            var parsed=JsonParser.parseReader(new InputStreamReader(raw,StandardCharsets.UTF_8)).getAsJsonObject();
            var systems=io.github.heatwaveqc.tyr.progression.data.ChannelConfig.definitions(java.util.Map.of(),1.02);
            var definition=io.github.heatwaveqc.tyr.progression.data.PathJson.read("tyr_progression:core",
                io.github.heatwaveqc.tyr.progression.data.ChannelConfig.treeInput(parsed,systems));
            io.github.heatwaveqc.tyr.progression.data.ChannelConfig.bind(systems,
                java.util.Map.of(definition.id(),definition),java.util.Map.of(definition.id(),parsed));
            assertEquals(28,definition.skills().size());
            var expected=java.util.Map.ofEntries(
                java.util.Map.entry("core_health_boost", 5),
                java.util.Map.entry("core_block_reach", 2),
                java.util.Map.entry("core_attack_damage", 3),
                java.util.Map.entry("core_sneaking_speed", 2),
                java.util.Map.entry("core_speed_boost", 4),
                java.util.Map.entry("core_swim_speed", 2),
                java.util.Map.entry("core_excavation", 2),
                java.util.Map.entry("core_metabolism", 5),
                java.util.Map.entry("core_wisdom", 4),
                java.util.Map.entry("core_warding", 5),
                java.util.Map.entry("core_attack_speed", 2),
                java.util.Map.entry("core_ranged_damage", 3),
                java.util.Map.entry("core_projectile_speed", 2),
                java.util.Map.entry("core_jump_strength", 2),
                java.util.Map.entry("core_knockback_resistance", 5),
                java.util.Map.entry("core_fall_resistance", 5),
                java.util.Map.entry("core_breath_holding", 4),
                java.util.Map.entry("core_armor_penetration", 4),
                java.util.Map.entry("core_luck", 2),
                java.util.Map.entry("core_critical_strike", 3),
                java.util.Map.entry("core_critical_damage", 2));
            var amounts=java.util.Map.ofEntries(
                java.util.Map.entry("core_health_boost", 4.0),
                java.util.Map.entry("core_block_reach", 1.125),
                java.util.Map.entry("core_attack_damage", 0.5),
                java.util.Map.entry("core_sneaking_speed", 0.15),
                java.util.Map.entry("core_speed_boost", 0.05),
                java.util.Map.entry("core_swim_speed", 0.5),
                java.util.Map.entry("core_excavation", 0.25),
                java.util.Map.entry("core_metabolism", 0.1),
                java.util.Map.entry("core_wisdom", 0.5),
                java.util.Map.entry("core_warding", 0.1),
                java.util.Map.entry("core_attack_speed", 0.5),
                java.util.Map.entry("core_ranged_damage", 0.5),
                java.util.Map.entry("core_projectile_speed", 0.5),
                java.util.Map.entry("core_jump_strength", 0.5),
                java.util.Map.entry("core_knockback_resistance", 0.1),
                java.util.Map.entry("core_fall_resistance", 0.1),
                java.util.Map.entry("core_breath_holding", 0.5),
                java.util.Map.entry("core_armor_penetration", 0.1),
                java.util.Map.entry("core_luck", 1.0),
                java.util.Map.entry("core_critical_strike", 0.1),
                java.util.Map.entry("core_critical_damage", 0.5));
            var bindings=java.util.Map.ofEntries(
                java.util.Map.entry("core_health_boost", "attribute/minecraft:generic.max_health/add_value"),
                java.util.Map.entry("core_block_reach", "attribute/minecraft:player.block_interaction_range/add_value"),
                java.util.Map.entry("core_attack_damage", "attribute/minecraft:generic.attack_damage/add_multiplied_total"),
                java.util.Map.entry("core_sneaking_speed", "attribute/minecraft:player.sneaking_speed/add_value"),
                java.util.Map.entry("core_speed_boost", "attribute/minecraft:generic.movement_speed/add_value"),
                java.util.Map.entry("core_swim_speed", "attribute/neoforge:swim_speed/add_multiplied_base"),
                java.util.Map.entry("core_excavation", "attribute/minecraft:player.block_break_speed/add_multiplied_base"),
                java.util.Map.entry("core_metabolism", "hunger_consumption_prevention//"),
                java.util.Map.entry("core_wisdom", "vanilla_xp_bonus//"),
                java.util.Map.entry("core_warding", "damage_multiplier/#tyr_progression:core_warding/"),
                java.util.Map.entry("core_attack_speed", "attribute/minecraft:generic.attack_speed/add_multiplied_base"),
                java.util.Map.entry("core_ranged_damage", "attribute/apothic_attributes:arrow_damage/add_value"),
                java.util.Map.entry("core_projectile_speed", "attribute/apothic_attributes:arrow_velocity/add_value"),
                java.util.Map.entry("core_jump_strength", "attribute/minecraft:generic.jump_strength/add_multiplied_base"),
                java.util.Map.entry("core_knockback_resistance", "attribute/minecraft:generic.knockback_resistance/add_value"),
                java.util.Map.entry("core_fall_resistance", "damage_multiplier/minecraft:fall/"),
                java.util.Map.entry("core_breath_holding", "attribute/minecraft:generic.oxygen_bonus/add_value"),
                java.util.Map.entry("core_armor_penetration", "attribute/apothic_attributes:armor_shred/add_value"),
                java.util.Map.entry("core_luck", "attribute/minecraft:generic.luck/add_value"),
                java.util.Map.entry("core_critical_strike", "attribute/apothic_attributes:crit_chance/add_value"),
                java.util.Map.entry("core_critical_damage", "attribute/apothic_attributes:crit_damage/add_value"));
            var seen=new HashSet<String>();
            int points=0;
            for(var entry:parsed.getAsJsonArray("skills")){
                var skill=entry.getAsJsonObject();
                String id=skill.get("id").getAsString().substring("tyr_progression:".length());
                assertTrue(seen.add(id),id);
                if(id.equals("ideaspace")){
                    assertEquals(0,skill.get("base_cost").getAsInt());
                    assertEquals(4,skill.get("max_rank").getAsInt());
                    var grants=skill.getAsJsonArray("auto_achievements");
                    assertEquals(4,grants.size());
                    for(int i=0;i<4;i++){
                        String key="tyr_progression:ideaspace/"+(i+1);
                        assertEquals(key,grants.get(i).getAsString());
                        assertTrue(definition.milestones().stream().anyMatch(deed->deed.id().equals(key)
                            && deed.xp()==0 && deed.points()==0 && deed.criteria().getFirst().selector().equals(key)));
                    }
                    continue;
                }
                int ranks=skill.get("max_rank").getAsInt();
                assertEquals(ranks,skill.getAsJsonArray("rank_costs").size(),id);
                for(var cost:skill.getAsJsonArray("rank_costs")){assertEquals(1,cost.getAsInt(),id);points++;}
                assertEquals("tyr_progression:mxp",skill.get("xp_channel").getAsString());
                if(!id.startsWith("core_"))continue;
                assertEquals(expected.get(id).intValue(),ranks,id);
                assertEquals(1,skill.getAsJsonArray("effects").size(),id);
                var fx=skill.getAsJsonArray("effects").get(0).getAsJsonObject();
                assertEquals(amounts.get(id).doubleValue(),fx.get("per_rank").getAsDouble(),1e-12,id);
                String binding=fx.get("type").getAsString()+"/"+(fx.has("attribute")?fx.get("attribute").getAsString():fx.has("damage_tag")?fx.get("damage_tag").getAsString():"")+"/"+(fx.has("operation")?fx.get("operation").getAsString():"");
                assertEquals(bindings.get(id),binding,id);
            }
            assertTrue(seen.containsAll(expected.keySet()));
            assertEquals(100,points);
        }
    }

    @Test void wardingUsesOneAggregateTagAndMetabolismHasOneBoundedRoll() throws Exception {
        try(var raw=CoreMagicPilotTest.class.getResourceAsStream("/data/tyr_progression/tags/damage_type/core_warding.json")){
            assertNotNull(raw);
            var tag=JsonParser.parseReader(new InputStreamReader(raw,StandardCharsets.UTF_8)).getAsJsonObject();
            var values=tag.getAsJsonArray("values");
            assertTrue(values.contains(new com.google.gson.JsonPrimitive("minecraft:magic")));
            assertTrue(values.contains(new com.google.gson.JsonPrimitive("#minecraft:is_fire")));
            assertTrue(values.contains(new com.google.gson.JsonPrimitive("#tyr_progression:magic/fire")));
        }
        for(int rank=0;rank<=5;rank++){
            double chance=rank*.1;
            assertEquals(1-chance,DamageMultiplierPolicy.factor(.1,rank),1e-12);
            assertFalse(io.github.heatwaveqc.tyr.progression.foundation.HungerExhaustion.preventsConsumption(chance,chance));
            if(rank>0)assertTrue(io.github.heatwaveqc.tyr.progression.foundation.HungerExhaustion.preventsConsumption(chance,chance-.001));
        }
        assertFalse(io.github.heatwaveqc.tyr.progression.foundation.HungerExhaustion.preventsConsumption(1,.5));
        assertFalse(io.github.heatwaveqc.tyr.progression.foundation.HungerExhaustion.preventsConsumption(Double.NaN,0));
    }
}
