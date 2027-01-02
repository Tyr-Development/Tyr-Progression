package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.data.Cultivation;
import io.github.heatwaveqc.tyr.progression.foundation.AttributeProjectionPolicy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
        modules.add("foundations");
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

    @Test void nativeDisciplineReceiptsAreProviderScoped() throws IOException {
        var input=TestFiles.source("src/main/resources/data/tyr_progression/tyr_progression/paths/monk.json");
        for(boolean loaded:new boolean[]{true,false}){
            var tree=JsonParser.parseString(Files.readString(input)).getAsJsonObject();
            var modules=new JsonArray();
            List.of("realms","practice","late").forEach(modules::add);
            Cultivation.assemble(tree,modules,directory,mod->switch(mod){
                case "apotheosis" -> "8.9.0";
                case "aura" -> loaded?"0.2.1+1.21.1":null;
                case "thaumaturge" -> loaded?"1.1.1":null;
                case "pastel" -> loaded?"1.1.5.5":null;
                case "curios" -> loaded?"9":null;
                default -> null;
            },id->id.equals("pastel:resonance")?1:0);
            for(String key:List.of("azure_dike_ring","azure_dike_belt","azuresque_dike_core","resonance","thaumaturge_wand","runic_head","runic_chest","runic_legs","runic_feet","forbidden_fruit","nightfalls_blade"))
                assertEquals(loaded,find(tree,"skills",key)!=null,key);
            if(!loaded)continue;
            var groups=tree.getAsJsonArray("discipline_mastery");
            assertEquals(2,groups.size());
            assertFalse(groups.toString().contains("runic_"));
            assertFalse(groups.toString().contains("nightfalls_blade"));
            assertFalse(find(tree,"milestones","forbidden_fruit_1").toString().contains("sacrifice_purchased_slot"));
            assertEquals("tyr_progression:material_strike",find(tree,"skills","nightfalls_blade")
                .getAsJsonObject("activation").get("exclusive_group").getAsString());
            assertEquals(4,groups.get(0).getAsJsonArray().size());
            assertTrue(groups.get(1).getAsJsonArray().asList().stream().anyMatch(e->e.getAsString().equals(ROOT+"vis_discipline_3")));
            assertEquals("offer_book",find(tree,"milestones","resonance_1").getAsJsonArray("criteria")
                .get(0).getAsJsonObject().get("event").getAsString());
            assertEquals("tyr_progression:intrinsic_focus",find(tree,"skills","thaumaturge_wand")
                .getAsJsonObject("activation").get("exclusive_group").getAsString());
        }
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

    @Test void foundationsUseBestEquipmentPerAttributeAndKeepOrdinaryAugments() throws IOException {
        var raw = assembled("forbidden_arcanus","rootsclassic");
        assertEquals(1,raw.getAsJsonArray("lane_order").asList().stream()
            .filter(name -> name.getAsString().equals("Foundation Cultivation")).count());
        var path = TestPaths.read("tyr_progression:monk",raw);
        var armor = "foundation/minecraft/generic.armor";
        var weapon = "foundation/minecraft/generic.attack_damage";
        for (var order : List.of(List.of("draco_arcanus_foundation","tyr_foundation"),
                                 List.of("tyr_foundation","draco_arcanus_foundation"),
                                 List.of("draco_arcanus_foundation"))) {
            var amounts = new HashMap<String,Double>();
            var projection = new AttributeProjectionPolicy.Selection(c ->
                assertNull(amounts.put(c.occurrence(),c.amount()),"duplicated modifier"));
            var learned = new ArrayList<>(order);
            learned.add("engraved_foundation");
            learned.add("diamond_body");
            for (String name : learned) {
                var effect = path.skill(ROOT + name).effects().getFirst();
                projection.accept(effect,AttributeProjectionPolicy.Config.decode(effect).contribution(name,1));
            }
            projection.finish();
            var bonus = path.skill(ROOT + "diamond_body").effects().getFirst().amountPerRank();
            assertEquals(Map.of(armor,order.size()==2 ? 17d : 10d,weapon,4d,"diamond_body",bonus),amounts);
        }
        var effect = find(raw,"skills","tyr_foundation").getAsJsonArray("effects").get(0).getAsJsonObject();
        effect.addProperty("operation","add_multiplied_base");
        assertThrows(IllegalArgumentException.class,() -> TestPaths.read("tyr_progression:monk",raw));
    }
}
