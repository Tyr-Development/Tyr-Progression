package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.data.ActivationSpec;
import io.github.heatwaveqc.tyr.progression.data.Cultivation;
import io.github.heatwaveqc.tyr.progression.data.RelicDiscipline;
import io.github.heatwaveqc.tyr.progression.foundation.RelicMastery;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MonkAssimilationTest {
    private static final String ROOT = "tyr_progression:unlimited/";
    @TempDir Path directory;

    // A historical full pack snapshot for offline graph tests only.
    static JsonArray wearables() {
        try {
            return JsonParser.parseString(Files.readString(TestFiles.source("src/test/resources/relic-wearables.json")))
                    .getAsJsonObject().getAsJsonArray("relics");
        } catch (java.io.IOException failure) { throw new AssertionError(failure); }
    }

    private JsonObject assemble(String conversion) throws Exception {
        return assemble(conversion,wearables());
    }

    private JsonObject assemble(String conversion,JsonArray roster) throws Exception {
        var input = TestFiles.source("src/main/resources/data/tyr_progression/tyr_progression/paths/monk.json");
        var raw = JsonParser.parseString(Files.readString(input)).getAsJsonObject();
        var modules = new JsonArray();
        List.of("realms","practice","early","intrinsic","assimilation","relics","wands","ars","ars_powers").forEach(modules::add);
        var versions = new java.util.HashMap<>(Map.of("apotheosis","8.9.0","irons_spellbooks","1.21.1-3.16.4","ars_nouveau","5.14.0",
                "goety","3.2.3","primalmagick","6.0.7","curios","9.6.1+1.21.1","relics","0.12.9","artifacts","13.2.5","reliquified_artifacts",conversion));
        if (conversion.equals("1.0.9")) versions.put("reliquified_ars_nouveau","0.8.2");
        versions.put("ars_elemental","0.7.11.3");
        versions.put("ars_additions","1.21.1-21.3.0");
        versions.put("ars_elemancy","1.18.3");
        Cultivation.assemble(raw,modules,directory,versions::get,id -> 0,() -> roster);
        return raw;
    }

    private static JsonObject find(JsonObject tree,String section,String id) {
        return tree.getAsJsonArray(section).asList().stream().map(e -> e.getAsJsonObject())
                .filter(e -> e.get("id").getAsString().equals(ROOT + id)).findFirst().orElseThrow();
    }

    @Test void focusIsSharedWithTheOriginalSacrificeAndUpgradesNeedAllMaterials() throws Exception {
        var tree = assemble("1.0.9");
        for (var provider : List.of("ars","iron")) {
            var focus = find(tree,"skills",provider + "_focus");
            assertEquals("tyr_progression:intrinsic_focus",ActivationSpec.read(focus).exclusiveGroup());
            assertEquals(ROOT + provider + "_reservoir_1",focus.getAsJsonArray("auto_achievements").get(0).getAsString());
        }
        assertEquals(ROOT + "ars_apprentice_4",find(tree,"skills","ars_apprentice")
                .getAsJsonArray("auto_achievements").get(0).getAsString());
        assertEquals(ROOT + "ars_archmage_5",find(tree,"skills","ars_archmage")
                .getAsJsonArray("auto_achievements").get(0).getAsString());
        var ring = find(tree,"milestones","iron_affinity_ring_1").getAsJsonArray("criteria").get(0).getAsJsonObject();
        assertEquals("irons_spellbooks:affinity_ring",ring.get("target").getAsString());
        assertEquals("ring",ring.get("sacrifice_purchased_slot").getAsString());
    }

    @Test void convertedArtifactsNeedActualRelicsAndTenDistinctMasteries() throws Exception {
        for (String version : List.of("1.0.9","unsupported")) {
            var tree = assemble(version);
            var ids = new ArrayList<String>();
            var items = new HashSet<String>();
            for (var entry : tree.getAsJsonArray("skills")) {
                var skill = entry.getAsJsonObject();
                if (!skill.get("id").getAsString().startsWith(RelicDiscipline.ROOT)) continue;
                var id = skill.getAsJsonArray("auto_achievements").get(0).getAsString();
                ids.add(id);
                var cost = find(tree,"milestones",id.substring(ROOT.length())).getAsJsonArray("criteria").get(0).getAsJsonObject();
                String item = cost.get("target").getAsString();
                assertTrue(items.add(item));
                assertFalse(cost.get("sacrifice_purchased_slot").getAsString().isEmpty());
                assertEquals(item,skill.getAsJsonArray("effects").get(1).getAsJsonObject().get("target").getAsString());
            }
            assertEquals(version.equals("1.0.9") ? 74 : 14,items.size());
            assertFalse(items.contains("relics:experience_disperser"));
            var rule = new Cultivation.Mastery(List.of(ids));
            var receipts = new ArrayList<>(ids.subList(0,9));
            receipts.add(ids.getFirst());
            assertFalse(rule.meets(receipts,true));
            receipts.add(ids.get(9));
            assertTrue(rule.meets(receipts,true));
        }
    }

    @Test void tenPaidIdentitiesAreNotTenMasteries() {
        var receipts = new ArrayList<String>();
        for (int i=0;i<11;i++) receipts.add(RelicDiscipline.skill("relics:item_"+i)+"_1");
        var rule = new Cultivation.Mastery(List.of(List.copyOf(receipts)));
        var mastered = new HashSet<String>();
        receipts.add(ROOT+"some_other_skill");
        assertEquals(java.util.Set.of(ROOT+"some_other_skill"),RelicDiscipline.masteryReceipts(receipts,mastered));
        mastered.addAll(receipts.subList(0,9));
        mastered.add(receipts.getFirst());
        mastered.add(RelicDiscipline.skill("relics:unpaid")+"_1");
        assertEquals(0,rule.completed(RelicDiscipline.masteryReceipts(receipts,mastered)));
        mastered.add(receipts.get(10));
        assertEquals(1,rule.completed(RelicDiscipline.masteryReceipts(receipts,mastered)));
        var reduced = new Cultivation.Mastery(List.of(receipts.subList(0,10)));
        assertEquals(0,reduced.completed(RelicDiscipline.masteryReceipts(receipts,mastered)));
        assertEquals(12,receipts.size());
    }

    @Test void effectiveRosterCanShrinkAndRecoverWithoutASecondBanList() throws Exception {
        assertEquals("",RelicDiscipline.slot(java.util.stream.Stream.of("all")));
        assertEquals("ring",RelicDiscipline.slot(java.util.stream.Stream.of("curio","ring","all")));
        assertEquals("curio",RelicDiscipline.slot(java.util.stream.Stream.of("curio")));
        var roster=wearables();
        String ring="relics:ring_of_the_seven_deadly_sins";
        var full=TestPaths.read("tyr_progression:monk",assemble("1.0.9",roster));
        assertNotNull(full.skill(RelicDiscipline.skill(ring)));
        roster.asList().removeIf(e->ring.equals(e.getAsJsonObject().get("item").getAsString()));
        var limited=TestPaths.read("tyr_progression:monk",assemble("1.0.9",roster));
        assertNull(limited.skill(RelicDiscipline.skill(ring)));
        assertNotNull(limited.skill(RelicDiscipline.skill("relics:jellyfish_necklace")));
        assertEquals(73,limited.skills().stream().filter(s->s.id().startsWith(RelicDiscipline.ROOT)).count());
        assertFalse(RelicDiscipline.supported("relics",mod -> null));
        assertFalse(RelicDiscipline.supported("relics",mod -> "other"));
        assertTrue(assemble("1.0.9",new JsonArray()).getAsJsonArray("skills").asList().stream()
                .noneMatch(e->e.getAsJsonObject().get("id").getAsString().startsWith(RelicDiscipline.ROOT)));
    }

    @Test void goetyUsesEachPaidStaffOnceAndPrimalUsesMatchedCaps() throws Exception {
        var tree = assemble("1.0.9");
        var staffReceipts = new HashSet<String>();
        int cores = 0, gems = 0, caps = 0;
        for (var entry : tree.getAsJsonArray("skills")) {
            var skill = entry.getAsJsonObject();
            String id = skill.get("id").getAsString();
            if (!id.startsWith(ROOT) || !skill.has("activation")) continue;
            String receipt = skill.getAsJsonArray("auto_achievements").get(0).getAsString();
            var price = find(tree,"milestones",receipt.substring(ROOT.length()))
                    .getAsJsonArray("criteria").get(0).getAsJsonObject();
            String group = ActivationSpec.read(skill).exclusiveGroup();
            if (id.startsWith(ROOT + "goety_") && group.equals("tyr_progression:intrinsic_focus")) {
                assertTrue(staffReceipts.add(receipt));
                assertEquals("goety:" + id.substring((ROOT+"goety_").length()),price.get("target").getAsString());
            }
            if (group.equals("tyr_progression:primal_core")) cores++;
            if (group.equals("tyr_progression:primal_gem")) gems++;
            if (group.equals("tyr_progression:primal_cap")) {
                caps++;
                assertEquals(2,price.get("count").getAsInt());
            }
        }
        assertEquals(12,staffReceipts.size());
        assertEquals(12,cores);
        assertEquals(4,gems);
        assertEquals(5,caps);
    }

    @Test void goetyGearDoesNotCountAsRelicsOrStackMultipleVestments() throws Exception {
        var tree = assemble("1.0.9");
        var gear = new HashSet<String>();
        for (var entry : tree.getAsJsonArray("skills")) {
            var skill = entry.getAsJsonObject();
            String id = skill.get("id").getAsString();
            if (!id.startsWith(ROOT+"goety_gear/")) continue;
            String receipt = skill.getAsJsonArray("auto_achievements").get(0).getAsString();
            var cost = find(tree,"milestones",receipt.substring(ROOT.length())).getAsJsonArray("criteria").get(0).getAsJsonObject();
            String item = cost.get("target").getAsString();
            String slot = cost.get("sacrifice_purchased_slot").getAsString();
            assertTrue(gear.add(item));
            assertEquals(item,skill.getAsJsonArray("effects").get(1).getAsJsonObject().get("target").getAsString());
            assertEquals(slot.equals("ring") ? "" : "tyr_progression:goety_" + slot,ActivationSpec.read(skill).exclusiveGroup());
            for (var group : tree.getAsJsonArray("discipline_mastery"))
                assertFalse(group.getAsJsonArray().asList().stream().anyMatch(value -> value.getAsString().equals(receipt)));
        }
        assertEquals(43,gear.size());
    }

    @Test void arsEquipmentCostsItsOwnPurchasedSlotAndKeepsNativeExclusions() throws Exception {
        var tree = assemble("1.0.9");
        var paid = new HashSet<String>();
        for (var entry : tree.getAsJsonArray("skills")) {
            var skill = entry.getAsJsonObject();
            String id = skill.get("id").getAsString();
            if (!id.startsWith(ROOT + "ars_gear/")) continue;
            var cost = find(tree,"milestones",id.substring(ROOT.length())+"_1").getAsJsonArray("criteria").get(0).getAsJsonObject();
            String item = cost.get("target").getAsString(), slot = cost.get("sacrifice_purchased_slot").getAsString();
            assertTrue(paid.add(item));
            assertEquals(ROOT + "ars_gear/" + item.replace(':','/'),id);
            assertEquals(item,skill.getAsJsonArray("effects").get(1).getAsJsonObject().get("target").getAsString());
            if (item.endsWith("_focus")) assertEquals("tyr_progression:ars_an_focus",ActivationSpec.read(skill).exclusiveGroup());
            if (item.endsWith("_charm")) assertEquals("charm",slot);
        }
        assertEquals(48,paid.size());
    }

    @Test void remainingThreadsRequireRealThreadItemsAndOneSlotEach() throws Exception {
        var tree = assemble("1.0.9");
        var names = new HashSet<String>();
        for (var entry : tree.getAsJsonArray("skills")) {
            var skill = entry.getAsJsonObject();
            String id = skill.get("id").getAsString();
            if (!id.startsWith(ROOT + "ars_thread_")) continue;
            assertTrue(names.add(id));
            assertEquals(1,skill.get("max_rank").getAsInt());
            assertEquals(3,skill.getAsJsonArray("requires_any_skills").size());
            assertTrue(skill.has("activation"));
            var price = find(tree,"milestones",id.substring(ROOT.length()) + "_1")
                    .getAsJsonArray("criteria").get(0).getAsJsonObject();
            assertTrue(price.get("target").getAsString().endsWith(":" + id.substring((ROOT+"ars_").length())));
            assertEquals(1,price.get("count").getAsInt());
        }
        assertEquals(20,names.size());
        for (var omitted : List.of("depths","gliding","feather"))
            assertFalse(names.contains(ROOT+"ars_thread_"+omitted));
    }

    @Test void primalRunesChargeOneIncreasingBookAtEachNativeLevel() throws Exception {
        var tree = assemble("1.0.9");
        var runes = Map.of("essence_thief",4,"guillotine",5,"enderlock",5,"rending",4,
                "lifesteal",5,"judgment",5,"lucky_strike",4,"bounty",4,"aegis",4,"treasure",3);
        runes.forEach((rune, levels) -> {
            String id = "primal_rune/" + rune;
            var skill = find(tree,"skills",id);
            assertEquals(levels.intValue(),skill.get("max_rank").getAsInt());
            assertEquals("toggle",ActivationSpec.read(skill).mode());
            assertEquals(ROOT + "primal_focus",skill.getAsJsonArray("requires_skills").get(0).getAsString());
            var effect = skill.getAsJsonArray("effects").get(0).getAsJsonObject();
            assertEquals("monk/" + id,effect.getAsJsonObject("params").get("power").getAsString());
            assertTrue(effect.get("unarmored").getAsBoolean());
            for (int level = 1; level <= levels; level++) {
                var price = find(tree,"milestones",id + "_" + level).getAsJsonArray("criteria").get(0).getAsJsonObject();
                assertEquals("offer_book",price.get("event").getAsString());
                assertEquals("primalmagick:" + rune,price.get("target").getAsString());
                assertEquals(level,price.get("count").getAsInt());
            }
        });
    }

    @Test void primalWardRequiresAllFourArmorPiecesAndEachTierOfModules() throws Exception {
        var tree = assemble("1.0.9");
        assertEquals(1,find(tree,"skills","primal_ward_set").get("max_rank").getAsInt());
        assertEquals(3,find(tree,"skills","primal_ward").get("max_rank").getAsInt());
        int i = 0;
        for (String piece : List.of("head","chest","legs","feet")) {
            var cost = find(tree,"milestones","primal_ward_set_" + ++i).getAsJsonArray("criteria").get(0).getAsJsonObject();
            assertEquals("primalmagick:primalite_" + piece,cost.get("target").getAsString());
        }
        i = 0;
        for (String level : List.of("basic","greater","supreme")) {
            var cost = find(tree,"milestones","primal_ward_" + ++i).getAsJsonArray("criteria").get(0).getAsJsonObject();
            assertEquals("primalmagick:warding_module_" + level,cost.get("target").getAsString());
            assertEquals(4,cost.get("count").getAsInt());
        }
    }

    @Test void improvementFollowsNativeScalingDirectionAndCaps() {
        assertEquals(11,RelicMastery.scale(10,1,10,0,20),1e-8);
        assertEquals(10,RelicMastery.scale(11,20,10,0,30),1e-8);
        assertEquals(1,RelicMastery.scale(.99,.5,1,0,1),1e-8);
        assertEquals(.25,RelicMastery.scale(.25,.75,.25,.25,1),1e-8);
        assertEquals(0,RelicMastery.scale(0,2,0,0,4),1e-8);
        assertEquals(5,RelicMastery.scale(5,10,2,5,10),1e-8);
        assertEquals(2.75,RelicMastery.scale(2.5,.25,2.5,0,10),1e-8);
        assertEquals(10,RelicMastery.scale(11,15,5,0,100),1e-8);
        assertEquals(11,RelicMastery.scale(11,15,Double.NaN,0,100),1e-8);
        assertThrows(IllegalArgumentException.class,() -> new Definition.Criterion("offer_item","#curios:ring",1,"ring"));
        assertThrows(IllegalArgumentException.class,() -> new Definition.Criterion("offer_item","artifacts:onion_ring",2,"bracelet"));
    }
}
