package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.foundation.ReactivePolicy;
import io.github.heatwaveqc.tyr.progression.state.Track;
import io.github.heatwaveqc.tyr.progression.data.ActivationSpec;
import io.github.heatwaveqc.tyr.progression.data.PracticeRanks;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PracticeRanksTest {
    private static final String ROOT = "tyr_progression:unlimited/";

    private static JsonObject read(String path) throws Exception {
        return JsonParser.parseString(Files.readString(TestFiles.processed(path))).getAsJsonObject();
    }

    private static JsonObject configured(boolean artifacts) throws Exception {
        var path = read("data/tyr_progression/tyr_progression/paths/monk.json");
        var config = read("config/tyr_progression/cultivation/practice.json");
        PracticeRanks.apply(path, config, artifacts);
        return path;
    }

    private static JsonObject find(JsonObject path, String rows, String key) {
        return path.getAsJsonArray(rows).asList().stream().map(JsonElement::getAsJsonObject)
            .filter(row -> row.get("id").getAsString().equals(ROOT + key)).findFirst().orElseThrow();
    }

    @Test void everyPracticeRankIsStrictAndHasItsNativePrerequisites() throws Exception {
        var path = configured(true);
        var deeds = new HashMap<String, JsonObject>();
        for (var row : path.getAsJsonArray("milestones")) {
            var deed = row.getAsJsonObject();
            assertNull(deeds.put(deed.get("id").getAsString(), deed));
        }
        var tiers = List.of("frontier", "ascent", "summit", "pinnacle");
        int count = 0, skills = 0;
        for (var row : path.getAsJsonArray("skills")) {
            var skill = row.getAsJsonObject();
            var id = skill.get("id").getAsString();
            if (!id.startsWith(ROOT) || !skill.has("auto_achievements")) continue;
            var earned = skill.getAsJsonArray("auto_achievements");
            if (!earned.get(0).getAsString().startsWith(ROOT + "practice/")) continue;
            skills++;
            assertEquals(skill.get("max_rank").getAsInt(), earned.size());
            assertFalse(skill.has("rank_purchase_when"));
            assertFalse(skill.has("rank_invested_requirements"));
            assertEquals(0, skill.get("base_cost").getAsInt());
            assertEquals(0, skill.get("step_cost").getAsInt());
            for (int i = 0; i < earned.size(); i++) {
                count++;
                var deed = deeds.get(earned.get(i).getAsString());
                assertTrue(deed.get("strict_order").getAsBoolean());
                var after = deed.getAsJsonArray("after");
                assertTrue(after.contains(new JsonPrimitive("tyr_progression:classic/unlimited_unlocked")));
                if (i > 0) assertTrue(after.contains(earned.get(i - 1)));
                var gate = deed.getAsJsonObject("eligibility");
                var all = gate.has("conditions") ? gate.getAsJsonArray("conditions").asList() : List.of(gate);
                int index = 0;
                for (var condition : all) {
                    var check = condition.getAsJsonObject();
                    if ("advancement".equals(check.get("type").getAsString()))
                        assertEquals("apotheosis:progression/" + tiers.get(index++), check.get("id").getAsString());
                }
                assertTrue(index >= 1);
                assertTrue(deed.get("title").getAsString().length() <= 120);
                assertTrue(deed.getAsJsonArray("criteria").get(0).getAsJsonObject().get("count").getAsInt() > 0);
            }
        }
        assertEquals(51, skills);
        assertEquals(710, count);
    }

    @Test void artifactPaymentReplacesOnlyFirstRankAndExcludesMatchingItem() throws Exception {
        var present = configured(true);
        var absent = configured(false);
        for (String key : List.of("vampiric_palm", "gathering_aura")) {
            var first = find(present, "milestones", "practice/" + key + "/1")
                .getAsJsonArray("criteria").get(0).getAsJsonObject();
            assertEquals("offer_item", first.get("event").getAsString());
            assertEquals(1, first.get("count").getAsInt());
            assertTrue(find(present, "skills", key).getAsJsonArray("effects").asList().stream()
                .map(JsonElement::getAsJsonObject).anyMatch(effect ->
                    effect.get("type").getAsString().equals("equipment_exclusion") && first.get("target").equals(effect.get("target"))));
            assertNotEquals(first, find(absent, "milestones", "practice/" + key + "/1").getAsJsonArray("criteria").get(0));
            assertEquals(find(absent, "milestones", "practice/" + key + "/2"), find(present, "milestones", "practice/" + key + "/2"));
        }
        var heal = find(present, "skills", "vampiric_palm").getAsJsonArray("effects").asList().stream()
            .map(JsonElement::getAsJsonObject).filter(e -> e.get("type").getAsString().equals("heal_on_kill")).findFirst().orElseThrow();
        assertEquals("owner_health", heal.getAsJsonObject("params").get("basis").getAsString());
        assertEquals("minecraft:player_attack", heal.get("damage_tag").getAsString());
        assertEquals(18, heal.getAsJsonArray("rank_values").size());
        assertEquals(.5, heal.getAsJsonArray("rank_values").get(17).getAsDouble());
    }

    @Test void trainingNeedsGraduationAndNativeAccessThenAdvancesOnlyOneStepAtATime() throws Exception {
        var tree = TestPaths.read("tyr_progression:monk", configured(true));
        var event = new Signal("unarmed_kill", "minecraft:zombie", Set.of("tyr_progression:monk_training_hostiles"));
        String id = ROOT + "practice/adamantine_palm/";
        var first = tree.milestones().stream().filter(m -> m.id().equals(id + "1")).findFirst().orElseThrow();
        var start = Track.empty().joinedAtRankOne(0);
        assertSame(start, ProgressionMath.collectMilestoneCriteria(tree, start, event, m -> m.id().startsWith(id)));
        var graduate = start.complete("tyr_progression:classic/unlimited_unlocked");
        assertSame(graduate, ProgressionMath.collectMilestoneCriteria(tree, graduate, event, m -> false));
        var trained = graduate;
        for (int i = 0; i < 10; i++)
            trained = ProgressionMath.collectMilestoneCriteria(tree, trained, event, m -> m.id().startsWith(id));
        assertEquals(10, trained.criterionCount(ProgressionMath.counterKey(first.id(), 0)));
        assertEquals(0, trained.criterionCount(ProgressionMath.counterKey(id + "2", 0)));
        var next = ProgressionMath.collectMilestoneCriteria(tree, ProgressionMath.completeMilestone(trained, first), event);
        assertEquals(1, next.criterionCount(ProgressionMath.counterKey(id + "2", 0)));
        var heal = tree.skill(ROOT + "vampiric_palm").effects().stream()
            .filter(fx -> fx.type().equals("heal_on_kill")).findFirst().orElseThrow();
        assertEquals(400, ReactivePolicy.Heal.decode(heal.atRank(18), true).healing(18, 20, 0, 800), 1e-10);
    }

    @Test void elementalFistsAreIndependentlyEarnedAndMutuallyExclusiveInUse() throws Exception {
        var path = configured(false);
        for (var id : List.of("flame_fist", "frost_fist", "thunder_fist")) {
            var skill = find(path, "skills", id);
            assertFalse(skill.has("choice_group"));
            assertEquals(ROOT + "elemental_fist", ActivationSpec.read(skill).exclusiveGroup());
            assertEquals(ROOT + "practice/" + id + "/1", skill.getAsJsonArray("auto_achievements").get(0).getAsString());
        }
    }
}
