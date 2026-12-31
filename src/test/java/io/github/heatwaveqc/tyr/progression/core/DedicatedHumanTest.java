package io.github.heatwaveqc.tyr.progression.core;

import static io.github.heatwaveqc.tyr.progression.core.DedicatedHuman.*;
import static org.junit.jupiter.api.Assertions.*;

import com.mojang.serialization.JsonOps;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.TestFiles;
import io.github.heatwaveqc.tyr.progression.state.LedgerTestRoundTrip;
import java.nio.file.Files;
import java.util.List;
import java.util.stream.Collectors;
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
    private static final String NS="tyr_progression:";
    private static final List<String> DEFAULT_COMPANIONS=List.of(NS+"beastfriend",NS+"hearthkeeper",B,C,NS+"smith");
    private static final JsonObject MATRIX=resource("combinations.json");
    private static final JsonObject WHITELIST=resource("unlimited_companions.json");
    private static final Set<String> REGISTERED=MATRIX.getAsJsonArray("professions").asList().stream()
        .map(item->NS+item.getAsString()).collect(Collectors.toUnmodifiableSet());
    private static final IdentityRules RULES=policy(MATRIX,WHITELIST);
    private static JsonObject resource(String name) {
        try{return JsonParser.parseString(Files.readString(TestFiles.processed(
            "data/tyr_progression/tyr_progression/"+name))).getAsJsonObject();}
        catch(java.io.IOException ex){throw new AssertionError(ex);}
    }
    private static IdentityRules policy(JsonObject matrix,JsonObject whitelist) {
        return IdentityRules.read(matrix,whitelist,REGISTERED,(a,b)->true);
    }
    private static JsonObject configured(List<String> ids) {
        var result=new JsonObject();
        var entries=new com.google.gson.JsonArray();
        ids.forEach(entries::add);
        result.add("professions",entries);
        return result;
    }
    private static String block(String path,Ledger ledger,Modes modes,Set<String> professions) {
        return joinBlocker(path,ledger,modes,professions,RULES);
    }
    private static boolean paused(String path,Ledger ledger,Modes modes,Set<String> professions,Snapshot forms) {
        return suspended(path,ledger,modes,professions,forms,RULES);
    }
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
        assertTrue(block(A,CORE.with(A,Track.empty().complete(UNLIMITED)),ON,JOBS).isEmpty());
        assertFalse(block(FORM,CORE,ON,JOBS).isEmpty());
        assertEquals("",block(A,CORE,ON,JOBS));
        assertFalse(block(C,TWO,OFF,JOBS).isEmpty());
        assertEquals("",block(C,TWO,ON,JOBS));
        assertFalse(block(OTHER,THREE,ON,JOBS).isEmpty());
    }
    @Test void everyWhitelistedProfessionCanJoinBeforeOrAfterButOnlyOneLateCompanion() {
        var classic=CORE.with(A,HELD);
        var graduated=HELD.complete(UNLIMITED);
        var unlimited=CORE.with(A,graduated);
        assertTrue(RULES.canUnlockUnlimited(classic,HUMAN,true));
        assertTrue(RULES.canUnlockUnlimited(classic,HUMAN,false));
        assertFalse(RULES.canUnlockUnlimited(CORE,HUMAN,true));
        for (String first:DEFAULT_COMPANIONS) {
            var before=classic.with(first,HELD);
            assertTrue(RULES.canUnlockUnlimited(before,HUMAN,true),first);
            assertFalse(RULES.canUnlockUnlimited(before,HUMAN,false),first);
            assertEquals("",block(first,unlimited,ON,REGISTERED),first);
            assertFalse(block(first,unlimited,OFF,REGISTERED).isEmpty(),first);
            var pair=before.with(A,RULES.graduation(before,graduated,HUMAN,true));
            assertTrue(RULES.canUnlockUnlimited(pair,HUMAN,true),first);
            assertFalse(paused(first,pair,reload(ON),REGISTERED,HUMAN),first);
            assertTrue(paused(first,pair,reload(OFF),REGISTERED,HUMAN),first);
            for (String second:DEFAULT_COMPANIONS) if (!first.equals(second)) {
                assertFalse(block(second,pair,ON,REGISTERED).isEmpty(),first+" + "+second);
                assertFalse(block(second,unlimited.with(first,HELD),ON,REGISTERED).isEmpty());
            }
            for (Presence p:Set.of(Presence.PRESENT,Presence.UNKNOWN)) {
                var forced=state(Form.GOETY_LICH,p);
                assertFalse(RULES.canUnlockUnlimited(before,forced,true));
                assertTrue(paused(first,pair,ON,REGISTERED,forced));
            }
        }
        for(String excluded:List.of(NS+"ronin",NS+"bare_zerker",FORM,OTHER)) {
            assertFalse(RULES.canUnlockUnlimited(classic.with(excluded,HELD),HUMAN,true));
            assertFalse(block(excluded,unlimited,ON,REGISTERED).isEmpty());
        }
    }

    @Test void everyDefaultPairRequiresItsExactFirstClassicGraduationAndRetainsState() {
        var classic=CORE.with(A,HELD);
        var graduated=HELD.complete(UNLIMITED);
        var paid=HELD.withSkill("test:rank",3,1).withCounter("test:trial",7);
        // Both companion orders of every pair, and each possible third enrollee.
        for(String first:DEFAULT_COMPANIONS)for(String second:DEFAULT_COMPANIONS)if(!first.equals(second)){
            var pair=Set.of(first,second);
            var before=classic.with(first,paid).with(second,HELD);
            assertTrue(RULES.canUnlockUnlimited(before,HUMAN,true),pair.toString());
            assertFalse(RULES.canUnlockUnlimited(before,HUMAN,false));
            assertFalse(RULES.canUnlockUnlimited(before,state(Form.GOETY_LICH,Presence.UNKNOWN),true));
            assertFalse(IdentityRules.witnessed(before.with(A,RULES.graduation(before,HELD,HUMAN,true)),pair));
            assertFalse(IdentityRules.witnessed(before.with(A,RULES.graduation(before,graduated,HUMAN,false)),pair));
            var after=LedgerTestRoundTrip.reload(before.with(A,RULES.graduation(before,graduated,HUMAN,true)));
            assertTrue(IdentityRules.witnessed(after,pair));
            assertTrue(RULES.canUnlockUnlimited(after,HUMAN,true));
            assertFalse(RULES.canUnlockUnlimited(before.with(A,graduated),HUMAN,true));
            var inactiveMonk=new Track(false,after.get(A).xp(),after.get(A).rank(),after.get(A).points(),
                after.get(A).skills(),after.get(A).milestones(),after.get(A).counters());
            assertTrue(RULES.canUnlockUnlimited(after.with(A,inactiveMonk),HUMAN,true),
                "Restore the exact legitimate predecessor");
            for(String third:Set.of(A,first,second)) {
                var modes=reload(afterChange(ON,before,REGISTERED,third));
                for(String companion:pair){
                    assertFalse(paused(companion,after,modes,REGISTERED,HUMAN));
                    assertTrue(paused(companion,after,choose(modes,false),REGISTERED,HUMAN));
                    assertTrue(paused(companion,after,modes,REGISTERED,state(Form.GOETY_LICH,Presence.PRESENT)));
                }
                assertFalse(paused(A,after,choose(modes,false),REGISTERED,HUMAN));
            }
            assertEquals(paid,after.get(first));
            for(String other:DEFAULT_COMPANIONS)if(!pair.contains(other)) {
                assertFalse(block(other,after,ON,REGISTERED).isEmpty());
                assertFalse(RULES.canUnlockUnlimited(before.with(other,HELD),HUMAN,true));
                assertFalse(RULES.canUnlockUnlimited(after.with(other,HELD),HUMAN,true));
                var altered=classic.with(first,paid).with(other,HELD).with(A,after.get(A));
                assertFalse(RULES.canUnlockUnlimited(altered,HUMAN,true));
                assertTrue(paused(first,altered,ON,REGISTERED,HUMAN));
                assertTrue(paused(other,altered,ON,REGISTERED,HUMAN));
                // An already-completed Monk never creates new proof after leaving/changing companions.
                assertEquals(after.get(A),RULES.graduation(altered,after.get(A),HUMAN,true));
            }
            var departed=classic.with(first,paid).with(A,after.get(A));
            assertFalse(block(second,departed,ON,REGISTERED).isEmpty(),"No second admission after actual graduation");
            assertFalse(block(OTHER,after,ON,REGISTERED).isEmpty());
            assertFalse(block(FORM,after,ON,REGISTERED).isEmpty());
        }
    }

    @Test void legacyReceiptCanOnlyRestoreTheOriginalSmithScholarPair() {
        String smith=NS+"smith";
        var original=HELD.complete(UNLIMITED).withCounter(NS+"classic/scholar_smith_before_unlimited",1);
        var classic=CORE.with(A,original);
        var legacy=LedgerTestRoundTrip.reload(classic.with(C,HELD).with(smith,HELD));
        assertTrue(RULES.canUnlockUnlimited(legacy,HUMAN,true));
        assertTrue(IdentityRules.witnessed(legacy,Set.of(C,smith)));
        assertFalse(paused(C,legacy,ON,REGISTERED,HUMAN));
        for(String other:DEFAULT_COMPANIONS)if(!Set.of(C,smith).contains(other)) {
            var altered=classic.with(C,HELD).with(other,HELD);
            assertFalse(IdentityRules.witnessed(altered,Set.of(C,other)));
            assertFalse(RULES.canUnlockUnlimited(altered,HUMAN,true));
            assertTrue(paused(C,altered,ON,REGISTERED,HUMAN));
            assertTrue(paused(other,altered,ON,REGISTERED,HUMAN));
        }
    }

    @Test void whitelistAndOrdinaryCompatibilityReloadKeepHeldSlotsButSuspendThenRestoreEffects() {
        var first=NS+"beastfriend";
        var second=NS+"hearthkeeper";
        var pair=Set.of(first,second);
        var companion=HELD.withSkill("test:rank",4,2).withCounter("test:receipt",9);
        var before=CORE.with(A,HELD).with(first,companion).with(second,HELD);
        var after=LedgerTestRoundTrip.reload(before.with(A,
            RULES.graduation(before,HELD.complete(UNLIMITED),HUMAN,true)));
        var reduced=policy(MATRIX,configured(DEFAULT_COMPANIONS.stream().filter(x->!x.equals(second)).toList()));
        var matrix=MATRIX.deepCopy();
        var groups=matrix.getAsJsonArray("combinations");
        for(int i=groups.size()-1;i>=0;i--){
            var entry=groups.get(i).getAsJsonArray();
            var ids=entry.asList().stream().map(x->NS+x.getAsString()).collect(Collectors.toSet());
            if(ids.equals(Set.of(A,first,second)))groups.remove(i);
        }
        var noTriple=policy(matrix,WHITELIST);
        var nativeBlocked=IdentityRules.read(MATRIX,WHITELIST,REGISTERED,
            (a,b)->!(Set.of(a,b).equals(pair)));
        for(var restriction:List.of(reduced,noTriple,nativeBlocked)) {
            assertFalse(restriction.canUnlockUnlimited(after,HUMAN,true));
            assertTrue(suspended(first,after,ON,REGISTERED,HUMAN,restriction));
            assertTrue(suspended(second,after,ON,REGISTERED,HUMAN,restriction));
            assertFalse(suspended(A,after,ON,REGISTERED,HUMAN,restriction));
            for(String third:DEFAULT_COMPANIONS)if(!pair.contains(third))
                assertFalse(joinBlocker(third,after,ON,REGISTERED,restriction).isEmpty());
            assertEquals(companion,after.get(first));
            assertTrue(IdentityRules.witnessed(after,pair));
            assertEquals(after,LedgerTestRoundTrip.reload(after));
            assertFalse(paused(first,after,ON,REGISTERED,HUMAN));
            assertFalse(paused(second,after,ON,REGISTERED,HUMAN));
        }
        var one=policy(MATRIX,configured(List.of(first)));
        assertTrue(one.canUnlockUnlimited(CORE.with(A,HELD).with(first,companion),HUMAN,true));
        assertFalse(one.canUnlockUnlimited(CORE.with(A,HELD).with(second,HELD),HUMAN,true));
        var removedSingle=CORE.with(A,HELD.complete(UNLIMITED)).with(second,companion);
        assertTrue(suspended(second,removedSingle,ON,REGISTERED,HUMAN,one));
        assertFalse(joinBlocker(first,removedSingle,ON,REGISTERED,one).isEmpty());
        assertEquals(companion,removedSingle.get(second));
        var empty=policy(MATRIX,configured(List.of()));
        assertTrue(empty.canUnlockUnlimited(CORE.with(A,HELD),HUMAN,true));
        assertFalse(empty.canUnlockUnlimited(before,HUMAN,true));
        // Listing another genuine profession cannot bypass the whole-set matrix.
        var invalidPair=policy(MATRIX,configured(List.of(NS+"ronin",NS+"bare_zerker")));
        assertTrue(invalidPair.availableUnlimitedCompanions().isEmpty());
        assertFalse(invalidPair.canUnlockUnlimited(CORE.with(A,HELD).with(NS+"ronin",HELD),HUMAN,true));
    }

    @Test void aConfiguredCustomProfessionRequiresItsOwnOrdinaryMatrixMembership() {
        String custom="example:artisan";
        var matrix=MATRIX.deepCopy();
        matrix.getAsJsonArray("professions").add(custom);
        var professions=new java.util.HashSet<>(REGISTERED);
        professions.add(custom);
        var whitelist=configured(List.of(custom));
        var incompatible=IdentityRules.read(matrix,whitelist,professions,(a,b)->true);
        assertTrue(incompatible.availableUnlimitedCompanions().isEmpty());
        var pair=new com.google.gson.JsonArray();
        pair.add("monk");
        pair.add(custom);
        matrix.getAsJsonArray("combinations").add(pair);
        var allowed=IdentityRules.read(matrix,whitelist,professions,(a,b)->true);
        assertEquals(Set.of(custom),allowed.availableUnlimitedCompanions());
        var classic=CORE.with(A,HELD);
        assertTrue(allowed.canUnlockUnlimited(classic.with(custom,HELD),HUMAN,true));
        assertEquals("",joinBlocker(custom,classic.with(A,HELD.complete(UNLIMITED)),ON,professions,allowed));
        var blocked=IdentityRules.read(matrix,whitelist,professions,(a,b)->false);
        assertFalse(blocked.canUnlockUnlimited(classic.with(custom,HELD),HUMAN,true));
    }

    @Test void malformedAndNonProfessionWhitelistEntriesAreRejectedBeforePublication() {
        for(var ids:List.of(List.of(A),List.of(FORM),List.of("bad:missing"),List.of(B,B),List.of("hunter")))
            assertThrows(IllegalArgumentException.class,()->policy(MATRIX,configured(ids)));
        assertThrows(IllegalArgumentException.class,()->policy(MATRIX,new JsonObject()));
        assertThrows(IllegalArgumentException.class,()->policy(MATRIX,
            JsonParser.parseString("{\"professions\":[false]}").getAsJsonObject()));
        assertThrows(IllegalArgumentException.class,()->IdentityRules.read(MATRIX,configured(List.of(B)),
            Set.of(A,C),(a,b)->true));
    }

    @Test void reversibleChoiceAndEveryForcedFormPreserveTheExactThirdSlot() {
        for (var third : Set.of(A,B,C)) {
            var saved=reload(afterChange(ON,THREE,JOBS,third));
            var paused=reload(choose(saved,false));
            assertFalse(block(OTHER,THREE,paused,JOBS).isEmpty());
            assertEquals("",block(FORM,THREE,paused,JOBS));
            for (var id : Set.of(A,B,C)) {
                assertEquals(id.equals(third),paused(id,THREE,paused,JOBS,HUMAN));
                assertFalse(paused(id,THREE,choose(paused,true),JOBS,HUMAN));
                for (var form : Form.values()) {
                    var forced=state(form,Presence.PRESENT);
                    assertFalse(choiceBlocker(THREE,paused,JOBS,forced).isEmpty());
                    assertEquals(id.equals(third),paused(id,THREE,saved,JOBS,forced));
                    assertEquals(id.equals(third),paused(id,THREE,paused,JOBS,forced));
                    assertFalse(paused(id,THREE,saved,JOBS,HUMAN));
                }
            }
            assertTrue(paused(third,THREE.with(FORM,HELD),saved,JOBS,HUMAN));
            assertTrue(paused(third,THREE,saved,JOBS,state(Form.GOETY_LICH,Presence.UNKNOWN)));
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
        assertTrue(paused(C,THREE,off,JOBS,HUMAN));
        var removed=afterChange(off,TWO,JOBS,"");
        assertFalse(block(OTHER,TWO,removed,JOBS).isEmpty());
        var other=TWO.with(OTHER,HELD);
        var updated=afterChange(choose(removed,true),other,JOBS,OTHER);
        assertTrue(paused(OTHER,other,choose(updated,false),JOBS,HUMAN));
        assertFalse(chosen(afterChange(updated,Ledger.empty(),JOBS,"")));
    }
}
