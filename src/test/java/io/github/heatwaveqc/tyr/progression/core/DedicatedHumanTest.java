package io.github.heatwaveqc.tyr.progression.core;

import static io.github.heatwaveqc.tyr.progression.core.DedicatedHuman.*;
import static org.junit.jupiter.api.Assertions.*;

import com.mojang.serialization.JsonOps;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.*;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Modes;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.util.EnumMap;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DedicatedHumanTest {
    private static final String A="tyr_progression:monk", B="tyr_progression:hunter", C="tyr_progression:scholar";
    private static final String OTHER="test:fourth", FORM="tyr_progression:gilded";
    private static final Set<String> JOBS=Set.of(A,B,C,OTHER);
    private static final Track HELD=Track.empty().joinedAtRankOne(0);
    private static final Ledger CORE=Ledger.empty().with(BaselinePaths.CORE,HELD);
    private static final Ledger TWO=CORE.with(A,HELD).with(B,HELD);
    private static final Ledger THREE=TWO.with(C,HELD.withSkill("test:rank",3,0).withCounter("test:trial",7));
    private static final Modes OFF=Modes.empty(), ON=choose(OFF,true);
    private static final Snapshot HUMAN=Snapshot.allAbsent();

    private static Snapshot state(Form form, Presence presence) {
        var map=new EnumMap<>(HUMAN.states());
        map.put(form,presence);
        return new Snapshot(map);
    }
    private static Modes reload(Modes modes) {
        var json=Modes.CODEC.encodeStart(JsonOps.INSTANCE,modes).getOrThrow();
        return Modes.CODEC.parse(JsonOps.INSTANCE,json).getOrThrow();
    }
    @Test void coreChoicePermitsUnlimitedButNeverBypassesForms() {
        assertFalse(choiceBlocker(Ledger.empty(),OFF,JOBS,HUMAN).isEmpty());
        assertEquals("",choiceBlocker(TWO,OFF,JOBS,HUMAN));
        assertFalse(choiceBlocker(CORE.with(FORM,HELD),OFF,JOBS,HUMAN).isEmpty());
        assertTrue(choiceBlocker(CORE.with(A,HELD.complete(UNLIMITED)),OFF,JOBS,HUMAN).isEmpty());
        assertTrue(joinBlocker(A,CORE.with(A,Track.empty().complete(UNLIMITED)),ON,JOBS).isEmpty());
        assertFalse(joinBlocker(FORM,CORE,ON,JOBS).isEmpty());
        assertEquals("",joinBlocker(A,CORE,ON,JOBS));
        assertFalse(joinBlocker(C,TWO,OFF,JOBS).isEmpty());
        assertEquals("",joinBlocker(C,TWO,ON,JOBS));
        assertFalse(joinBlocker(OTHER,THREE,ON,JOBS).isEmpty());
    }
    @Test void unlimitedCompanionsNeedTheChoiceAndTheTripleNeedsTheOriginalGraduation() {
        String smith="tyr_progression:smith";
        var jobs=Set.of(A,C,smith,B);
        var classic=CORE.with(A,HELD);
        var graduated=HELD.complete(UNLIMITED);
        var unlimited=CORE.with(A,graduated);
        assertTrue(IdentityRules.canUnlockUnlimited(classic,HUMAN,true));
        assertFalse(IdentityRules.canUnlockUnlimited(CORE,HUMAN,true));
        assertTrue(IdentityRules.canUnlockUnlimited(TWO,HUMAN,true));
        for (String first:Set.of(B,C,smith)) {
            assertTrue(IdentityRules.canUnlockUnlimited(classic.with(first,HELD),HUMAN,true));
            assertEquals("",joinBlocker(first,unlimited,ON,jobs));
            assertFalse(joinBlocker(first,unlimited,OFF,jobs).isEmpty());
            var pair=unlimited.with(first,HELD);
            for (String second:Set.of(B,C,smith)) if (!first.equals(second))
                assertFalse(joinBlocker(second,pair,ON,jobs).isEmpty());
            assertFalse(IdentityRules.canUnlockUnlimited(classic.with(first,HELD),HUMAN,false));
            assertTrue(suspended(first,pair,OFF,jobs,HUMAN));
            assertFalse(suspended(first,pair,reload(ON),jobs,HUMAN));
            assertTrue(suspended(first,pair,ON,jobs,state(Form.GOETY_LICH,Presence.PRESENT)));
            assertTrue(suspended(first,pair,ON,jobs,state(Form.GOETY_LICH,Presence.UNKNOWN)));
        }
        var before=classic.with(C,THREE.get(C)).with(smith,HELD);
        assertTrue(IdentityRules.canUnlockUnlimited(before,HUMAN,true));
        assertFalse(IdentityRules.canUnlockUnlimited(before,HUMAN,false));
        assertFalse(IdentityRules.witnessed(before.with(A,IdentityRules.graduation(before,HELD))));
        var after=before.with(A,IdentityRules.graduation(before,graduated));
        assertTrue(IdentityRules.witnessed(after));
        assertFalse(joinBlocker(B,after,ON,jobs).isEmpty());
        assertFalse(IdentityRules.canUnlockUnlimited(before.with(A,Track.empty().complete(UNLIMITED)),HUMAN,true));
        assertTrue(IdentityRules.canUnlockUnlimited(after,HUMAN,true));
        for (String third:Set.of(A,C,smith)) {
            var saved=reload(afterChange(ON,before,jobs,third));
            for (String id:Set.of(A,C,smith)) {
                assertEquals(!id.equals(A),suspended(id,after,choose(saved,false),jobs,HUMAN));
                assertEquals(!id.equals(A),suspended(id,after,saved,jobs,state(Form.GOETY_LICH,Presence.PRESENT)));
                assertFalse(suspended(id,after,saved,jobs,HUMAN));
            }
        }
        assertEquals(3,after.get(C).skillRank("test:rank"));
        assertEquals(7,after.get(C).criterionCount("test:trial"));
    }
    @Test void hunterCompanionIsNeverAnAdditionalUnlimitedTriple() {
        String smith="tyr_progression:smith";
        var jobs=Set.of(A,B,C,smith,OTHER);
        var classic=CORE.with(A,HELD);
        var hunter=HELD.withSkill("test:hunter_rank",3,1).withCounter("test:trial",7);
        var before=classic.with(B,hunter);
        var graduated=IdentityRules.graduation(before,HELD.complete(UNLIMITED));
        var after=before.with(A,graduated);
        assertFalse(IdentityRules.witnessed(after));
        assertTrue(IdentityRules.canUnlockUnlimited(before,HUMAN,true));
        assertTrue(IdentityRules.canUnlockUnlimited(after,HUMAN,true));
        assertFalse(IdentityRules.canUnlockUnlimited(after,HUMAN,false));
        assertFalse(suspended(B,after,reload(ON),jobs,HUMAN));
        assertTrue(suspended(B,after,reload(OFF),jobs,HUMAN));
        assertEquals(hunter,after.get(B));
        assertFalse(joinBlocker(OTHER,after,ON,jobs).isEmpty());
        assertFalse(joinBlocker(FORM,after,ON,jobs).isEmpty());
        for (String other:Set.of(C,smith)) {
            var classicTriple=before.with(other,HELD);
            assertFalse(IdentityRules.canUnlockUnlimited(classicTriple,HUMAN,true));
            assertFalse(joinBlocker(other,after,ON,jobs).isEmpty());
            assertFalse(joinBlocker(B,classic.with(A,graduated).with(other,HELD),ON,jobs).isEmpty());
            var formerlyWitnessed=classic.with(C,HELD).with(smith,HELD);
            var oldReceipt=IdentityRules.graduation(formerlyWitnessed,graduated);
            var invalid=classicTriple.with(A,oldReceipt);
            assertTrue(IdentityRules.witnessed(invalid));
            assertFalse(IdentityRules.canUnlockUnlimited(invalid,HUMAN,true));
            assertTrue(suspended(B,invalid,ON,jobs,HUMAN));
            assertTrue(suspended(other,invalid,ON,jobs,HUMAN));
            assertFalse(suspended(A,invalid,ON,jobs,HUMAN));
            assertEquals(hunter,invalid.get(B));
        }
    }
    @Test void reversibleChoiceAndEveryForcedFormPreserveTheExactThirdSlot() {
        for (var third : Set.of(A,B,C)) {
            var saved=reload(afterChange(ON,THREE,JOBS,third));
            var paused=reload(choose(saved,false));
            assertFalse(joinBlocker(OTHER,THREE,paused,JOBS).isEmpty());
            assertEquals("",joinBlocker(FORM,THREE,paused,JOBS));
            for (var id : Set.of(A,B,C)) {
                assertEquals(id.equals(third),suspended(id,THREE,paused,JOBS,HUMAN));
                assertFalse(suspended(id,THREE,choose(paused,true),JOBS,HUMAN));
                for (var form : Form.values()) {
                    var forced=state(form,Presence.PRESENT);
                    assertFalse(choiceBlocker(THREE,paused,JOBS,forced).isEmpty());
                    assertEquals(id.equals(third),suspended(id,THREE,saved,JOBS,forced));
                    assertEquals(id.equals(third),suspended(id,THREE,paused,JOBS,forced));
                    assertFalse(suspended(id,THREE,saved,JOBS,HUMAN));
                }
            }
            assertTrue(suspended(third,THREE.with(FORM,HELD),saved,JOBS,HUMAN));
            assertTrue(suspended(third,THREE,saved,JOBS,state(Form.GOETY_LICH,Presence.UNKNOWN)));
            assertEquals(3,THREE.get(C).skillRank("test:rank"));
            assertEquals(7,THREE.get(C).criterionCount("test:trial"));
        }
    }
    @Test void replacingPrimarySlotsCannotSmuggleAnIncompatibleProfessionThroughSuspension() {
        var policy=new IdentityRules(Set.of("monk","hunter","scholar","ronin","gilded"),
            Set.of(Set.of("monk","hunter","scholar"), Set.of("hunter","ronin")));
        var jobs=Set.of(A,B,C,"tyr_progression:ronin");
        var reserved=Set.of(A,B);
        assertTrue(policy.permitsProfession(reserved,jobs,C));
        assertFalse(policy.permitsProfession(reserved,jobs,"tyr_progression:ronin"));
        assertTrue(policy.permitsProfession(reserved,jobs,FORM));
    }
    @Test void actualDepartureAllowsADifferentThirdButSwitchingOffDoesNot() {
        var saved=afterChange(ON,THREE,JOBS,C);
        var off=choose(saved,false);
        assertTrue(suspended(C,THREE,off,JOBS,HUMAN));
        var removed=afterChange(off,TWO,JOBS,"");
        assertFalse(joinBlocker(OTHER,TWO,removed,JOBS).isEmpty());
        var other=TWO.with(OTHER,HELD);
        var updated=afterChange(choose(removed,true),other,JOBS,OTHER);
        assertTrue(suspended(OTHER,other,choose(updated,false),JOBS,HUMAN));
        assertFalse(chosen(afterChange(updated,Ledger.empty(),JOBS,"")));
    }
}
