package io.github.heatwaveqc.tyr.progression.runtime.paths.ascension;

import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.TestFiles;
import io.github.heatwaveqc.tyr.progression.core.MiningPredictionRules;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Verify the pure body gates, independent breath histories and leased mining projection. */
class AscensionPathsTest {
    @Test void laterMasteryDoesNotQualifyTheFirstDragonBody() {
        var data = new net.minecraft.nbt.CompoundTag();
        assertFalse(AscensionPaths.classicFirst(data, "sea", 125)); // unproven legacy order
        AscensionPaths.recordOrder(data, AscensionPaths.nativeId("sea"), true, 124);
        assertFalse(AscensionPaths.classicFirst(data, "sea", 125));
        AscensionPaths.recordOrder(data, AscensionPaths.nativeId("sea"), true, 125);
        var restored = data.copy();
        assertTrue(AscensionPaths.classicFirst(restored, "sea", 125));
        assertFalse(AscensionPaths.classicFirst(restored, "sea", 124));
        assertFalse(AscensionPaths.classicFirst(restored, "forest", 125));
        AscensionPaths.recordOrder(restored, AscensionPaths.nativeId("sea"), false, 125);
        assertFalse(AscensionPaths.classicFirst(restored, "sea", 125));
    }

    @Test void extensionPreservesNativeGateAndAddsOnlyTheMatchingRite() throws Exception {
        var raw = JsonParser.parseString(Files.readString(TestFiles.source(
            "src/main/resources/data/tyr_progression/tyr_progression/paths/dragon.json"))).getAsJsonObject();
        var original = raw.deepCopy();
        AscensionPaths.extend(raw);
        assertEquals(original.get("eligibility"), raw.get("eligibility"));
        int gates = 0;
        for (int i = 0; i < raw.getAsJsonArray("skills").size(); i++) {
            var before = original.getAsJsonArray("skills").get(i).getAsJsonObject();
            var after = raw.getAsJsonArray("skills").get(i).getAsJsonObject();
            if (!before.has("eligibility")) continue;
            String species = before.get("id").getAsString().split("[:/]")[1];
            for (String key : List.of("eligibility", "purchase_when")) {
                if (!before.has(key)) continue;
                var gate = after.getAsJsonObject(key);
                assertEquals("or", gate.get("type").getAsString());
                var terms = gate.getAsJsonArray("conditions");
                assertEquals(before.get(key), terms.get(0));
                assertEquals("tyr_progression:dragon/" + species, terms.get(1).getAsJsonObject().get("id").getAsString());
                gates++;
            }
        }
        assertEquals(49, gates);
        var travel = raw.getAsJsonObject("mastery_completion").getAsJsonObject("when").getAsJsonArray("conditions");
        assertEquals("or", travel.get(0).getAsJsonObject().get("type").getAsString());
        assertEquals("dragon_blessed", travel.get(3).getAsJsonObject().get("type").getAsString());
    }

    @Test void oneTargetCanTriggerEveryPairWithoutReusingASequence() {
        var a = BreathMemory.EMPTY.hit("cave", 0, 1, 0, true);
        var b = a.next().hit("sea", 60, 2, 0, true);
        assertEquals("cave_sea", b.pair());
        var ongoing = b.next().hit("sea", 80, 2, 0, true);
        assertEquals("", ongoing.pair());
        var c = ongoing.next().hit("forest", 140, 3, 0, true);
        assertEquals("sea_forest", c.pair());
        assertTrue(c.sequence());
        var d = c.next().hit("cave", 210, 4, 0, true);
        assertEquals("cave_forest", d.pair());
        assertFalse(d.sequence());
        assertFalse(d.next().hit("sea", 250, 5, 0, true).sequence());
    }

    @Test void sequenceSurvivesSpentOrExpiredMarkAndLongMemoryAddsTenSeconds() {
        var first = BreathMemory.EMPTY.hit("forest", 0, 1, 0, true).next();
        var second = first.hit("sea", 160, 2, 0, true);
        assertEquals("", second.pair());
        assertTrue(second.next().hit("cave", 299, 3, 0, true).sequence());
        assertFalse(second.next().hit("cave", 300, 3, 0, true).sequence());
        var extended = BreathMemory.EMPTY.hit("forest", 0, 1, 5, true).next();
        assertEquals("cave_forest", extended.hit("cave", 359, 2, 5, true).pair());
        assertEquals("", extended.hit("cave", 360, 2, 5, true).pair());
        assertTrue(extended.hit("cave", 340, 2, 5, true).next().hit("sea", 499, 3, 5, true).sequence());
        assertTrue(extended.expired(500));
    }

    @Test void fullPairRequiresAllFiveSkillsAtFive() {
        var track = Track.empty();
        for (String id : List.of("steam_shock", "pressure_front", "quenched_scales", "black_sand"))
            track = track.withSkill("tyr_progression:dragon/" + id, 5, 0);
        String finalSkill = "tyr_progression:dragon/boiling_current";
        assertFalse(AscensionPaths.pairMastered(track.withSkill(finalSkill, 4, 0), "cave_sea"));
        assertTrue(AscensionPaths.pairMastered(track.withSkill(finalSkill, 5, 0), "cave_sea"));
        assertFalse(AscensionPaths.pairMastered(track.withSkill(finalSkill, 5, 0), "sea_forest"));
    }

    @Test void predictionTransmitsOnlyBoundedClawRanks() {
        var rules = List.of(new MiningPredictionRules.Rule("claw_speed", "*", "black_sand", 5, false, false),
            new MiningPredictionRules.Rule("claw_speed", "*", "root_splitter", 2, false, false));
        assertEquals(rules, MiningPredictionRules.decode(MiningPredictionRules.encode(rules)));
        assertEquals(1, MiningPredictionRules.scale(rules, x -> true, true, true));
        for (double invalid : Set.of(0d, -1d, 6d, 2.5d))
            assertThrows(IllegalArgumentException.class, () ->
                new MiningPredictionRules.Rule("claw_speed", "*", "black_sand", invalid, false, false));
    }
}
