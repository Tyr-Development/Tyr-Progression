package io.github.heatwaveqc.tyr.progression.core;

import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.TestFiles;
import io.github.heatwaveqc.tyr.progression.compat.physiology.NativePhysiologyPolicy.*;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.Set;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IdentityRulesTest {
    private static final String NS = "tyr_progression:";
    private static final Track OWNED = Track.empty().joinedAtRankOne(0).withSkill("test:art",4,1).withCounter("test:receipt",7);

    private static IdentityRules policy() throws Exception {
        var file = TestFiles.processed("data/tyr_progression/tyr_progression/combinations.json");
        var matrix=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        var whitelist=JsonParser.parseString(Files.readString(TestFiles.processed("data/tyr_progression/tyr_progression/unlimited_companions.json"))).getAsJsonObject();
        var professions=matrix.getAsJsonArray("professions").asList().stream()
            .map(row->NS+row.getAsString()).collect(java.util.stream.Collectors.toUnmodifiableSet());
        return IdentityRules.read(matrix,whitelist,professions,(a,b)->true);
    }

    @Test void unlimitedWithoutDedicatedHumanExcludesEveryOtherSpecializationInBothDirections() throws Exception {
        var rules = policy();
        var human = Snapshot.allAbsent();
        String monk = NS+"monk";
        var classic = Ledger.empty().with(BaselinePaths.CORE,OWNED).with(monk,OWNED);
        var unlimited = classic.with(monk,OWNED.complete(DedicatedHuman.UNLIMITED));
        assertTrue(rules.canUnlockUnlimited(classic,human,false));
        assertFalse(IdentityRules.unlimited(classic));
        assertTrue(IdentityRules.unlimited(unlimited));
        assertFalse(rules.unlimitedBlocks(unlimited,BaselinePaths.CORE,false));
        assertFalse(rules.unlimitedBlocks(unlimited,monk,false));
        assertTrue(rules.permits(Set.of("monk","cave_dragon","sea_dragon"),"forest_dragon",""));
        for (String id : rules.identities()) {
            if (id.equals("monk")) continue;
            String requested = NS+id;
            assertFalse(rules.canUnlockUnlimited(classic.with(requested,OWNED),human,false),id);
            assertTrue(rules.unlimitedBlocks(unlimited,requested,false),id);
            assertFalse(rules.unlimitedBlocks(classic,requested,false),id);
        }
        for (Form form : Form.values()) {
            var states = new EnumMap<>(human.states());
            for (Presence state : Set.of(Presence.PRESENT,Presence.UNKNOWN)) {
                states.put(form,state);
                assertFalse(rules.canUnlockUnlimited(classic,new Snapshot(states),false),form.name());
            }
        }
        assertEquals(OWNED,classic.get(monk));
        assertEquals(4,unlimited.get(monk).skillRank("test:art"));
        assertEquals(7,unlimited.get(monk).criterionCount("test:receipt"));
    }

    @Test void onlyTheRiteReplacesHunterAndAllRemainingIdentitiesStillMatter() throws Exception {
        var rules=policy();
        var pair=Set.of("hunter","beastfriend");
        assertFalse(rules.permitsJoin(pair,"spawn","",false));
        assertTrue(rules.permitsJoin(pair,"spawn","",true));
        assertTrue(rules.permitsJoin(Set.of("hunter"),"spawn","",true));
        assertFalse(rules.permitsJoin(Set.of("hunter","monk"),"spawn","",true));
        assertFalse(rules.permitsJoin(Set.of("hunter"),"vampire","",true));
        assertFalse(rules.permits(Set.of("spawn"),"hunter",""));
    }

    @Test void beastfriendSurvivesEitherCureAndRestorationInEveryOrder() throws Exception {
        var rules=policy();
        var members=List.of("gilded","goety_lich","forbidden_magic_lich","beastfriend");
        for(int bits=0;bits<16;bits++){
            var held=new java.util.HashSet<String>();
            for(int i=0;i<4;i++)if((bits & (1<<i))!=0)held.add(members.get(i));
            for(String next:members)if(!held.contains(next))
                assertTrue(rules.permits(held,next,""),held+" + "+next);
        }
    }

    @Test void shippedAllegiancesUseVillageRaidersAndActualGildedKin() throws Exception {
        var root=TestFiles.processed("data/tyr_progression/tags/entity_type/ronin_allies.json").getParent();
        var groups=new java.util.HashMap<String,Set<String>>();
        for(String name:List.of("ronin_allies","ronin_enemies","ronin_allies/gilded","gilded_piglin_allies")){
            var tag=JsonParser.parseString(Files.readString(root.resolve(name+".json"))).getAsJsonObject();
            var values=new java.util.HashSet<String>();
            for(var value:tag.getAsJsonArray("values"))assertTrue(values.add(value.getAsString()));
            groups.put(name,values);
        }
        assertTrue(groups.get("ronin_allies").containsAll(Set.of("minecraft:villager","minecraft:iron_golem")));
        assertTrue(groups.get("ronin_enemies").containsAll(Set.of("minecraft:pillager","minecraft:ravager")));
        assertTrue(java.util.Collections.disjoint(groups.get("ronin_allies"),groups.get("ronin_enemies")));
        assertEquals(Set.of("#tyr_progression:gilded_piglin_allies"),groups.get("ronin_allies/gilded"));
        assertTrue(groups.get("gilded_piglin_allies").contains("minecraft:piglin"));
        assertTrue(java.util.Collections.disjoint(groups.get("gilded_piglin_allies"),groups.get("ronin_enemies")));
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
