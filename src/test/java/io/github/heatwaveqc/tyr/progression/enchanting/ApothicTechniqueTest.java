package io.github.heatwaveqc.tyr.progression.enchanting;

import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.TestFiles;
import io.github.heatwaveqc.tyr.progression.data.ActivationSpec;
import io.github.heatwaveqc.tyr.progression.data.PathJson;
import io.github.heatwaveqc.tyr.progression.foundation.EffectIndex;
import io.github.heatwaveqc.tyr.progression.foundation.EffectResolution;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipFile;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ApothicTechniqueTest {
    private static final Set<String> TECHNIQUES = Set.of(
            "boon_of_the_earth", "stable_footing", "scavenger", "knowledge_of_the_ages");

    @Test void eachNativeLevelRequiresItsOwnMatchingBook() throws IOException {
        var source = TestFiles.source("src/main/resources/config/tyr_progression/cultivation/enchantments.json");
        var branch = JsonParser.parseString(Files.readString(source)).getAsJsonObject()
                .getAsJsonArray("disciplines").get(0).getAsJsonObject();
        assertEquals("apothic_enchanting", branch.get("mod").getAsString());
        assertTrue(branch.get("independent").getAsBoolean());
        var missing = new HashSet<>(TECHNIQUES);
        try (var files = Files.list(TestFiles.source("build/verified-module-inputs/enchanting"));
             var jar = new ZipFile(files.filter(p -> p.getFileName().toString().startsWith("ApothicEnchanting-"))
                     .findFirst().orElseThrow().toFile())) {
            for (var entry : branch.getAsJsonArray("skills")) {
                var skill = entry.getAsJsonObject();
                String id = skill.get("id").getAsString();
                assertTrue(missing.remove(id), id);
                var effect = skill.getAsJsonArray("effects").get(0).getAsJsonObject();
                assertEquals("apothic_enchantment", effect.get("type").getAsString());
                assertEquals("apothic_enchanting:" + id, effect.get("target").getAsString());
                if (id.equals("knowledge_of_the_ages")) assertEquals("toggle", ActivationSpec.read(skill).mode());
                var offers = skill.getAsJsonArray("offers");
                var nativeEntry = jar.getEntry("data/apothic_enchanting/enchantment/" + id + ".json");
                try (var in = new InputStreamReader(jar.getInputStream(nativeEntry), StandardCharsets.UTF_8)) {
                    assertEquals(JsonParser.parseReader(in).getAsJsonObject().get("max_level").getAsInt(), offers.size(), id);
                }
                int level = 0;
                for (var price : offers) {
                    var offer = price.getAsJsonObject();
                    assertEquals("offer_book", offer.get("event").getAsString());
                    assertEquals(effect.get("target"), offer.get("target"));
                    assertEquals(++level, offer.get("count").getAsInt());
                }
            }
        }
        assertTrue(missing.isEmpty(), missing.toString());
    }

    private static Definition.Path path(String name, boolean bare, boolean unarmored) {
        return PathJson.read("test:monk", JsonParser.parseString("""
            {"schema":1,"rank_xp":[0,10],"skills":[{"id":"test:technique","max_rank":3,
              "effects":[{"type":"apothic_enchantment","target":"apothic_enchanting:%s",
                "empty_hand":%s,"unarmored":%s,"per_rank":1}]}]}
            """.formatted(name, bare, unarmored)).getAsJsonObject());
    }

    @Test void onlySupportedUnarmedTechniquesAreAccepted() {
        for (String name : TECHNIQUES) {
            assertDoesNotThrow(() -> path(name, true, true));
            assertThrows(IllegalArgumentException.class, () -> path(name, false, true));
            assertThrows(IllegalArgumentException.class, () -> path(name, true, false));
        }
        assertThrows(IllegalArgumentException.class, () -> path("life_mending", true, true));
    }

    private record State(Track owned, boolean emptyHand, boolean unarmored, boolean enabled)
            implements EffectResolution.Live {
        public Track track(String path) { return owned; }
        public boolean pathEligible(String path) { return true; }
        public boolean hasActivation(String path, String skill) { return true; }
        public boolean activationActive(String path, String skill) { return enabled; }
        public boolean effectEligible(String path, String skill, int index) { return true; }
        public boolean sprinting() { return false; }
        public boolean sneaking() { return false; }
    }

    @Test void knowledgeReadsTheLiveToggleAndEquipmentWithoutMintingLevels() {
        var path = path("knowledge_of_the_ages", true, true);
        var effects = EffectIndex.build(Map.of(path.id(), path), type -> null).type("apothic_enchantment");
        var joined = Track.empty().joinedAtRankOne(0);
        var learned = joined.withSkill("test:technique", 3, 0);
        EffectResolution.Occurrence<Integer> level = (id, effect, rank) -> rank;
        assertEquals(List.of(3), EffectResolution.resolve(effects, new State(learned, true, true, true), level));
        for (var state : List.of(new State(joined, true, true, true), new State(learned, true, true, false),
                new State(learned, false, true, true), new State(learned, true, false, true))) {
            assertTrue(EffectResolution.resolve(effects, state, level).isEmpty());
        }
    }
}
