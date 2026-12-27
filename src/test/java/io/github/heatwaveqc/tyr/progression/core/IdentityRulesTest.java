package io.github.heatwaveqc.tyr.progression.core;

import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.TestFiles;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.*;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IdentityRulesTest {
    private static final String NS = "tyr_progression:";
    private static final Track OWNED = Track.empty().joinedAtRankOne(0).withSkill("test:art",4,1).withCounter("test:receipt",7);

    private static IdentityRules policy() throws Exception {
        var file = TestFiles.processed("data/tyr_progression/tyr_progression/combinations.json");
        return IdentityRules.read(JsonParser.parseString(Files.readString(file)).getAsJsonObject());
    }

    @Test void unlimitedExcludesEveryOtherSpecializationInBothDirections() throws Exception {
        var human = Snapshot.allAbsent();
        String monk = NS+"monk";
        var classic = Ledger.empty().with(BaselinePaths.CORE,OWNED).with(monk,OWNED);
        var unlimited = classic.with(monk,OWNED.complete(DedicatedHuman.UNLIMITED));
        assertTrue(IdentityRules.canUnlockUnlimited(classic,human));
        assertFalse(IdentityRules.unlimited(classic));
        assertTrue(IdentityRules.unlimited(unlimited));
        assertFalse(IdentityRules.unlimitedBlocks(unlimited,BaselinePaths.CORE));
        assertFalse(IdentityRules.unlimitedBlocks(unlimited,monk));
        var rules = policy();
        assertTrue(rules.permits(Set.of("monk","cave_dragon","sea_dragon"),"forest_dragon",""));
        for (String id : rules.identities()) {
            if (id.equals("monk")) continue;
            String requested = NS+id;
            assertFalse(IdentityRules.canUnlockUnlimited(classic.with(requested,OWNED),human),id);
            assertTrue(IdentityRules.unlimitedBlocks(unlimited,requested),id);
            assertFalse(IdentityRules.unlimitedBlocks(classic,requested),id);
        }
        for (Form form : Form.values()) {
            var states = new EnumMap<>(human.states());
            for (Presence state : Set.of(Presence.PRESENT,Presence.UNKNOWN)) {
                states.put(form,state);
                assertFalse(IdentityRules.canUnlockUnlimited(classic,new Snapshot(states)),form.name());
            }
        }
        assertEquals(OWNED,classic.get(monk));
        assertEquals(4,unlimited.get(monk).skillRank("test:art"));
        assertEquals(7,unlimited.get(monk).criterionCount("test:receipt"));
    }

    @Test void lossOfEitherLichdomRequiresRestorationAndCannotAuthorizeFreshScholar() throws Exception {
        var rules = policy();
        var states = new EnumMap<>(Snapshot.allAbsent().states());
        states.put(Form.GOETY_LICH,Presence.PRESENT);
        states.put(Form.FORBIDDEN_MAGIC_LICH,Presence.PRESENT);
        assertTrue(rules.permits(Set.of("gilded","goety_lich","forbidden_magic_lich"),"scholar",""));
        for (Form cured : Set.of(Form.GOETY_LICH,Form.FORBIDDEN_MAGIC_LICH)) {
            String remaining = cured == Form.GOETY_LICH ? "forbidden_magic_lich" : "goety_lich";
            assertFalse(rules.permits(Set.of("gilded",remaining),"scholar",""));
            for (Presence loss : Set.of(Presence.ABSENT,Presence.UNKNOWN)) {
                states.put(cured,loss);
                assertTrue(IdentityRules.scholarRestoration(new Snapshot(states)).contains("Restore both lichdoms"));
            }
            states.put(cured,Presence.PRESENT);
            assertEquals("",IdentityRules.scholarRestoration(new Snapshot(states)));
        }
    }
}
