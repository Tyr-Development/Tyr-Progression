package io.github.heatwaveqc.tyr.progression.data;

import static org.junit.jupiter.api.Assertions.*;

import io.github.heatwaveqc.tyr.progression.core.ChannelEngine;
import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import io.github.heatwaveqc.tyr.progression.foundation.EffectIndex;
import io.github.heatwaveqc.tyr.progression.foundation.EffectResolution;
import io.github.heatwaveqc.tyr.progression.model.XpChannel;
import io.github.heatwaveqc.tyr.progression.state.Ledger;
import io.github.heatwaveqc.tyr.progression.state.Track;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Exercise the real bundled challenge, economy projection, live eligibility and departure
 * policy without requiring a player fixture or treating a mock as a native cure. */
class ForgeLifecycleTest {
    @TempDir Path directory;

    private record PlayerView(Track state,boolean eligible) implements EffectResolution.Live {
        public Track track(String path) { return state; }
        public boolean pathEligible(String path) { return eligible; }
        public boolean hasActivation(String path,String skill) { return false; }
        public boolean activationActive(String path,String skill) { return false; }
        public boolean effectEligible(String path,String skill,int index) { return true; }
        public boolean sprinting() { return false; }
        public boolean sneaking() { return false; }
        public boolean emptyHand() { return true; }
        public boolean unarmored() { return true; }
    }

    @Test void freeBodyRequiresMembershipAndReturnsWithItsOriginalDeed() throws Exception {
        var raw=PathAssembly.configured(directory,BundledPathsTest.catalog());
        var systems=ChannelConfig.definitions(Map.of(),1.02);
        var economy=ExperienceEconomyConfig.read(BundledPathsTest.resource(BundledPathsTest.DATA.resolve("economy.json")));
        for (String name:List.of("smith","dwarf","golem")) {
            String id="tyr_progression:"+name;
            var source=raw.get(id);
            assertTrue(source.has("entry_when"));
            assertFalse(source.has("eligibility"),"A one-time petition cannot be a continuing requirement");
            var path=PathJson.read(id,ChannelConfig.treeInput(source,systems));
            var config=ChannelConfig.bind(systems,Map.of(id,path),Map.of(id,source));
            var group=EffectIndex.build(Map.of(id,path),type -> null).type("path_power/"+name+"/body");
            var ledger=ChannelEngine.join(Ledger.empty(),path,systems.get(XpChannel.MXP),economy);
            var initial=ChannelEngine.view(ledger,path,config,economy);
            assertEquals(0,initial.skillRank(id+"/body"));
            var signal=Signal.external(id+"/body");
            var counted=ProgressionMath.collectMilestoneCriteria(path,initial,signal);
            assertEquals(1,path.milestones().size());
            var deed=path.milestones().getFirst();
            assertEquals(1,counted.criterionCount(ProgressionMath.counterKey(deed.id(),0)));
            var completed=ProgressionMath.completeMilestone(counted,deed);
            var earned=ChannelEngine.ownership(ledger,path,completed,config)
                .withEconomy(ledger.economy().withAchievement(deed.id()),economy);
            var live=ChannelEngine.view(earned,path,config,economy);
            assertEquals(1,live.skillRank(id+"/body"));
            assertEquals(0,ChannelEngine.investedRanks(earned,id,config));
            assertTrue(EffectResolution.resolve(group,new PlayerView(live,false),(key,fx,rank)->rank).isEmpty());
            assertEquals(List.of(1),EffectResolution.resolve(group,new PlayerView(live,true),(key,fx,rank)->rank));

            var left=ChannelEngine.depart(earned,path,economy);
            var inactive=ChannelEngine.view(left,path,config,economy);
            assertFalse(inactive.joined());
            assertTrue(EffectResolution.resolve(group,new PlayerView(inactive,true),(key,fx,rank)->rank).isEmpty());
            assertTrue(inactive.completed(deed.id()));
            var restored=ChannelEngine.join(left,path,systems.get(XpChannel.MXP),economy);
            var again=ChannelEngine.view(restored,path,config,economy);
            assertEquals(List.of(1),EffectResolution.resolve(group,new PlayerView(again,true),(key,fx,rank)->rank));
            assertEquals(again,ProgressionMath.collectMilestoneCriteria(path,again,signal));
            assertEquals(earned.economy().achievements(),restored.economy().achievements());
        }
    }
}
