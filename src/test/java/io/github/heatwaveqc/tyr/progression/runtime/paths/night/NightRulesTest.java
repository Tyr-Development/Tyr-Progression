package io.github.heatwaveqc.tyr.progression.runtime.paths.night;

import static org.junit.jupiter.api.Assertions.*;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.JsonParser;
import io.github.heatwaveqc.tyr.progression.TestFiles;
import io.github.heatwaveqc.tyr.progression.foundation.BloodCapacityPolicy;
import io.github.heatwaveqc.tyr.progression.foundation.BloodSkillMath;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Approved JAWR gates, rank budgets and native boundaries independent of optional jars. */
class NightRulesTest {
    @Test void activeAfflictionIsRequiredEvenAfterJoining() throws Exception {
        for (String form : List.of("vampire","werewolf")) {
            var base=TestFiles.source("src/main/resources");
            var source=new TomlParser().parse(Files.readString(base.resolve("config/tyr_progression/paths/"+form+".toml")));
            var catalog=JsonParser.parseString(Files.readString(base.resolve(
                "data/tyr_progression/tyr_progression/skill_catalog/"+form+".json"))).getAsJsonObject();
            var profile=catalog.getAsJsonObject("profiles").getAsJsonObject(source.get("profile"));
            assertEquals(profile.get("entry_when"),profile.get("eligibility"));
            var gate=profile.getAsJsonObject("eligibility");
            assertEquals("and",gate.get("type").getAsString());
            var flag=gate.getAsJsonArray("conditions").get(0).getAsJsonObject();
            assertEquals("tyr_progression:jawr_"+form,flag.get("id").getAsString());
            assertEquals(Set.of("jawr_vampire","jawr_werewolf"),
                Set.copyOf(source.<List<String>>get("native_compatible_forms")));
            int paid=0;
            var deeds=new HashSet<String>();
            for (var row : source.<List<UnmodifiableConfig>>get("skills")) {
                if (row.contains("challenge")) deeds.add(row.get("id"));
                else paid+=row.<Integer>get("levels");
            }
            if (form.equals("vampire")) {
                var bat=catalog.getAsJsonObject("abilities").getAsJsonObject("tyr_progression:vampire/bat_mastery")
                    .getAsJsonObject("purchase_when");
                assertEquals("native_form_level",bat.get("type").getAsString());
                assertEquals("jawr_vampire",bat.get("provider").getAsString());
                assertEquals(">=",bat.get("comparison").getAsString());
                assertEquals(7,bat.get("value").getAsInt());
            }
            assertEquals(100,paid);
            assertEquals(form.equals("vampire") ? Set.of("blood_trail","dusk_sense")
                : Set.of("blood_scent","grove_howl"),deeds);
        }
    }

    @Test void exposureNeedsAnObservedRiseUnderOpenSky() {
        assertTrue(NightRules.exposed(true,0,1));
        assertFalse(NightRules.exposed(false,0,1));
        assertFalse(NightRules.exposed(true,-1,1));
        assertFalse(NightRules.exposed(true,12,12));
        assertFalse(NightRules.exposed(true,12,9));
    }

    @Test void fractionalFeedingPaysOnceAndNeverBanksMissingRoom() {
        int carry=0,sum=0;
        for (int i=0;i<5;i++) {
            var gain=NightRules.gain(1,1,.20,carry);
            carry=gain.remainder();
            sum+=gain.units();
        }
        assertEquals(1,sum);
        assertEquals(0,carry);
        assertEquals(new NightRules.Gain(2,0),NightRules.gain(100,2,1,0));
        assertEquals(new NightRules.Gain(0,0),NightRules.gain(0,100,.5,0));
        assertEquals(0,NightRules.gain(100,0,1,0).units());
    }

    @Test void fullMasteryUsesOneNativePoolAndAlwaysChargesAtLeastOne() {
        assertEquals(new BloodCapacityPolicy.Plan(3600,1800,true),
            BloodCapacityPolicy.reconcile(1200,1200,600,0,0,.4*5));
        assertEquals(new BloodCapacityPolicy.Plan(1200,600,false),
            BloodCapacityPolicy.reconcile(1200,3600,1800,1200,3600,0));
        assertEquals(60,BloodSkillMath.price(100,.08*5));
        assertEquals(1,BloodSkillMath.price(1,.08*5));
        assertEquals(Float.MAX_VALUE,BloodSkillMath.sunDamage(Float.MAX_VALUE,.40));
    }

    @Test void silverNeverGainsOrdinaryPhysicalReductionAndMeleeBonusesAdd() {
        assertEquals(.80,NightRules.resistance(true,true,true,5,5),1e-8);
        assertEquals(.60,NightRules.resistance(false,true,true,5,5),1e-8);
        assertEquals(1,NightRules.resistance(false,false,true,5,5));
        assertEquals(1,NightRules.resistance(false,true,false,5,5));
        assertEquals(2.5,NightRules.melee(5,5,0,0,0));
        assertEquals(4,NightRules.melee(0,0,5,5,5));
    }

    @Test void trackingRequiresApproachAndJumpAddsBlocks() {
        assertEquals(99,NightRules.pursuit(99,30,30));
        assertEquals(99,NightRules.pursuit(99,1,-1));
        assertEquals(100,NightRules.pursuit(99,1.5,1));
        for (int rank=1;rank<=5;rank++) {
            double speed=NightRules.leap(.42,.08,rank);
            assertEquals(.5*rank,NightRules.height(speed,.08)-NightRules.height(.42,.08),.0001);
        }
    }
}
