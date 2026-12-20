package io.github.heatwaveqc.tyr.progression.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PathAssemblyTest {
    static final String ID = "tyr_progression:scholar";
    @TempDir Path directory;

    static String resource(String name) throws IOException {
        try (var stream = PathAssemblyTest.class.getResourceAsStream(name)) {
            assertNotNull(stream, name);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    static String template() throws IOException {
        return resource("/config/tyr_progression/paths/scholar.toml");
    }

    static JsonObject catalog() throws IOException {
        return JsonParser.parseString(resource("/data/tyr_progression/tyr_progression/skill_catalog.json")).getAsJsonObject();
    }

    @Test void sharedDefinitionsCreateIndependentTrees() throws Exception {
        var definitions = catalog();
        var original = definitions.deepCopy();
        Files.writeString(directory.resolve("scholar.toml"), template());
        Files.writeString(directory.resolve("second.toml"), template().replace(ID, "test:second"));
        var paths = PathAssembly.load(directory, definitions);
        assertEquals(2, paths.size());
        for (var path : paths.entrySet()) {
            String root = path.getKey() + "/";
            var skills = path.getValue().getAsJsonArray("skills");
            assertEquals(4, skills.size());
            var soft = skills.get(0).getAsJsonObject();
            assertEquals(root + "soft_shoes", soft.get("id").getAsString());
            var effects = soft.getAsJsonArray("effects");
            assertEquals(.06, effects.get(0).getAsJsonObject().get("per_rank").getAsDouble());
            effects.remove(0);
            var low = skills.get(1).getAsJsonObject();
            assertEquals(soft.get("id"), low.getAsJsonArray("requires_skills").get(0));
            var gates = RankPurchaseSpec.gates(low, 5);
            assertEquals(5, gates.size());
            for (var gate : gates) {
                assertEquals("Soft Shoes 2", gate.label());
                var condition = gate.when().getAsJsonObject().getAsJsonArray("conditions").get(0).getAsJsonObject();
                assertEquals("skill_rank", condition.get("type").getAsString());
                assertEquals(path.getKey(), condition.get("path").getAsString());
                assertEquals(soft.get("id"), condition.get("id"));
                assertEquals(2, condition.get("minimum").getAsInt());
            }
            var eyes = skills.get(3).getAsJsonObject();
            assertEquals(0, eyes.get("base_cost").getAsInt());
            var receipt = path.getValue().getAsJsonArray("milestones").get(0).getAsJsonObject().get("id");
            assertEquals(root + "eyes_adjusted/deed", receipt.getAsString());
            assertEquals(receipt, eyes.getAsJsonArray("auto_achievements").get(0));
        }
        assertEquals(original, definitions);
    }

    @Test void invalidSelectionsRejectWholeCandidateWithFilename() throws Exception {
        String source = template();
        var definitions = catalog();
        Files.writeString(directory.resolve("good.toml"), source.replace(ID, "test:other"));
        var file = directory.resolve("pilot.toml");
        for (String invalid : List.of(source.replace("sneak_speed", "missing"),
                source.replace("outlast_darkness", "missing"), source.replace("soft_shoes = 2", "soft_shoes = 6"),
                source.replace("soft_shoes = 2", "unknown = 1"), source.replace("low_profile", "soft_shoes"),
                source.replace("levels = 1", "levels = 2"), source.replace("levels = 5", "levels = 0"),
                source.replace("requires =", "requieres ="))) {
            Files.writeString(file, invalid);
            var ex = assertThrows(IllegalArgumentException.class, () -> PathAssembly.load(directory, definitions));
            assertTrue(ex.getMessage().contains("pilot.toml"), ex.getMessage());
        }
        Files.writeString(file, source.replace(ID, "test:other"));
        assertThrows(IllegalArgumentException.class, () -> PathAssembly.load(directory, definitions));
    }
}
