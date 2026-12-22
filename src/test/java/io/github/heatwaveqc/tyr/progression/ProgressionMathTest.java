package io.github.heatwaveqc.tyr.progression;

import io.github.heatwaveqc.tyr.progression.core.ProgressionMath;
import io.github.heatwaveqc.tyr.progression.model.Definition;
import io.github.heatwaveqc.tyr.progression.state.Track;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;
import io.github.heatwaveqc.tyr.progression.core.Signal;
import static org.junit.jupiter.api.Assertions.*;

class ProgressionMathTest {
    @Test void unknownHostileContributesExactThirdsOnlyToOrdinaryMonkPractice() {
        String prefix="tyr_progression:classic/";
        var criteria=List.of(new Definition.Criterion("unarmed_kill","#"+prefix+"hostiles",10),
            new Definition.Criterion("kill","#"+prefix+"force",10),
            new Definition.Criterion("kill","#"+prefix+"precision",10),
            new Definition.Criterion("unarmed_kill","#"+prefix+"chaos",10),
            new Definition.Criterion("unarmed_kill","#"+prefix+"force_chaos",10),
            new Definition.Criterion("strict_fist_victory","#"+prefix+"precision",10));
        var deed=new Definition.Milestone("test:deed",criteria,List.of(),0,0);
        var path=new Definition.Path("tyr_progression:monk","",List.of(0L),0,List.of(),List.of(deed),List.of());
        var other=new Definition.Path("test:other","",List.of(0L),0,List.of(),List.of(deed),List.of());
        var start=Track.empty().joinedAtRankOne(0);
        var raw=new Signal("kill","test:enemy",Set.of());
        var practice=raw.unclassifiedPractice();
        assertFalse(practice.matches("kill","#"+prefix+"hostiles"));
        assertEquals(start,ProgressionMath.collectMilestoneCriteria(path,start,raw));
        assertEquals(start,ProgressionMath.collectMilestoneCriteria(path,start,practice,m->false));
        assertEquals(start,ProgressionMath.collectMilestoneCriteria(other,start,practice));
        var track=start;
        for(int i=1;i<=7;i++){
            track=ProgressionMath.collectMilestoneCriteria(path,track,i%2==0?practice.asUnarmedCast():practice);
            assertEquals(i,track.criterionCount("test:deed/0"));
            for(int j=1;j<=3;j++)assertEquals(i/3,track.criterionCount("test:deed/"+j));
            assertEquals(0,track.criterionCount("test:deed/4"));
            assertEquals(0,track.criterionCount("test:deed/5"));
            assertEquals(0L,track.xp());
        }
        var known=new Signal("kill","minecraft:zombie",Set.of(prefix+"hostiles",prefix+"force"));
        assertSame(known,known.unclassifiedPractice());
        var after=ProgressionMath.collectMilestoneCriteria(path,track,known.asUnarmedCast());
        assertEquals(8,after.criterionCount("test:deed/0"));
        assertEquals(3,after.criterionCount("test:deed/1"));
        assertEquals(2,after.criterionCount("test:deed/2"));
        assertEquals(2,after.criterionCount("test:deed/3"));
    }

    private static Definition.Path sample() {
        Definition.Skill baseline = new Definition.Skill("test:baseline",2,1,0,0,List.of(),
            List.of(),List.of(),"",List.of(1,3),List.of());
        Definition.Skill purchased = new Definition.Skill("test:optional",2,2,2,3,List.of(),
            List.of(),List.of(),"",List.of(),List.of());
        return new Definition.Path("test:path","",List.of(0L,20L,55L,100L),
            2,List.of(),List.of(),List.of(baseline,purchased));
    }

    @Test void rankAndBaselineGrantWithoutAnyPurchase() {
        Definition.Path spec = sample();
        Track joined = ProgressionMath.join(spec,Track.empty());
        assertTrue(joined.joined());
        assertEquals(1,joined.rank());
        assertEquals(1,joined.skillRank("test:baseline"));
        assertEquals(2,joined.points());
        Track upgraded = ProgressionMath.grantXp(spec,joined,55);
        assertEquals(3,upgraded.rank());
        assertEquals(6,upgraded.points());
        assertEquals(2,upgraded.skillRank("test:baseline"));
        assertEquals(2,ProgressionMath.grantXp(spec,upgraded,0).skillRank("test:baseline"));
        assertEquals(4,ProgressionMath.grantXp(spec,upgraded,Long.MAX_VALUE).rank());
    }

    @Test void purchasedRanksRespectPriceAndRespecPreservesBaseline() {
        Definition.Path spec = sample();
        Track state = ProgressionMath.grantXp(spec,ProgressionMath.join(spec,Track.empty()),55);
        assertSame(state,ProgressionMath.buy(spec,state,"test:baseline"));
        Track after = ProgressionMath.buy(spec,state,"test:optional");
        assertEquals(1,after.skillRank("test:optional"));
        assertEquals(4,after.points());
        Track second = ProgressionMath.buy(spec,after,"test:optional");
        assertEquals(4,second.points());
        assertEquals(1,second.skillRank("test:optional")); // second rank costs 5
        Track reset = ProgressionMath.refundAll(spec,after);
        assertEquals(0,reset.skillRank("test:optional"));
        assertEquals(2,reset.skillRank("test:baseline"));
        assertEquals(6,reset.points());
    }

    @Test void overflowDoesNotWrapXpOrCounters() {
        Track initial = ProgressionMath.join(sample(),Track.empty());
        Track max = ProgressionMath.grantXp(sample(),initial,Long.MAX_VALUE);
        assertEquals(Long.MAX_VALUE,max.xp());
        assertEquals(4,max.rank());
        assertEquals(Long.MAX_VALUE,ProgressionMath.grantXp(sample(),max,10000).xp());
        assertEquals(Integer.MAX_VALUE,
            ProgressionMath.recordCriterion(initial.withCounter("x",Integer.MAX_VALUE),"x",1)
                .criterionCount("x"));
    }
    @Test void branchingChoicesAndOrPrerequisitesAreEnforced() {
        var root = new Definition.Skill("test:root",1,1,1,0,List.of(),List.of(),List.of(),"",List.of(),List.of());
        var swift = new Definition.Skill("test:swift",1,1,1,0,List.of("test:root"),
            List.of(),List.of(),"test:stance",List.of(),List.of());
        var strong = new Definition.Skill("test:strong",1,1,1,0,List.of("test:root"),
            List.of(),List.of(),"test:stance",List.of(),List.of());
        var advanced = new Definition.Skill("test:advanced",1,1,1,0,List.of(),
            List.of("test:swift","test:strong"),List.of(),"",List.of(),List.of());
        var path = new Definition.Path("test:branch","",List.of(0L,10L,20L,30L),
            3,List.of(),List.of(),List.of(root,swift,strong,advanced));
        Track joined = ProgressionMath.join(path,Track.empty());
        assertSame(joined,ProgressionMath.buy(path,joined,"test:swift"));
        Track withRoot = ProgressionMath.buy(path,joined,"test:root");
        Track withSwift = ProgressionMath.buy(path,withRoot,"test:swift");
        assertSame(withSwift,ProgressionMath.buy(path,withSwift,"test:strong"));
        Track withAdvanced = ProgressionMath.buy(path,withSwift,"test:advanced");
        assertEquals(1,withAdvanced.skillRank("test:advanced"));
        assertEquals(0,withAdvanced.skillRank("test:strong"));
        Track reset = ProgressionMath.refundAll(path,withAdvanced);
        assertEquals(0,reset.skillRank("test:swift"));
        assertEquals(0,reset.skillRank("test:advanced"));
        assertEquals(joined.points(),reset.points());
    }

}
