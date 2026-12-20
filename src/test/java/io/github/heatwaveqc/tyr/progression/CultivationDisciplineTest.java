package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.data.Cultivation;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Exercise provider isolation and single-rank sacrifices with the bundled data and real assembly. */
class CultivationDisciplineTest {
    private static final String ROOT = "tyr_progression:unlimited/";
    @TempDir Path directory;

    private JsonObject assembled(String... providers) throws IOException {
        var input = TestFiles.source("src/main/resources/data/tyr_progression/tyr_progression/paths/monk.json");
        var tree = JsonParser.parseString(Files.readString(input)).getAsJsonObject();
        var modules = new JsonArray();
        modules.add("realms");
        modules.add("practice");
        modules.add("early");
        var mods = Set.of(providers);
        Cultivation.assemble(tree, modules, directory,
            mod -> mod.equals("apotheosis") ? "8.9.0" : mods.contains(mod) ? UnlimitedCultivationTest.installed(mod) : null);
        return tree;
    }

    private static JsonObject find(JsonObject tree, String section, String id) {
        for (var entry : tree.getAsJsonArray(section))
            if (entry.getAsJsonObject().get("id").getAsString().equals(ROOT + id)) return entry.getAsJsonObject();
        return null;
    }

    @Test void wholeArmorIsOneRankAndEveryPieceIsNeeded() throws IOException {
        var tree = assembled("botania");
        var skill = find(tree,"skills","manasteel_weave");
        assertEquals(1,skill.get("max_rank").getAsInt());
        var last = skill.getAsJsonArray("auto_achievements").get(0).getAsString();
        assertEquals(ROOT + "manasteel_weave_4",last);
        var pieces = new String[]{"helmet","chestplate","leggings","boots"};
        for (int i = 1; i <= pieces.length; i++) {
            var deed = find(tree,"milestones","manasteel_weave_" + i);
            var payment = deed.getAsJsonArray("criteria").get(0).getAsJsonObject();
            assertEquals("offer_item",payment.get("event").getAsString());
            assertEquals("botania:manasteel_" + pieces[i-1],
                    payment.get("target").getAsString());
            if (i > 1) assertEquals(ROOT + "manasteel_weave_" + (i-1),
                    deed.getAsJsonArray("after").get(0).getAsString());
        }
    }

    @Test void onlyInstalledSchoolsReceiveTheirOwnBonuses() throws IOException {
        var tree = assembled("ars_nouveau");
        assertNull(find(tree,"skills","iron_reservoir"));
        assertNull(find(tree,"skills","ars_conflux_mastery"));
        assertNull(find(tree,"skills","boundless_reservoir"));
        var reserve = find(tree,"skills","ars_reservoir");
        assertEquals(0,reserve.get("base_cost").getAsInt());
        assertEquals(1,reserve.getAsJsonArray("effects").size());
        assertEquals("ars_nouveau:ars_nouveau.perk.max_mana",
                reserve.getAsJsonArray("effects").get(0).getAsJsonObject().get("attribute").getAsString());
        assertNotNull(find(assembled("ars_nouveau","ars_conflux"),"skills","ars_conflux_mastery"));
    }
}
