package io.github.heatwaveqc.tyr.progression.data;

import io.github.heatwaveqc.tyr.progression.core.ChannelEngine;
import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.model.XpChannel;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static io.github.heatwaveqc.tyr.progression.data.PathAssemblyTest.*;
import static org.junit.jupiter.api.Assertions.*;

class PathAssemblyEngineTest {
    @TempDir Path directory;

    @Test void ordinaryEngineBindsPurchasesAndOneFreeDeedPerPath() throws Exception {
        var mxp = XpChannel.mxp(1.02);
        var systems = Map.of(XpChannel.MXP, mxp);
        String other = "test:other";
        Files.writeString(directory.resolve("pilot.toml"), template());
        Files.writeString(directory.resolve("other.toml"), template().replace(ID, other));
        var raw = PathAssembly.load(directory, catalog());
        var path = PathJson.read(ID, ChannelConfig.treeInput(raw.get(ID), systems));
        var second = PathJson.read(other, ChannelConfig.treeInput(raw.get(other), systems));
        var config = ChannelConfig.bind(systems, Map.of(ID, path, other, second), raw);
        assertTrue(PathRegistry.expirationTargets(Map.of(), systems).isEmpty());
        assertEquals(Set.of("minecraft:darkness"), PathRegistry.expirationTargets(Map.of(ID, path), systems));
        assertEquals(15, path.skills().stream().mapToInt(s -> s.maxRank() * s.baseCost()).sum());
        String soft = ID + "/soft_shoes", low = ID + "/low_profile", eyes = ID + "/eyes_adjusted";
        assertEquals(List.of(soft), path.skill(low).requiresSkills());
        assertEquals(5, RankPurchaseGate.read(raw.get(ID).getAsJsonArray("skills").get(1).getAsJsonObject(), 5).size());
        var ledger = ChannelEngine.join(ChannelEngine.join(Ledger.empty(), path, mxp), second, mxp);
        ledger = ChannelEngine.magic(ledger, mxp, "test:fund", null, 5000, 5000, true, true);
        assertSame(ledger, ChannelEngine.buy(ledger, path, config, eyes));
        assertSame(ledger, ChannelEngine.buy(ledger, path, config, low));
        ledger = ChannelEngine.buy(ChannelEngine.buy(ledger, path, config, soft), path, config, soft);
        ledger = ChannelEngine.buy(ledger, path, config, low);
        var view = ChannelEngine.view(ledger, path, config);
        assertEquals(2, view.skillRank(soft));
        assertEquals(1, view.skillRank(low));
        assertEquals(0, view.skillRank(eyes));
        var deed = path.milestones().getFirst();
        var expired = new Signal("effect_expired", "minecraft:darkness", Set.of());
        assertSame(view, ProgressionMath.collectMilestoneCriteria(path, view, Signal.external("minecraft:darkness")));
        assertSame(view, ProgressionMath.collectMilestoneCriteria(path, view,
            new Signal("effect_expired", "minecraft:poison", Set.of())));
        var tracked = ProgressionMath.collectMilestoneCriteria(path, view, expired);
        assertEquals(1, tracked.criterionCount(ProgressionMath.counterKey(deed.id(), 0)));
        var done = ProgressionMath.completeMilestone(tracked, deed);
        assertSame(done, ProgressionMath.collectMilestoneCriteria(path, done, expired));
        ledger = ledger.with(ID, done);
        assertEquals(1, ChannelEngine.view(ledger, path, config).skillRank(eyes));
        assertEquals(0, ChannelEngine.view(ledger, second, config).skillRank(other + "/eyes_adjusted"));
        assertEquals(0, ChannelEngine.view(ledger, second, config).skillRank(other + "/soft_shoes"));
    }

    @Test void fieldworkCountsOnlySuccessfulCompletionsBeforeJoiningScholar() throws Exception {
        var raw = com.google.gson.JsonParser.parseString(resource(
            "/data/tyr_progression/tyr_progression/paths/core.json")).getAsJsonObject();
        var mxp = XpChannel.mxp(1.02);
        var core = PathJson.read("tyr_progression:core", ChannelConfig.treeInput(raw, Map.of(XpChannel.MXP, mxp)));
        var deed = core.milestones().stream().filter(m -> m.id().equals("tyr_progression:field_archaeology"))
            .findFirst().orElseThrow();
        assertEquals(15, deed.criteria().getFirst().count());
        assertEquals(0, deed.xp());
        assertEquals(0, deed.points());
        var ledger = ChannelEngine.join(Ledger.empty(), core, mxp);
        var state = ledger.get(core.id());
        var key = ProgressionMath.counterKey(deed.id(), 0);
        var completed = Signal.external("tyr_progression:brush_completed");
        assertSame(state, ProgressionMath.collectMilestoneCriteria(core, state, Signal.external("test:loot_open")));
        for (int count = 1; count <= 16; count++) {
            state = ProgressionMath.collectMilestoneCriteria(core, state, completed);
            assertEquals(Math.min(count, 15), state.criterionCount(key));
        }
        assertEquals(0, ledger.get(core.id()).criterionCount(key));
        var done = ProgressionMath.completeMilestone(state, deed);
        assertSame(done, ProgressionMath.collectMilestoneCriteria(core, done, completed));
        assertFalse(ledger.get(ID).joined());
    }

    @Test void bothAdvancementsAndFieldworkAreRequiredOnlyAtEntry() throws Exception {
        var file = directory.resolve("pilot.toml");
        Files.writeString(file, template());
        var raw = PathAssembly.load(directory, catalog()).get(ID);
        assertTrue(raw.get("profession").getAsBoolean());
        assertFalse(raw.has("eligibility"));
        var gate = raw.getAsJsonObject("entry_when");
        assertNotNull(Eligibility.parse(gate));
        var conditions = gate.getAsJsonArray("conditions");
        assertEquals(3, conditions.size());
        var fieldwork = conditions.get(2).getAsJsonObject();
        assertEquals("milestone", fieldwork.get("type").getAsString());
        assertEquals("tyr_progression:core", fieldwork.get("path").getAsString());
        assertEquals("tyr_progression:field_archaeology", fieldwork.get("id").getAsString());
        var expected = Set.of("minecraft:nether/brew_potion", "minecraft:story/enchant_item");
        for (int i = 0; i < 2; i++) assertEquals("advancement", conditions.get(i).getAsJsonObject().get("type").getAsString());
        assertEquals(expected, Set.of(conditions.get(0).getAsJsonObject().get("id").getAsString(),
            conditions.get(1).getAsJsonObject().get("id").getAsString()));

        // Use deterministic conditions to exercise the same assembly and condition evaluator offline.
        for (int mask = 0; mask < 8; mask++) {
            var definitions = catalog();
            int bit = 1;
            for (String key : List.of("tyr_progression:local_brewery", "tyr_progression:enchanter", "tyr_progression:field_archaeology")) {
                var condition = definitions.getAsJsonObject("conditions").getAsJsonObject(key);
                boolean earned = (mask & bit) != 0;
                condition.addProperty("type", earned ? "always" : "not");
                if (!earned) condition.add("condition", com.google.gson.JsonParser.parseString("{\"type\":\"always\"}"));
                bit <<= 1;
            }
            var tree = PathAssembly.load(directory, definitions).get(ID);
            assertEquals(mask == 7, Eligibility.parse(tree.get("entry_when")).test(null));
        }
        Files.writeString(file, template().replace("tyr_progression:enchanter", "test:unknown"));
        assertThrows(IllegalArgumentException.class, () -> PathAssembly.load(directory, catalog()));
        Files.writeString(file, template().replaceAll("(?m)^entry_conditions = .*", ""));
        assertFalse(PathAssembly.load(directory, catalog()).get(ID).has("entry_when"));
    }

    @Test void existingGraphValidatorRejectsCycle() throws Exception {
        Files.writeString(directory.resolve("cycle.toml"), template()
            .replace("id = \"soft_shoes\"", "id = \"soft_shoes\"\nrequires = { low_profile = 1 }"));
        var raw = PathAssembly.load(directory, catalog()).get(ID);
        var tree = ChannelConfig.treeInput(raw, Map.of(XpChannel.MXP, XpChannel.mxp(1.02)));
        var error = assertThrows(IllegalArgumentException.class, () -> PathJson.read(ID, tree));
        assertTrue(error.getMessage().contains("Cyclic"), error.getMessage());
    }
}
