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
            "boon_of_the_earth", "stable_footing", "scavenger", "knowledge_of_the_ages",
            "natures_blessing","tempting","growth_serum","icy_thorns","rebounding");
    private static final Map<String,Integer> DYNAMIC = Map.of(
            "natures_blessing",3,"tempting",1,"growth_serum",1,"icy_thorns",3,"rebounding",3);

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
                if (Set.of("knowledge_of_the_ages","tempting","icy_thorns","rebounding").contains(id))
                    assertEquals("toggle", ActivationSpec.read(skill).mode());
                var nativeEntry = jar.getEntry("data/apothic_enchanting/enchantment/" + id + ".json");
                int cap;
                try (var in = new InputStreamReader(jar.getInputStream(nativeEntry), StandardCharsets.UTF_8)) {
                    cap=JsonParser.parseReader(in).getAsJsonObject().get("max_level").getAsInt();
                }
                if (DYNAMIC.containsKey(id)) {
                    // UnlimitedCultivationTest verifies the assembled receipts with the supplied registry caps.
                    assertEquals(effect.get("target"),skill.get("native_book"));
                    assertEquals(DYNAMIC.get(id).intValue(),cap,id);
                    assertFalse(skill.has("offers"));
                    continue;
                }
                var offers = skill.getAsJsonArray("offers");
                assertEquals(cap,offers.size(),id);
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

    private record State(Track owned, boolean emptyHand, boolean unarmored, Set<String> enabled)
            implements EffectResolution.Live {
        State(Track owned,boolean emptyHand,boolean unarmored,boolean on) {
            this(owned,emptyHand,unarmored,on?Set.of("test:technique"):Set.of());
        }
        public Track track(String path) { return owned; }
        public boolean pathEligible(String path) { return true; }
        public boolean hasActivation(String path, String skill) { return true; }
        public boolean activationActive(String path, String skill) { return enabled.contains(skill); }
        public boolean effectEligible(String path, String skill, int index) { return true; }
        public boolean sprinting() { return false; }
        public boolean sneaking() { return false; }
    }

    @Test void eachSwitchOnlyControlsItsOwnEffect() {
        var names=List.of("tempting","icy_thorns","rebounding");
        var tree=JsonParser.parseString("{\"schema\":1,\"rank_xp\":[0,10],\"skills\":[]}").getAsJsonObject();
        var track=Track.empty().joinedAtRankOne(0);
        for (String name:names) {
            tree.getAsJsonArray("skills").add(JsonParser.parseString("""
                {"id":"test:%s","max_rank":1,"effects":[{"type":"apothic_enchantment",
                  "target":"apothic_enchanting:%s","empty_hand":true,"unarmored":true,"per_rank":1}]}
                """.formatted(name,name)));
            track=track.withSkill("test:"+name,1,0);
        }
        var path=PathJson.read("test:monk",tree);
        var effects=EffectIndex.build(Map.of(path.id(),path),type->null).type("apothic_enchantment");
        for(int mask=0;mask<8;mask++){
            var active=new HashSet<String>();
            var expected=new HashSet<String>();
            for(int i=0;i<3;i++) if((mask&(1<<i))!=0){
                active.add("test:"+names.get(i));
                expected.add("apothic_enchanting:"+names.get(i));
            }
            var selected=EffectResolution.resolve(effects,new State(track,true,true,active),
                    (id,effect,rank)->effect.selector());
            assertEquals(expected.size(),selected.size());
            assertEquals(expected,Set.copyOf(selected));
        }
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
