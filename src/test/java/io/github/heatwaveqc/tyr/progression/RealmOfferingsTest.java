package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.data.PresentationSpec;
import io.github.heatwaveqc.tyr.progression.data.RankPurchaseSpec;
import io.github.heatwaveqc.tyr.progression.data.RealmOfferings;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Realm challenges grant only equipment credit. The pack's native advancement remains authoritative. */
class RealmOfferingsTest {
    private static final String GRADUATION = "tyr_progression:classic/unlimited_unlocked";
    private static final String CRITERION = "tyr_progression_monk_mastery";
    private static final String PREFIX = "apotheosis:progression/";
    private static final List<String> REALMS = List.of("frontier", "ascent", "summit", "pinnacle", "mythic");

    private static JsonObject read(String file) throws IOException {
        var path = TestFiles.source("src/main/resources/" + file);
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static JsonObject entry(JsonObject path, String field, String id) {
        for (var row : path.getAsJsonArray(field)) {
            if (id.equals(row.getAsJsonObject().get("id").getAsString())) return row.getAsJsonObject();
        }
        throw new AssertionError("Missing " + field + " entry for " + id);
    }

    @Test void offeringsMatchTheVerifiedNativeRarityMaterials() throws IOException {
        var config = read("config/tyr_progression/cultivation/realms.json").getAsJsonArray("realm_offerings");
        var rarities = List.of("common", "uncommon", "rare", "epic", "mythic");
        assertEquals(rarities.size(), config.size());
        try (var files = Files.list(TestFiles.source("build/verified-module-inputs/enchanting"));
             var jar = new ZipFile(files.filter(p -> p.getFileName().toString().startsWith("Apotheosis-"))
                 .findFirst().orElseThrow().toFile())) {
            for (int i = 0; i < rarities.size(); i++) {
                var file = jar.getEntry("data/apotheosis/rarities/" + rarities.get(i) + ".json");
                try (var in = new InputStreamReader(jar.getInputStream(file), StandardCharsets.UTF_8)) {
                    var nativeMaterial = JsonParser.parseReader(in).getAsJsonObject().get("material");
                    var offer = config.get(i).getAsJsonObject();
                    assertEquals(REALMS.get(i), offer.get("realm").getAsString());
                    assertEquals(nativeMaterial, offer.get("item"));
                }
            }
        }
    }

    @Test void fiveExplicitOfferingsHaveFourIndependentEquipmentGrants() throws IOException {
        var path = read("data/tyr_progression/tyr_progression/paths/monk.json");
        var config = read("config/tyr_progression/cultivation/realms.json");
        path.add("realm_offerings", config.get("realm_offerings"));
        RealmOfferings.apply(path);
        var grants = RankPurchaseSpec.grants(path).stream().filter(g -> g.criterion().equals(CRITERION)).toList();
        assertEquals(4, grants.size());
        for (int i = 0; i < REALMS.size(); i++) {
            String realm = REALMS.get(i);
            String id = "tyr_progression:unlimited/offer_" + realm;
            var skill = entry(path, "skills", id);
            var node = PresentationSpec.parse(skill);
            assertEquals("unlimited", node.phase());
            assertEquals("Apotheosis", node.lane());
            assertEquals(0, skill.get("base_cost").getAsInt());
            assertEquals(id, skill.getAsJsonArray("auto_achievements").get(0).getAsString());
            var deed = entry(path, "milestones", id);
            assertEquals(GRADUATION, deed.getAsJsonArray("after").get(0).getAsString());
            assertTrue(deed.get("strict_order").getAsBoolean());
            assertEquals(1, deed.getAsJsonArray("criteria").size());
            var cost = deed.getAsJsonArray("criteria").get(0).getAsJsonObject();
            assertEquals("offer_item", cost.get("event").getAsString());
            assertEquals(config.getAsJsonArray("realm_offerings").get(i).getAsJsonObject().get("item"), cost.get("target"));
            assertEquals(5, cost.get("count").getAsInt());
            var gate = deed.getAsJsonObject("eligibility").getAsJsonArray("conditions");
            if (i > 0) {
                assertEquals("advancement", gate.get(0).getAsJsonObject().get("type").getAsString());
                assertEquals(PREFIX + REALMS.get(i - 1), gate.get(0).getAsJsonObject().get("id").getAsString());
            }
            if (realm.equals("mythic")) {
                assertEquals(1, gate.size());
                continue;
            }
            var missing = gate.get(gate.size() - 1).getAsJsonObject();
            assertEquals("missing_criterion", missing.get("type").getAsString());
            assertEquals(PREFIX + realm, missing.get("id").getAsString());
            assertEquals(CRITERION, missing.get("criterion").getAsString());
            var grant = grants.get(i);
            assertEquals(PREFIX + realm, grant.advancement());
            assertEquals("and", grant.when().getAsJsonObject().get("type").getAsString());
            var conditions = grant.when().getAsJsonObject().getAsJsonArray("conditions");
            assertEquals(i == 0 ? 2 : 3, conditions.size());
            if (i > 0) assertEquals(gate.get(0), conditions.get(0));
            assertEquals(GRADUATION, conditions.get(conditions.size() - 2).getAsJsonObject().get("id").getAsString());
            var receipt = conditions.get(conditions.size() - 1).getAsJsonObject();
            assertEquals("milestone", receipt.get("type").getAsString());
            assertEquals("tyr_progression:monk", receipt.get("path").getAsString());
            assertEquals(id, receipt.get("id").getAsString());
        }
    }
}
