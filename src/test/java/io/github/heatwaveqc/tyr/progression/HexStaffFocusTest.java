package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.data.ActivationSpec;
import io.github.heatwaveqc.tyr.progression.data.Cultivation;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HexStaffFocusTest {
    private static final String STAFF = "tyr_progression:unlimited/hex_staff";
    @TempDir Path overrides;

    private JsonObject assembled(String version) throws IOException {
        var file = TestFiles.source("src/main/resources/data/tyr_progression/tyr_progression/paths/monk.json");
        var tree = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        var modules = new JsonArray();
        modules.add("realms");
        modules.add("practice");
        modules.add("late");
        Cultivation.assemble(tree, modules, overrides, mod -> switch (mod) {
            case "apotheosis" -> "8.9.0";
            case "hexcasting" -> version;
            default -> null;
        });
        return tree;
    }

    private static JsonObject row(JsonObject tree, String section, String id) {
        for (var item : tree.getAsJsonArray(section))
            if (id.equals(item.getAsJsonObject().get("id").getAsString())) return item.getAsJsonObject();
        return null;
    }

    @Test void staffIsAnExclusiveBarehandFocusEarnedWithOneNativeStaff() throws IOException {
        var tree = assembled("0.11.1-19+neoforge.1.21.1");
        var skill = row(tree, "skills", STAFF);
        assertEquals(0, skill.get("base_cost").getAsInt());
        assertEquals(1, skill.get("max_rank").getAsInt());
        assertEquals("tyr_progression:intrinsic_focus", ActivationSpec.read(skill).exclusiveGroup());
        var effect = skill.getAsJsonArray("effects").get(0).getAsJsonObject();
        assertEquals("path_power", effect.get("type").getAsString());
        assertEquals("monk/hex_staff", effect.getAsJsonObject("params").get("power").getAsString());
        assertTrue(effect.get("empty_hand").getAsBoolean());
        assertTrue(effect.get("unarmored").getAsBoolean());
        String receipt = skill.getAsJsonArray("auto_achievements").get(0).getAsString();
        var deed = row(tree, "milestones", receipt);
        var cost = deed.getAsJsonArray("criteria").get(0).getAsJsonObject();
        assertEquals("offer_item", cost.get("event").getAsString());
        assertEquals("#hexcasting:staves", cost.get("target").getAsString());
        assertEquals(1, cost.get("count").getAsInt());
        assertEquals("apotheosis:progression/frontier", deed.getAsJsonObject("eligibility").get("id").getAsString());
    }

    @Test void missingOrUnsupportedHexDoesNotConsumeStaffsOrAdvertiseItsGrid() throws IOException {
        for (String version : new String[]{null,"0.11.1-18+neoforge.1.21.1"}) {
            var tree = assembled(version);
            assertNull(row(tree, "skills", STAFF));
            assertNull(row(tree, "milestones", STAFF + "_1"));
        }
    }
}
