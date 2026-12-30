package io.github.heatwaveqc.tyr.progression;

import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.data.HunterMutationPolicy;
import io.github.heatwaveqc.tyr.progression.data.PathJson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HunterMutationPolicyTest {
    private static final String CONFIG = """
        {"schema":1,"rank_xp":[0,20],
          "hunter_mutations":{"target_duration_ticks":720000,
            "exhaustion_per_mutation_tick":0.0005,
            "maximum_amplifier":3,
            "effect_blacklist":["minecraft:absorption","minecraft:saturation"]}}
        """;

    @Test void defaultPilotHasTenHourTargetAndBlacklist() {
        var source = JsonParser.parseString(CONFIG).getAsJsonObject();
        HunterMutationPolicy p = HunterMutationPolicy.parse(source);
        assertNotNull(p);
        assertEquals(720000,p.targetDurationTicks());
        assertEquals(0.0005f,p.exhaustionPerMutationTick());
        assertEquals(3,p.maximumAmplifier());
        assertTrue(p.eligible("minecraft:speed",false));
        assertFalse(p.eligible("minecraft:absorption",false));
        assertFalse(p.eligible("modded:instant_effect",true));
        assertTrue(p.eligible("modded:ordinary",false));
        assertTrue(p.moddedEffectWhitelist().isEmpty());
        assertEquals(2,TestPaths.read("test:mutagenic_hunter",source).maxRank());
    }

    @Test void vanillaDenyAndModdedOptInAreIndependent(){
        var root=JsonParser.parseString(CONFIG.replace("effect_blacklist","vanilla_effect_blacklist")).getAsJsonObject();
        var settings=root.getAsJsonObject("hunter_mutations");
        settings.add("modded_effect_whitelist",JsonParser.parseString("[\"example:blessing\"]"));
        var policy=HunterMutationPolicy.parse(root);
        assertTrue(policy.eligible("minecraft:speed",false));
        assertTrue(policy.eligible("minecraft:poison",false)); // not denied in this test datapack
        assertFalse(policy.eligible("minecraft:saturation",false));
        assertTrue(policy.eligible("example:blessing",false));
        assertFalse(policy.eligible("example:blessing",true));
        assertFalse(policy.eligible("example:other",false));
        settings.add("modded_effect_whitelist",JsonParser.parseString("[\"minecraft:speed\"]"));
        assertThrows(IllegalArgumentException.class,()->HunterMutationPolicy.parse(root));
        settings.add("modded_effect_whitelist",JsonParser.parseString("[\"example:blessing\",\"example:blessing\"]"));
        assertThrows(IllegalArgumentException.class,()->HunterMutationPolicy.parse(root));
        settings.add("modded_effect_whitelist",JsonParser.parseString("[]"));
        settings.add("vanilla_effect_blacklist",JsonParser.parseString("[\"example:blessing\"]"));
        assertThrows(IllegalArgumentException.class,()->HunterMutationPolicy.parse(root));
    }

    @Test void packDenialSuspendsSavedMutationAndBeatsExplicitPermission(){
        String id="apothic_attributes:flying";
        var policy=HunterMutationPolicy.parse(JsonParser.parseString(CONFIG).getAsJsonObject());
        var restricted=policy.withAdditionalDenials(java.util.Set.of(id));
        assertTrue(policy.eligible(id,false));
        assertTrue(restricted.eligible("apothic_attributes:knowledge",false));
        assertFalse(restricted.eligible(id,false));
        assertFalse(restricted.eligible("minecraft:absorption",false));
        var legacy=new HunterMutationPolicy(720000,0.0005f,3,java.util.Set.of(id),java.util.Set.of(id));
        assertFalse(legacy.eligible(id,false));
        var saved=io.github.heatwaveqc.tyr.progression.state.HunterMutationState.empty().credit(id,0,720000,720000);
        var ledger=io.github.heatwaveqc.tyr.progression.state.MutationLedger.empty().with("test:path",saved);
        assertEquals(-1,ledger.amplifier(id,java.util.Map.of("test:path",restricted),key->true));
        assertEquals(0,ledger.amplifier(id,java.util.Map.of("test:path",policy),key->true));
        assertEquals(720000,saved.progress(id,0));
    }

    @Test void explicitEmptyLegacyWhitelistStillRestricts(){
        var root=JsonParser.parseString(CONFIG).getAsJsonObject();
        root.getAsJsonObject("hunter_mutations").add("modded_effect_whitelist",JsonParser.parseString("[]"));
        assertFalse(HunterMutationPolicy.parse(root).eligible("test:other",false));
    }

    @Test void invalidConfigurationFailsClosed() {
        for (String broken : new String[]{
            CONFIG.replace("720000","0"),
            CONFIG.replace("0.0005","-0.01"),
            CONFIG.replace("0.0005","1000"),
            CONFIG.replace("maximum_amplifier\":3","maximum_amplifier\":100"),
            CONFIG.replace("minecraft:saturation","invalid_effect"),
            CONFIG.replace("\"minecraft:saturation\"","\"minecraft:absorption\"")
        }) assertThrows(IllegalArgumentException.class,() -> TestPaths.read(
            "test:bad_mutation",JsonParser.parseString(broken).getAsJsonObject()));
    }

    @Test void shippedHunterSpecLoadsAndPreservesNoSlotCap() throws Exception {
        String file = "data/tyr_progression/tyr_progression/paths/hunter.json";
        try(var input = HunterMutationPolicyTest.class.getClassLoader().getResourceAsStream(file)) {
            assertNotNull(input);
            var json = JsonParser.parseReader(new java.io.InputStreamReader(input,
                java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            TestPaths.read("tyr_progression:hunter",json);
            var p = HunterMutationPolicy.parse(json);
            assertEquals(720000,p.targetDurationTicks());
            assertEquals(0.0005f,p.exhaustionPerMutationTick());
            assertFalse(p.eligible("minecraft:saturation",false));
            assertTrue(p.eligible("minecraft:night_vision",false));
            assertTrue(p.eligible("apothic_attributes:knowledge",false));
            assertFalse(p.eligible("tombstone:ghostly_shape",false));
        }
    }
}
