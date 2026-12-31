package io.github.heatwaveqc.tyr.progression.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.core.BaselinePaths;
import io.github.heatwaveqc.tyr.progression.core.ChannelEngine;
import io.github.heatwaveqc.tyr.progression.core.WizardUpgrade;
import io.github.heatwaveqc.tyr.progression.foundation.EffectIndex;
import io.github.heatwaveqc.tyr.progression.foundation.EffectResolution;
import io.github.heatwaveqc.tyr.progression.foundation.MagicSkillMath;
import io.github.heatwaveqc.tyr.progression.foundation.NativeTimingMath;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.model.XpChannel;
import io.github.heatwaveqc.tyr.progression.mxp.core.AnsThriftMath;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class WizardCastingTest {
    @TempDir Path directory;
    private static final String PATH = BaselinePaths.CORE;
    private static final String SHARD = "minecraft:amethyst_shard", CLOCK = "minecraft:clock";
    private static final String COST = "magic_cost_discount", TIMER = "magic_cooldown_reduction";
    private static final Map<String,String> FULL = Map.of("goety","3.2.3","ars_nouveau","5.14.0",
        "ars_conflux","0.1.56","irons_spellbooks","1.21.1-3.16.4","ars_n_spells","3.4.3","irons_lib","1.21.1-2.4.0");

    private static JsonObject source(Map<String,String> versions) throws Exception {
        try (var raw = WizardCastingTest.class.getResourceAsStream("/data/tyr_progression/tyr_progression/paths/core.json")) {
            assertNotNull(raw);
            var tree = JsonParser.parseReader(new InputStreamReader(raw,StandardCharsets.UTF_8)).getAsJsonObject();
            WizardCasting.selectProviders(tree,versions::get);
            return tree;
        }
    }

    private static Definition.Path parse(JsonObject tree) {
        return PathJson.read(PATH,ChannelConfig.treeInput(tree,Map.of(XpChannel.MXP,XpChannel.mxp(1.02))));
    }

    @Test void copiedDefaultsAndFreshGraduationKeepOneAutomaticTrack() throws Exception {
        var raw = source(FULL);
        var path = parse(raw);
        var config = PathAssembly.configured(directory,BundledPathsTest.catalog()).get(PATH);
        var selected = config.getAsJsonArray("include_skills").asList().stream().map(v -> v.getAsString()).toList();
        assertEquals(path.skills().size(),selected.size());
        assertEquals(Set.copyOf(selected),Set.copyOf(path.skills().stream().map(Definition.Skill::id).toList()));
        var legacy = new ArrayList<>(selected);
        legacy.removeAll(List.of(WizardCasting.CRYSTAL, WizardCasting.CLOCK));
        legacy.addAll(WizardUpgrade.RETIRED);
        assertEquals(selected,WizardCasting.selection(legacy));
        assertEquals(List.of("mod:custom"),WizardCasting.selection(List.of("tyr_progression:core_warding","mod:custom")));
        assertEquals("automatic",raw.get("enrollment").getAsString());
        var newbie = BaselinePaths.reconcile(Ledger.empty(),true);
        assertFalse(newbie.get(PATH).joined());
        var mxp = XpChannel.mxp(1.02);
        var graduate = ChannelEngine.join(BaselinePaths.reconcile(newbie,false),path,mxp);
        assertTrue(graduate.get(PATH).joined());
        assertFalse(BaselinePaths.hasSpecialist(graduate));
        assertSame(graduate,ChannelEngine.join(BaselinePaths.reconcile(graduate,false),path,mxp));
    }

    @Test void missingOrUnverifiedProvidersCannotSellUnbackedRanks() throws Exception {
        for (var versions : List.of(Map.<String,String>of(),Map.of("goety","3.2.2","ars_nouveau","unknown"))) {
            var tree = parse(source(versions));
            assertNull(tree.skill(WizardCasting.CRYSTAL));
            assertNull(tree.skill(WizardCasting.CLOCK));
            assertNotNull(tree.skill("tyr_progression:tmm_magic_thrift_1"));
        }
        var ars = parse(source(Map.of("ars_nouveau","5.14.0")));
        assertNull(ars.skill(WizardCasting.CLOCK));
        assertEquals("ars_nouveau:spell",ars.skill(WizardCasting.CRYSTAL).effects().getFirst().selector());
        var mismatch = parse(source(Map.of("ars_nouveau","5.14.0","ars_n_spells","3.4.3")));
        assertNull(mismatch.skill(WizardCasting.CRYSTAL));
        var goety = parse(source(Map.of("goety","3.2.3")));
        for (String id : List.of(WizardCasting.CRYSTAL, WizardCasting.CLOCK)) {
            assertEquals(1,goety.skill(id).effects().size());
            assertEquals("goety:spell",goety.skill(id).effects().getFirst().selector());
        }
    }

    @Test void offhandChoiceChangesNativeSpellQuotesAndNewCooldownsOnly() throws Exception {
        var raw = source(FULL);
        var tree = parse(raw);
        var index = EffectIndex.build(Map.of(PATH,tree),type -> type);
        var gates = new HashMap<String,String>();
        for (var row : raw.getAsJsonArray("skills")) {
            var skill = row.getAsJsonObject();
            String id = skill.get("id").getAsString();
            if (!Set.of(WizardCasting.CRYSTAL,WizardCasting.CLOCK).contains(id)) continue;
            var effects = skill.getAsJsonArray("effects");
            assertEquals(3,effects.size());
            for (int i=0; i<effects.size(); i++) {
                var condition = effects.get(i).getAsJsonObject().getAsJsonObject("when");
                assertNotNull(Eligibility.parse(condition));
                assertEquals("equipped",condition.get("type").getAsString());
                assertEquals("offhand",condition.get("slot").getAsString());
                gates.put(id+"/"+i,condition.get("target").getAsString());
            }
        }
        for (int rank=0; rank<=3; rank++) {
            var track = Track.empty().joinedAtRankOne(0).withSkill(WizardCasting.CRYSTAL,rank,0)
                .withSkill(WizardCasting.CLOCK,rank,0);
            var crystal = new Loadout(track,gates,SHARD);
            var clock = new Loadout(track,gates,CLOCK);
            for (String provider : List.of("irons_spellbooks:spell","ars_nouveau:spell","goety:spell")) {
                double cost = crystal.rate(index,COST,provider);
                double cooldown = clock.rate(index,TIMER,provider);
                assertEquals(100-3*rank,Math.round(100*AnsThriftMath.factor(cost)));
                assertEquals(100-3*rank,MagicSkillMath.goetySettlementQuote(100,cost,1));
                assertEquals(100-5*rank,NativeTimingMath.cooldown(100,cooldown));
                assertEquals(0,clock.rate(index,COST,provider));
                assertEquals(0,crystal.rate(index,TIMER,provider));
                assertEquals(0,crystal.rate(index,"magic_cast_time_reduction",provider));
            }
        }
        var trained = Track.empty().joinedAtRankOne(0).withSkill(WizardCasting.CRYSTAL,3,0)
            .withSkill("tyr_progression:tmm_magic_thrift_1",5,0);
        assertEquals(.39,new Loadout(trained,gates,SHARD).rate(index,COST,"irons_spellbooks:spell"),1e-9);
        assertEquals(.30,new Loadout(trained,gates,"").rate(index,COST,"irons_spellbooks:spell"),1e-9);
        assertEquals(.30,new Loadout(trained,gates,SHARD).rate(index,COST,"psi:cad_cast"),1e-9);
    }

    private record Loadout(Track owned, Map<String,String> gates, String offhand) implements EffectResolution.Live {
        public Track track(String path) { return owned; }
        public boolean pathEligible(String path) { return true; }
        public boolean hasActivation(String path,String skill) { return false; }
        public boolean activationActive(String path,String skill) { return false; }
        public boolean sprinting() { return false; }
        public boolean sneaking() { return false; }
        public boolean emptyHand() { return false; }
        public boolean unarmored() { return false; }
        public boolean effectEligible(String path,String skill,int index) {
            return offhand.equals(gates.getOrDefault(skill+"/"+index,offhand));
        }
        double rate(EffectIndex index,String type,String provider) {
            return EffectResolution.resolve(index.type(type),this,(id,fx,rank) ->
                fx.selector().equals(provider) ? fx.amountPerRank()*rank : 0d)
                .stream().mapToDouble(Double::doubleValue).sum();
        }
    }
}
